package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Desktop SQLite persistence. Old properties are an import source, never a fallback. */
final class LocalData {
    static final String DATABASE="focusflow.db";
    static final String MIGRATION_MARKER="focusflow-db-initialized";
    static final String LOCK="focusflow.db.lock";
    static final String MIGRATION_BACKUP="antes-migracao-074.zip";
    static final int LIMIT=32*1024*1024;
    private static Path active;
    private static FileChannel channel;
    private static FileLock lock;
    static final io.github.dcckaue.focusflow.core.net.ChangeSignal SYNC_CHANGES=new io.github.dcckaue.focusflow.core.net.ChangeSignal();
    private LocalData() {}

    private static Path normalized(Path path) { return path.toAbsolutePath().normalize(); }
    static synchronized boolean isActive(Path dir) { return active!=null && active.equals(normalized(dir)); }
    static synchronized void open(Path directory) throws IOException {
        Path dir=normalized(directory);
        if (active!=null) { if(active.equals(dir)) return; throw new IOException("Outro banco já está aberto"); }
        Files.createDirectories(dir);
        try {
            channel=FileChannel.open(dir.resolve(LOCK),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
            lock=channel.tryLock();
            if(lock==null) throw new IOException("FocusFlow já está aberto neste perfil");
            Class.forName("org.sqlite.JDBC");
            Path db=dir.resolve(DATABASE);
            if(Files.notExists(db)) {
                if(Files.exists(dir.resolve(MIGRATION_MARKER)))throw new IOException("Banco ausente; restaure uma cópia atual. Os arquivos legados não serão reimportados.");
                migrate(dir,db);
            }
            else if(!Files.isRegularFile(db)) throw new IOException("Banco inválido: "+db);
            try(Connection c=connect(db)) { verify(c); upgradeJournal(c); upgradeInbox(c); upgradeApply(c); recoverFocus(c); verify(c); }
            if(Files.notExists(dir.resolve(MIGRATION_MARKER)))Files.writeString(dir.resolve(MIGRATION_MARKER),"FocusFlow SQLite schema 1\n",StandardOpenOption.CREATE_NEW);
            active=dir;
        } catch(Exception | LinkageError e) {
            close();
            throw new IOException("Não foi possível abrir o banco local. Os arquivos anteriores foram preservados. "+dir,e);
        }
    }
    static synchronized void close() {
        active=null;
        try { if(lock!=null) lock.release(); } catch(IOException ignored) {}
        try { if(channel!=null) channel.close(); } catch(IOException ignored) {}
        lock=null; channel=null;
    }
    private static Connection connect(Path file) throws SQLException {
        Connection c=DriverManager.getConnection("jdbc:sqlite:"+file);
        try(Statement s=c.createStatement()) {
            s.execute("PRAGMA busy_timeout=5000");
            s.execute("PRAGMA synchronous=FULL");
        } catch(SQLException e) { try{c.close();}catch(SQLException x){e.addSuppressed(x);} throw e; }
        return c;
    }
    private static Connection current() throws SQLException {
        if(active==null || !Files.isRegularFile(active.resolve(DATABASE))) throw new SQLException("Banco local indisponível");
        return connect(active.resolve(DATABASE));
    }
    private static void schema(Connection c) throws SQLException {
        try(Statement s=c.createStatement()) {
            s.execute("CREATE TABLE metadata (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)");
            s.execute("CREATE TABLE documents (name TEXT PRIMARY KEY NOT NULL, payload BLOB NOT NULL, revision INTEGER NOT NULL CHECK(revision>0), updated_at TEXT NOT NULL)");
            s.execute("PRAGMA user_version=1");
        }
        try(PreparedStatement p=c.prepareStatement("INSERT INTO metadata(key,value) VALUES(?,?)")) {
            p.setString(1,"device_id");p.setString(2,UUID.randomUUID().toString());p.executeUpdate();
            p.setString(1,"created_at");p.setString(2,Instant.now().toString());p.executeUpdate();
        }
    }
    private static void verify(Connection c) throws SQLException {
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("PRAGMA quick_check")) {
            if(!r.next() || !"ok".equals(r.getString(1)) || r.next()) throw new SQLException("Integridade do banco inválida");
        }
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("PRAGMA user_version")) {
            if(!r.next() || (r.getInt(1)!=1 && r.getInt(1)!=2 && r.getInt(1)!=3 && r.getInt(1)!=4)) throw new SQLException("Versão do banco não suportada");
        }
        try { UUID.fromString(metadata(c,"device_id")); }catch(IllegalArgumentException e){throw new SQLException("ID local inválido",e);}
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT name, length(payload), revision, updated_at FROM documents")) {
            while(r.next()) {
                if(!DataBackup.NAMES.contains(r.getString(1)) || r.getLong(2)>LIMIT || r.getLong(3)<1)throw new SQLException("Documento inválido");
                try{Instant.parse(r.getString(4));}catch(RuntimeException e){throw new SQLException("Data inválida",e);}
            }
        }
    }
    private static void upgradeJournal(Connection c)throws SQLException,IOException {
        int version;try(var s=c.createStatement();var r=s.executeQuery("PRAGMA user_version")){r.next();version=r.getInt(1);}
        if(version>=2)return;
        c.setAutoCommit(false);
        try{
            EventJournal.schema(c);UUID device=UUID.fromString(metadata(c,"device_id"));Instant now=Instant.now();UUID batch=UUID.randomUUID();
            for(String name:DataBackup.NAMES)for(var change:EventChanges.diff(name,null,document(c,name)))EventJournal.append(c,device,change,"BASELINE",batch,now);
            try(var s=c.createStatement()){s.execute("PRAGMA user_version=2");}c.commit();
        }catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}finally{c.setAutoCommit(true);}
    }
    private static void upgradeInbox(Connection c)throws SQLException {
        int version;try(var s=c.createStatement();var r=s.executeQuery("PRAGMA user_version")){r.next();version=r.getInt(1);}
        if(version>=3)return;
        c.setAutoCommit(false);try{SyncInbox.schema(c);try(var s=c.createStatement()){s.execute("PRAGMA user_version=3");}c.commit();}
        catch(SQLException|RuntimeException e){rollback(c,e);throw e;}finally{c.setAutoCommit(true);}
    }
    private static void upgradeApply(Connection c)throws SQLException{
        int version;try(var s=c.createStatement();var r=s.executeQuery("PRAGMA user_version")){r.next();version=r.getInt(1);}
        if(version>=4)return;
        c.setAutoCommit(false);try{if(!EventJournal.modern(c))EventJournal.upgrade(c);try(var s=c.createStatement()){s.execute("PRAGMA user_version=4");}c.commit();}catch(SQLException|RuntimeException e){rollback(c,e);throw e;}finally{c.setAutoCommit(true);}
    }
    // Internal APIs: call only with UI quiesced and reload stores after commit.
    static synchronized int applyReady()throws IOException{return applyReady(true);}
    static synchronized int applyReady(boolean temporal)throws IOException{
        try(var c=current()){c.setAutoCommit(false);try{int n=SyncApply.ready(c,temporal);c.commit();if(n>0)SYNC_CHANGES.changed();return n;}catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}}catch(SQLException e){throw new IOException("Aplicação remota não concluída",e);}
    }
    static synchronized int applyLive()throws IOException{
        try(var c=current()){c.setAutoCommit(false);try{int n=SyncApply.ready(c,true,true);c.commit();if(n>0)SYNC_CHANGES.changed();return n;}catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}}catch(SQLException e){throw new IOException("Aplicação ao vivo não concluída",e);}
    }
    static synchronized boolean mayFinishFocus(UUID interval)throws IOException{
        try(var c=current()){return mayFinishFocus(c,interval);}catch(SQLException e){throw new IOException("Falha ao verificar responsável pelo intervalo",e);}
    }
    private static boolean mayFinishFocus(Connection c,UUID interval)throws SQLException,IOException{
            var h=EventJournal.head(c,"FOCUS","active");var snapshot=SyncTemporal.decode(h.payload());if(snapshot==null||!snapshot.intervalId().equals(interval))return false;
            if(SyncInbox.read(c,"sync_inbox").stream().anyMatch(e->e.entityType().equals("FOCUS")))return false;
            UUID owner=null;try(var p=c.prepareStatement("SELECT device_id,after_json FROM sync_events WHERE entity_type='FOCUS' AND entity_id='active' AND action='START'");var r=p.executeQuery()){while(r.next()){io.github.dcckaue.focusflow.core.FocusSnapshot start;try{start=SyncTemporal.decode(r.getString(2));}catch(IOException legacy){continue;}if(start!=null&&interval.equals(start.intervalId())){UUID candidate=UUID.fromString(r.getString(1));if(owner!=null&&!owner.equals(candidate))return false;owner=candidate;}}}
            return Objects.equals(owner,UUID.fromString(metadata(c,"device_id")));
    }
    static synchronized int applyPlanning()throws IOException{
        try(var c=current()){c.setAutoCommit(false);try{int n=SyncApply.ready(c,false,true);c.commit();if(n>0)SYNC_CHANGES.changed();return n;}catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}}catch(SQLException e){throw new IOException("Aplicação automática não concluída",e);}
    }
    static synchronized void resolveSync(UUID incoming,UUID expectedHead,SyncInbox.Choice choice)throws IOException{
        try(var c=current()){c.setAutoCommit(false);try{SyncApply.resolve(c,UUID.fromString(metadata(c,"device_id")),incoming,expectedHead,choice);c.commit();SYNC_CHANGES.changed();}catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}}catch(SQLException e){throw new IOException("Resolução não concluída",e);}
    }
    static synchronized long resetRequests()throws IOException{
        try(var c=current()){return SyncReset.requests(SyncReset.latest(c),SyncInbox.readRaw(c,"sync_inbox"));}catch(SQLException e){throw new IOException("Falha ao consultar solicitações",e);}
    }
    static synchronized String resetStatus()throws IOException{
        try(var c=current()){var reset=SyncReset.latest(c);var raw=SyncInbox.readRaw(c,"sync_inbox");long requests=SyncReset.requests(reset,raw);return (reset==null?"Nenhuma limpeza sincronizada registrada.":"Última substituição: "+reset.toString().substring(0,8)+" • confirmações recebidas: "+SyncReset.acknowledgments(reset,raw).size())+(requests>0?" • "+requests+" dispositivo(s) solicitam limpeza.":"");}catch(SQLException e){throw new IOException("Falha ao consultar limpeza",e);}
    }
    static synchronized long[] syncJournalCounts()throws IOException{
        long[] counts=new long[4];
        try(var c=current();var s=c.createStatement();var r=s.executeQuery("SELECT entity_type,COUNT(*) FROM sync_events GROUP BY entity_type")){
            while(r.next()){int i=switch(r.getString(1)){case "TASK"->0;case "GOAL"->1;case "SESSION"->2;case "FOCUS"->3;default->-1;};if(i>=0)counts[i]=r.getLong(2);}
            return counts;
        }catch(SQLException e){throw new IOException("Falha ao consultar diário local",e);}
    }
    static synchronized EventJournal.Page eventPage(long cursor,int limit)throws IOException{
        try(var c=current()){return EventJournal.page(c,cursor,limit);}catch(SQLException e){throw new IOException("Falha ao ler página de eventos",e);}
    }
    // Bound the page before loading payloads, to avoid allocating a large journal page.
    static synchronized EventJournal.Page transportPage(long cursor,int limit)throws IOException {
        if(cursor<0||limit<1||limit>500)throw new IllegalArgumentException("Página inválida");
        // A replacement invalidates all previous materialization. Deliver its marker first.
        try(var c=current();var p=c.prepareStatement("SELECT sequence,event_id FROM sync_events WHERE entity_type='MAINTENANCE' AND origin='MAINTENANCE' AND action IN ('RESET_SYNC','RESTORE_SYNC') AND sequence>? ORDER BY sequence DESC LIMIT 1")){
            p.setLong(1,cursor);try(var r=p.executeQuery()){if(r.next()){long seq=r.getLong(1);var marker=SyncInbox.find(c,"sync_events",UUID.fromString(r.getString(2)));return new EventJournal.Page(seq,List.of(marker));}}
        }catch(SQLException e){throw new IOException("Falha ao consultar versão completa",e);}
        try(var c=current();var p=c.prepareStatement("SELECT COALESCE(length(CAST(before_json AS BLOB)),0)+COALESCE(length(CAST(after_json AS BLOB)),0)+length(CAST(entity_type AS BLOB))+length(CAST(entity_id AS BLOB))+length(CAST(action AS BLOB))+length(CAST(origin AS BLOB))+256 FROM sync_events WHERE sequence>? ORDER BY sequence LIMIT ?")){
            p.setLong(1,cursor);p.setInt(2,limit);int count=0;long bytes=0;
            try(var r=p.executeQuery()){while(r.next()){long size=r.getLong(1);if(size>7L*1024*1024-bytes){if(count==0)throw new io.github.dcckaue.focusflow.core.net.SyncServer.PageTooLarge();break;}bytes+=size;count++;}}
            return count==0?new EventJournal.Page(cursor,List.of()):EventJournal.page(c,cursor,count);
        }catch(SQLException e){throw new IOException("Falha ao ler página de transporte",e);}
    }
    record VerifiedState(long revision,int state){}
    static synchronized VerifiedState verifySync(UUID peer,long cursor,boolean clear,byte[] hash)throws IOException {
        try(var c=current()){
            long max;try(var s=c.createStatement();var r=s.executeQuery("SELECT COALESCE(MAX(sequence),0) FROM sync_events")){r.next();max=r.getLong(1);}
            long revision=SYNC_CHANGES.revision();
            if(!clear||cursor!=max)return new VerifiedState(revision,0);
            var reset=SyncReset.latest(c);var acks=new java.util.HashMap<String,Long>();
            if(reset!=null){try(var q=c.prepareStatement("SELECT device_id,MAX(sequence) FROM sync_inbox WHERE entity_type='MAINTENANCE' AND origin='MAINTENANCE' AND action='RESET_ACK' AND base_version=0 AND parent_event_id IS NULL AND before_json IS NULL AND batch_id=entity_id AND after_json=? GROUP BY device_id")){q.setString(1,SyncReset.payload(reset));try(var r=q.executeQuery()){while(r.next())acks.put(r.getString(1),r.getLong(2));}}
                if(!acks.containsKey(peer.toString()))return new VerifiedState(revision,0);}
            try(var q=c.createStatement();var r=q.executeQuery("SELECT device_id,MAX(sequence) FROM sync_inbox WHERE entity_type IN ('TASK','GOAL','SESSION','FOCUS') GROUP BY device_id")){
                while(r.next())if(reset==null||r.getLong(2)>acks.getOrDefault(r.getString(1),Long.MAX_VALUE))return new VerifiedState(revision,0);
            }
            var digest=new io.github.dcckaue.focusflow.core.net.SyncDigest();
            try(var s=c.createStatement();var r=s.executeQuery("SELECT entity_type,entity_id,version,event_id,payload FROM sync_heads WHERE entity_type IN "+io.github.dcckaue.focusflow.core.net.SyncDigest.TYPES+" ORDER BY entity_type,entity_id")){
                while(r.next())digest.head(r.getString(1),r.getString(2),r.getLong(3),r.getString(4),r.getString(5));
            }
            return new VerifiedState(revision,io.github.dcckaue.focusflow.core.net.SyncDigest.compare(cursor,max,true,true,hash,digest.finish()));
        }catch(SQLException e){throw new IOException("Falha ao verificar dados",e);}
    }
    static synchronized byte[] fullSnapshot(UUID peer)throws IOException {
        try(var c=current()){
            c.setAutoCommit(false);
            try{
                if(EventJournal.head(c,"FOCUS","active").payload()!=null)throw new IOException("Encerre o foco no PC antes da cópia completa");
                // Do not skip acknowledged but not yet incorporated edits from this phone.
                for(var e:SyncInbox.read(c,"sync_inbox"))if(peer.equals(e.deviceId())&&SyncInbox.find(c,"sync_events",e.eventId())==null)throw new IOException("Há alterações do celular aguardando aplicação no PC");
                long cursor;try(var s=c.createStatement();var r=s.executeQuery("SELECT COALESCE(MAX(sequence),0) FROM sync_events")){r.next();cursor=r.getLong(1);}
                var rows=new ArrayList<io.github.dcckaue.focusflow.core.SyncEvent>();
                try(var s=c.createStatement();var r=s.executeQuery("SELECT event_id FROM sync_heads WHERE entity_type IN ('TASK','GOAL','SESSION','FOCUS') OR (entity_type='SETTING' AND entity_id IN ('focus','rest')) ORDER BY entity_type,entity_id")){
                    while(r.next()){if(rows.size()>=io.github.dcckaue.focusflow.core.net.SyncSnapshot.MAX_ROWS)throw new IOException("Muitos registros");var e=SyncInbox.find(c,"sync_events",UUID.fromString(r.getString(1)));if(e==null)throw new IOException("Registro sem versão");rows.add(e);}
                }
                try(var s=c.createStatement();var r=s.executeQuery("SELECT event_id FROM sync_events WHERE entity_type='MAINTENANCE' AND action IN ('RESET_SYNC','RESTORE_SYNC') ORDER BY sequence DESC LIMIT 1")){if(r.next())rows.add(SyncInbox.find(c,"sync_events",UUID.fromString(r.getString(1))));}
                byte[] file=io.github.dcckaue.focusflow.core.net.SyncSnapshot.encode(UUID.fromString(metadata(c,"device_id")),cursor,rows);c.commit();return file;
            }catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}
        }catch(SQLException e){throw new IOException("Falha ao preparar cópia completa",e);}
    }
    static synchronized int receiveEvents(List<io.github.dcckaue.focusflow.core.SyncEvent> events)throws IOException {
        try(var c=current()){c.setAutoCommit(false);try{int n=SyncInbox.receive(c,UUID.fromString(metadata(c,"device_id")),List.copyOf(events));c.commit();if(n>0)SYNC_CHANGES.changed();return n;}catch(SQLException|RuntimeException e){rollback(c,e);throw e;}}
        catch(SQLException e){throw new IOException("Lote remoto não recebido",e);}
    }
    static synchronized List<SyncInbox.Pending> pendingSync()throws IOException {
        try(var c=current()){return SyncInbox.pending(c);}catch(SQLException e){throw new IOException("Falha ao consultar sincronização",e);}
    }
    static synchronized List<SyncInbox.Pending> syncConflicts()throws IOException {
        try(var c=current()){return SyncInbox.conflicts(c);}catch(SQLException e){throw new IOException("Falha ao consultar conflitos",e);}
    }
    static synchronized void decideSync(UUID incoming,UUID expectedHead,SyncInbox.Choice choice)throws IOException {
        try(var c=current()){c.setAutoCommit(false);try{SyncInbox.decide(c,incoming,expectedHead,choice);c.commit();}catch(SQLException|RuntimeException e){rollback(c,e);throw e;}}
        catch(SQLException e){throw new IOException("Escolha não registrada",e);}
    }
    static byte[] document(Connection c,String name)throws SQLException{
        try(var p=c.prepareStatement("SELECT payload FROM documents WHERE name=?")){p.setString(1,name);try(var r=p.executeQuery()){return r.next()?r.getBytes(1):null;}}
    }
    private static void recordChanges(Connection c,String name,byte[] bytes,String origin,UUID batch,Instant now)throws SQLException,IOException{
        UUID device=UUID.fromString(metadata(c,"device_id"));
        for(var change:EventChanges.diff(name,document(c,name),bytes))EventJournal.append(c,device,change,origin,batch,now);
    }
    static synchronized List<io.github.dcckaue.focusflow.core.SyncEvent> eventsAfter(long sequence,int limit)throws IOException{
        try(var c=current()){return EventJournal.read(c,sequence,limit);}catch(SQLException e){throw new IOException("Falha ao ler eventos",e);}
    }
    private static void recoverFocus(Connection c)throws SQLException{
        var h=EventJournal.head(c,"FOCUS","active");if(h.payload()==null)return;
        // Valid snapshots survive restart; malformed legacy snapshots retain the old interrupt behavior.
        try{SyncTemporal.decode(h.payload());return;}catch(IOException legacy){}
        c.setAutoCommit(false);try{EventJournal.append(c,UUID.fromString(metadata(c,"device_id")),new EventChanges.Change("FOCUS","active","INTERRUPT",h.payload(),null),"LOCAL",null,Instant.now());c.commit();SYNC_CHANGES.changed();}catch(SQLException|RuntimeException e){rollback(c,e);throw e;}finally{c.setAutoCommit(true);}
    }
    static synchronized io.github.dcckaue.focusflow.core.FocusSnapshot activeFocus()throws IOException{
        try(var c=current()){return SyncTemporal.decode(EventJournal.head(c,"FOCUS","active").payload());}catch(SQLException e){throw new IOException("Falha ao ler intervalo",e);}
    }
    private static void focusChange(Connection c,String action,String next,Instant now,UUID batch)throws SQLException,IOException{
        var h=EventJournal.head(c,"FOCUS","active");SyncTemporal.validate(action,h.payload(),next,now);
        if(action.equals("FINISH")&&!mayFinishFocus(c,SyncTemporal.decode(h.payload()).intervalId()))throw new IOException("Aguardando conclusão ou resolução no dispositivo de origem");
        if(action.equals("FINISH")&&SyncTemporal.decode(h.payload()).phase()==io.github.dcckaue.focusflow.core.FocusSnapshot.Phase.FOCUS&&batch==null)throw new IOException("Conclusão de foco exige histórico atômico");
        EventJournal.append(c,UUID.fromString(metadata(c,"device_id")),new EventChanges.Change("FOCUS","active",action,h.payload(),next),"LOCAL",batch,now);
    }
    static synchronized void focusEvent(String action,String next,Instant now)throws IOException{
        try(var c=current()){c.setAutoCommit(false);try{focusChange(c,action,next,now,null);c.commit();SYNC_CHANGES.changed();}catch(SQLException|IOException|RuntimeException e){rollback(c,e);throw e;}}
        catch(SQLException e){throw new IOException("Falha ao registrar intervalo",e);}
    }
    private static String metadata(Connection c,String key) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("SELECT value FROM metadata WHERE key=?")) {
            p.setString(1,key);try(ResultSet r=p.executeQuery()){if(!r.next())throw new SQLException("Metadado ausente: "+key);return r.getString(1);}
        }
    }
    static synchronized UUID deviceId() throws IOException {
        try(Connection c=current()){return UUID.fromString(metadata(c,"device_id"));}catch(SQLException | IllegalArgumentException e){throw new IOException("Identidade local indisponível",e);}
    }
    private static void migrate(Path dir,Path db) throws IOException,SQLException {
        // Copy legacy data to an independent staging directory before validation.
        // GoalStore may upgrade old goal revisions there, never in the originals.
        Path stage=Files.createTempDirectory(dir,"migration-074-");
        Path temp=null;
        try {
            Map<String,byte[]> original=legacySnapshot(dir);
            for(var e:original.entrySet()) Files.write(stage.resolve(e.getKey()),e.getValue());
            validate(stage);
            Map<String,byte[]> imported=legacySnapshot(stage);
            if(!original.isEmpty()) {
                Path backup=dir.resolve(MIGRATION_BACKUP);
                // Never overwrite a previous recovery copy; a retry gets its own copy.
                if(Files.exists(backup)) backup=dir.resolve("antes-migracao-074-"+UUID.randomUUID()+".zip");
                DataBackup.writeArchive(original,backup);
            }
            temp=Files.createTempFile(dir,"focusflow-074-",".db");
            try(Connection c=connect(temp)) {
                c.setAutoCommit(false);
                try { schema(c); for(var e:imported.entrySet()) upsert(c,e.getKey(),e.getValue()); c.commit(); }
                catch(SQLException | RuntimeException e) { rollback(c,e);throw e; }
                verify(c);
            }
            // Both paths are on the same volume. Do not publish a partially imported DB.
            Files.move(temp,db,StandardCopyOption.ATOMIC_MOVE);
        } finally {
            if(temp!=null) {Files.deleteIfExists(temp);Files.deleteIfExists(Path.of(temp+"-journal"));}
            cleanStage(stage);
        }
    }
    static void validate(Path dir) throws IOException {
        try {
            var goals=new GoalStore(dir.resolve("goals.properties")).load();
            if(goals.stream().map(GoalStore.Goal::id).distinct().count()!=goals.size())throw new IOException("Objetivo duplicado");
            new TaskStore(dir.resolve("tasks.properties")).load();
            new SessionStore(dir.resolve("sessions.properties")).load();
            new NotificationSettings(dir.resolve("notifications.properties")).load();
            new AppSettings(dir.resolve("settings.properties")).load();
            new PersonalTemplates(dir.resolve("templates.properties")).load();
        } catch(RuntimeException e){throw new IOException("Dados anteriores inválidos",e);}
    }
    private static void cleanStage(Path dir) {try(var stream=Files.list(dir)){for(Path f:stream.toList()) Files.deleteIfExists(f);}catch(IOException ignored){}try{Files.deleteIfExists(dir);}catch(IOException ignored){}}
    static Map<String,byte[]> legacySnapshot(Path dir) throws IOException {
        Map<String,byte[]> out=new LinkedHashMap<>();
        for(String n:DataBackup.NAMES){Path f=dir.resolve(n);if(Files.notExists(f))continue;if(Files.size(f)>LIMIT)throw new IOException("Arquivo muito grande: "+n);byte[] bytes=Files.readAllBytes(f);if(bytes.length>LIMIT)throw new IOException("Arquivo muito grande: "+n);out.put(n,bytes);}
        return out;
    }
    private static void requireLegacy(Path dir)throws IOException {
        if(Files.exists(dir.resolve(DATABASE)) || Files.exists(dir.resolve(MIGRATION_MARKER)))throw new IOException("Banco existente não está aberto; acesso aos dados legados bloqueado");
    }
    static synchronized Map<String,byte[]> snapshot(Path dir) throws IOException {
        if(!isActive(dir)){requireLegacy(dir);return legacySnapshot(dir);}
        Map<String,byte[]> out=new LinkedHashMap<>();
        try(Connection c=current();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT name,payload FROM documents ORDER BY name")) {
            while(r.next())out.put(r.getString(1),r.getBytes(2));
            return out;
        }catch(SQLException e){throw new IOException("Falha ao ler o banco",e);}
    }
    static synchronized byte[] read(Path file) throws IOException {
        Path path=normalized(file);
        if(!isActive(path.getParent())){requireLegacy(path.getParent());return Files.notExists(path)?null:Files.readAllBytes(path);}
        checkName(path.getFileName().toString());
        try(Connection c=current();PreparedStatement p=c.prepareStatement("SELECT payload FROM documents WHERE name=?")){
            p.setString(1,path.getFileName().toString());try(ResultSet r=p.executeQuery()){return r.next()?r.getBytes(1):null;}
        }catch(SQLException e){throw new IOException("Falha ao ler "+path.getFileName(),e);}
    }
    private static void checkName(String name)throws IOException {if(!DataBackup.NAMES.contains(name))throw new IOException("Documento desconhecido: "+name);}
    static synchronized void write(Path file,byte[] bytes)throws IOException {write(file,bytes,false);}
    static synchronized void write(Path file,byte[] bytes,boolean finishFocus)throws IOException {
        Path path=normalized(file);if(bytes.length>LIMIT)throw new IOException("Documento muito grande");
        if(!isActive(path.getParent())) {
            if(finishFocus)throw new IOException("Banco de eventos indisponível");
            requireLegacy(path.getParent());
            Files.createDirectories(path.getParent());Path tmp=Files.createTempFile(path.getParent(),"properties-",".tmp");
            try{Files.write(tmp,bytes);AppSettings.replace(tmp,path);}finally{Files.deleteIfExists(tmp);}return;
        }
        String name=path.getFileName().toString();checkName(name);if(finishFocus&&!name.equals("sessions.properties"))throw new IOException("Conclusão exige o histórico");
        try(Connection c=current()) {c.setAutoCommit(false);try{Instant now=Instant.now();UUID batch=null;
            if(finishFocus){var snapshot=SyncTemporal.decode(EventJournal.head(c,"FOCUS","active").payload());var changes=EventChanges.diff(name,document(c,name),bytes);
                if(changes.size()!=1||!changes.get(0).action().equals("CREATE"))throw new IOException("Conclusão deve criar exatamente uma sessão");
                SyncTemporal.validateHistory(snapshot,changes.get(0).id(),changes.get(0).after());batch=UUID.randomUUID();}
            recordChanges(c,name,bytes,"LOCAL",batch,now);upsert(c,name,bytes);if(finishFocus)focusChange(c,"FINISH",null,now,batch);c.commit();SYNC_CHANGES.changed();}catch(SQLException | IOException | RuntimeException e){rollback(c,e);throw e;}}
        catch(SQLException e){throw new IOException("Falha ao salvar "+name,e);}
    }
    static void upsert(Connection c,String name,byte[] bytes)throws SQLException {
        try(PreparedStatement p=c.prepareStatement("INSERT INTO documents(name,payload,revision,updated_at) VALUES(?,?,1,?) ON CONFLICT(name) DO UPDATE SET payload=excluded.payload,revision=documents.revision+1,updated_at=excluded.updated_at")){
            p.setString(1,name);p.setBytes(2,bytes);p.setString(3,Instant.now().toString());p.executeUpdate();
        }
    }
    static synchronized void replaceAll(Path dir,Map<String,byte[]> data)throws IOException {
        if(!isActive(dir))throw new IOException("Banco não aberto");
        for(var e:data.entrySet()){checkName(e.getKey());if(e.getValue().length>LIMIT)throw new IOException("Documento muito grande");}
        try(Connection c=current()) {
            c.setAutoCommit(false);
            try {
                if(EventJournal.head(c,"FOCUS","active").payload()!=null)throw new SQLException("Encerre o intervalo antes da manutenção");
                UUID batch=UUID.randomUUID();Instant now=Instant.now();UUID device=UUID.fromString(metadata(c,"device_id"));
                EventJournal.append(c,device,new EventChanges.Change("MAINTENANCE",batch.toString(),"REPLACE_ALL",null,EventChanges.json(Map.of("kind",data.isEmpty()?"RESET":"RESTORE"))),"MAINTENANCE",batch,now);
                for(String name:DataBackup.NAMES)recordChanges(c,name,data.get(name),"MAINTENANCE",batch,now);
                try(PreparedStatement p=c.prepareStatement("DELETE FROM documents WHERE name=?")){for(String n:DataBackup.NAMES)if(!data.containsKey(n)){p.setString(1,n);p.executeUpdate();}}
                for(var e:data.entrySet())upsert(c,e.getKey(),e.getValue());SyncReset.recordReplacement(c,device,now,data.isEmpty());c.commit();SYNC_CHANGES.changed();
            }catch(SQLException | IOException | RuntimeException e){rollback(c,e);throw e;}
        }catch(SQLException e){throw new IOException("Restauração não concluída",e);}
    }
    private static void rollback(Connection c,Throwable e){try{c.rollback();}catch(SQLException x){e.addSuppressed(x);}}
}
