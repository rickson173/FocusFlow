package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.*;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Durable staging. Never mutates active documents or the local journal. */
final class SyncInbox {
    private SyncInbox(){}
    enum Choice { KEEP_LOCAL, KEEP_REMOTE }
    record Decision(UUID incoming, UUID localHead, Choice choice, Instant decidedAt){}
    record Pending(SyncPlanner.Assessment assessment, Decision decision){}
    static void schema(Connection c)throws SQLException{
        try(var s=c.createStatement()){
            s.execute("CREATE TABLE sync_inbox (event_id TEXT PRIMARY KEY NOT NULL, device_id TEXT NOT NULL, sequence INTEGER NOT NULL, occurred_at TEXT NOT NULL, entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, action TEXT NOT NULL, base_version INTEGER NOT NULL, version INTEGER NOT NULL, parent_event_id TEXT, before_json TEXT, after_json TEXT, origin TEXT NOT NULL, batch_id TEXT, received_at TEXT NOT NULL, UNIQUE(device_id,sequence), CHECK(version=base_version+1))");
            s.execute("CREATE INDEX sync_inbox_entity ON sync_inbox(entity_type,entity_id)");
            s.execute("CREATE TABLE sync_decisions (event_id TEXT PRIMARY KEY NOT NULL REFERENCES sync_inbox(event_id), local_head TEXT, choice TEXT NOT NULL CHECK(choice IN ('KEEP_LOCAL','KEEP_REMOTE')), decided_at TEXT NOT NULL)");
        }
    }
    static int receive(Connection c,UUID localDevice,List<SyncEvent> events)throws SQLException{
        if(events.size()>500)throw new IllegalArgumentException("Lote muito grande");long total=0;for(var e:events){total+=(long)size(e.beforeJson())+size(e.afterJson());if(total>2L*LocalData.LIMIT)throw new IllegalArgumentException("Lote excede limite de conteúdo");}int inserted=0;
        for(var e:events){validate(e);var existing=find(c,"sync_events",e.eventId());if(existing==null)existing=find(c,"sync_inbox",e.eventId());
            if(existing!=null){if(!existing.equals(e))throw new SQLException("UUID de evento reutilizado com conteúdo diferente");continue;}
            try(var p=c.prepareStatement("SELECT 1 FROM sync_events WHERE device_id=? AND origin_sequence=?")){p.setString(1,e.deviceId().toString());p.setLong(2,e.sequence());try(var r=p.executeQuery()){if(r.next())throw new SQLException("Sequência de origem reutilizada");}}
            if(e.deviceId().equals(localDevice))throw new SQLException("Evento desconhecido declara identidade local");
            try(var p=c.prepareStatement("INSERT INTO sync_inbox(event_id,device_id,sequence,occurred_at,entity_type,entity_id,action,base_version,version,parent_event_id,before_json,after_json,origin,batch_id,received_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")){
                p.setString(1,e.eventId().toString());p.setString(2,e.deviceId().toString());p.setLong(3,e.sequence());p.setString(4,e.occurredAt().toString());p.setString(5,e.entityType());p.setString(6,e.entityId());p.setString(7,e.action());p.setLong(8,e.baseVersion());p.setLong(9,e.version());p.setString(10,Objects.toString(e.parentEventId(),null));p.setString(11,e.beforeJson());p.setString(12,e.afterJson());p.setString(13,e.origin());p.setString(14,Objects.toString(e.batchId(),null));p.setString(15,Instant.now().toString());p.executeUpdate();inserted++;
            }
        }return inserted;
    }
    private static void validate(SyncEvent e){
        if(e.version()<1 || !Set.of("TASK","GOAL","SESSION","SETTING","NOTIFICATION","TEMPLATES","FOCUS","MAINTENANCE").contains(e.entityType()) || e.entityId().isBlank()||e.entityId().length()>512||e.action().isBlank()||e.action().length()>64||!Set.of("LOCAL","BASELINE","MAINTENANCE","RESOLUTION").contains(e.origin())||size(e.beforeJson())>LocalData.LIMIT||size(e.afterJson())>LocalData.LIMIT)throw new IllegalArgumentException("Evento inválido");
        if(Set.of("TASK","GOAL","SESSION","MAINTENANCE").contains(e.entityType()))UUID.fromString(e.entityId());
        if(e.entityType().equals("FOCUS")&&!e.entityId().equals("active"))throw new IllegalArgumentException("Entidade de foco inválida");
        if(e.entityType().equals("TEMPLATES")&&!e.entityId().equals("personal"))throw new IllegalArgumentException("Entidade de modelos inválida");
        if(SyncPlanner.resolution(e)&&(!e.action().equals("RESOLVE")||e.parentEventId()==null||e.batchId()==null||e.batchId().equals(e.parentEventId())))throw new IllegalArgumentException("Resolução inválida");
        if(SyncPlanner.maintenance(e)&&e.batchId()==null)throw new IllegalArgumentException("Manutenção sem lote");
    }
    private static int size(String s){return s==null?0:s.length();}
    private static UUID uuid(String s){return s==null?null:UUID.fromString(s);}
    private static SyncEvent event(ResultSet r,boolean journal)throws SQLException{return new SyncEvent(uuid(r.getString("event_id")),uuid(r.getString("device_id")),r.getLong(journal?"origin_sequence":"sequence"),Instant.parse(r.getString("occurred_at")),r.getString("entity_type"),r.getString("entity_id"),r.getString("action"),r.getLong("base_version"),r.getLong("version"),uuid(r.getString("parent_event_id")),r.getString("before_json"),r.getString("after_json"),r.getString("origin"),uuid(r.getString("batch_id")));}
    static SyncEvent find(Connection c,String table,UUID id)throws SQLException{try(var p=c.prepareStatement("SELECT * FROM "+table+" WHERE event_id=?")){p.setString(1,id.toString());try(var r=p.executeQuery()){return r.next()?event(r,table.equals("sync_events")):null;}}}
    static List<SyncEvent> readRaw(Connection c,String table)throws SQLException{var result=new ArrayList<SyncEvent>();try(var s=c.createStatement();var r=s.executeQuery("SELECT * FROM "+table)){while(r.next())result.add(event(r,table.equals("sync_events")));}return result;}
    static List<SyncEvent> read(Connection c,String table)throws SQLException{var raw=readRaw(c,table);return table.equals("sync_inbox")?SyncReset.eligible(SyncReset.latest(c),raw):raw;}
    static List<Pending> pending(Connection c)throws SQLException{
        Map<UUID,Decision> decisions=new HashMap<>();try(var s=c.createStatement();var r=s.executeQuery("SELECT * FROM sync_decisions")){while(r.next()){var d=new Decision(uuid(r.getString("event_id")),uuid(r.getString("local_head")),Choice.valueOf(r.getString("choice")),Instant.parse(r.getString("decided_at")));decisions.put(d.incoming(),d);}}
        var remote=read(c,"sync_inbox");if(remote.isEmpty())return List.of();
        var local=read(c,"sync_events");var assessed=SyncPlanner.inspect(local,remote,heads(c,local));
        Set<UUID> superseded=new HashSet<>();for(var a:assessed)if(a.state()==SyncPlanner.State.CONFLICT&&a.incoming().parentEventId()!=null)superseded.add(a.incoming().parentEventId());
        var out=new ArrayList<Pending>();for(var a:assessed){var d=decisions.get(a.incoming().eventId());if(d!=null&&(!Objects.equals(d.localHead(),headId(a))||a.state()!=SyncPlanner.State.CONFLICT||superseded.contains(a.incoming().eventId())))d=null;out.add(new Pending(a,d));}return List.copyOf(out);
    }
    static Map<SyncPlanner.Key,SyncEvent> heads(Connection c,List<SyncEvent> local)throws SQLException{
        Map<UUID,SyncEvent> known=new HashMap<>();for(var e:local)known.put(e.eventId(),e);Map<SyncPlanner.Key,SyncEvent> out=new HashMap<>();
        try(var s=c.createStatement();var r=s.executeQuery("SELECT * FROM sync_heads")){while(r.next()){var e=known.get(uuid(r.getString("event_id")));if(e==null||!e.entityType().equals(r.getString("entity_type"))||!e.entityId().equals(r.getString("entity_id"))||e.version()!=r.getLong("version")||!Objects.equals(e.afterJson(),r.getString("payload")))throw new SQLException("Head inconsistente");out.put(SyncPlanner.Key.of(e),e);}}return out;
    }
    static List<Pending> conflicts(Connection c)throws SQLException{
        var all=pending(c);Set<UUID> parents=new HashSet<>();for(var p:all)if(p.assessment().state()==SyncPlanner.State.CONFLICT&&p.assessment().incoming().parentEventId()!=null)parents.add(p.assessment().incoming().parentEventId());
        return all.stream().filter(p->p.assessment().state()==SyncPlanner.State.CONFLICT&&!parents.contains(p.assessment().incoming().eventId())).toList();
    }
    private static UUID headId(SyncPlanner.Assessment a){return a.localHead()==null?null:a.localHead().eventId();}
    static void decide(Connection c,UUID incoming,UUID expectedHead,Choice choice)throws SQLException{
        Objects.requireNonNull(choice);var p=conflicts(c).stream().filter(x->x.assessment().incoming().eventId().equals(incoming)).findFirst().orElseThrow(()->new SQLException("Evento não encontrado"));
        if(p.assessment().state()!=SyncPlanner.State.CONFLICT||!Objects.equals(expectedHead,headId(p.assessment())))throw new SQLException("Conflito mudou; atualize a lista");
        try(var st=c.prepareStatement("INSERT INTO sync_decisions(event_id,local_head,choice,decided_at) VALUES(?,?,?,?) ON CONFLICT(event_id) DO UPDATE SET local_head=excluded.local_head,choice=excluded.choice,decided_at=excluded.decided_at")){st.setString(1,incoming.toString());st.setString(2,Objects.toString(expectedHead,null));st.setString(3,choice.name());st.setString(4,Instant.now().toString());st.executeUpdate();}
    }
}
