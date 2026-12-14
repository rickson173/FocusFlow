package io.github.dcckaue.focusflow;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

final class DataBackup {
    static final List<String> NAMES=List.of("goals.properties","tasks.properties","sessions.properties","notifications.properties","settings.properties","templates.properties");
    private static final int LIMIT=32*1024*1024;
    static void exportZip(Path dir,Path dest)throws IOException{
        Path target=dest.toAbsolutePath().normalize(),base=dir.toAbsolutePath().normalize();
        for(String n:NAMES)if(target.equals(base.resolve(n)))throw new IOException("Destino reservado");
        for(String n:List.of(LocalData.DATABASE,LocalData.DATABASE+"-journal",LocalData.DATABASE+"-wal",LocalData.DATABASE+"-shm",LocalData.LOCK,LocalData.MIGRATION_MARKER))if(target.equals(base.resolve(n)))throw new IOException("Destino reservado");
        writeArchive(LocalData.snapshot(dir),target);
    }
    static void writeArchive(Map<String,byte[]> data,Path dest)throws IOException{
        Path target=dest.toAbsolutePath().normalize();Path tmp=Files.createTempFile(target.getParent(),"backup-",".tmp");
        try{
            try(var z=new ZipOutputStream(Files.newOutputStream(tmp))){z.putNextEntry(new ZipEntry("focusflow-backup-v1"));z.closeEntry();for(String n:NAMES){byte[] bytes=data.get(n);if(bytes!=null){if(bytes.length>LIMIT)throw new IOException("Arquivo muito grande: "+n);z.putNextEntry(new ZipEntry(n));z.write(bytes);z.closeEntry();}}}
            // Verify contents before publishing any backup.
            try(var z=new ZipFile(tmp.toFile())){var marker=z.getEntry("focusflow-backup-v1");if(marker==null||marker.getSize()!=0||z.size()!=data.size()+1)throw new IOException("Backup incompleto");for(var e:data.entrySet()){var entry=z.getEntry(e.getKey());if(entry==null)throw new IOException("Entrada ausente");try(var in=z.getInputStream(entry)){if(!Arrays.equals(e.getValue(),in.readNBytes(LIMIT+1)))throw new IOException("Backup não confere: "+e.getKey());}}}
            AppSettings.replace(tmp,target);
        }finally{Files.deleteIfExists(tmp);}
    }
    static void restore(Path dir,Path source)throws IOException{
        if(!LocalData.isActive(dir))LocalData.snapshot(dir); // refuse restoration over inactive SQLite data
        Files.createDirectories(dir);Path stage=Files.createTempDirectory(dir,"restore-");Path old=Files.createTempDirectory(dir,"previous-");boolean keepOld=false;
        try{
            Set<String> seen=new HashSet<>();try(var z=new ZipInputStream(Files.newInputStream(source))){ZipEntry e;while((e=z.getNextEntry())!=null){String n=e.getName();if(e.isDirectory()||(!NAMES.contains(n)&&!n.equals("focusflow-backup-v1"))||!seen.add(n))throw new IOException("Entrada inválida: "+n);byte[] bytes=z.readNBytes(LIMIT+1);if(bytes.length>LIMIT)throw new IOException("Arquivo muito grande");if(n.equals("focusflow-backup-v1")){if(bytes.length!=0)throw new IOException("Marcador inválido");}else Files.write(stage.resolve(n),bytes);z.closeEntry();}}
            if(!seen.contains("focusflow-backup-v1"))throw new IOException("Backup não reconhecido");
            LocalData.validate(stage);
            if(LocalData.isActive(dir)){LocalData.replaceAll(dir,LocalData.legacySnapshot(stage));return;}
            for(String n:NAMES)if(Files.exists(dir.resolve(n)))Files.copy(dir.resolve(n),old.resolve(n));
            try{for(String n:NAMES){Path f=stage.resolve(n);if(Files.exists(f))AppSettings.replace(f,dir.resolve(n));else Files.deleteIfExists(dir.resolve(n));}}
            catch(IOException ex){try{for(String n:NAMES){Path f=old.resolve(n);if(Files.exists(f))Files.copy(f,dir.resolve(n),StandardCopyOption.REPLACE_EXISTING);else Files.deleteIfExists(dir.resolve(n));}}catch(IOException rollback){keepOld=true;ex.addSuppressed(rollback);throw new IOException("Falha na restauração. Cópia anterior em "+old,ex);}throw ex;}
        }finally{clean(stage);if(!keepOld)clean(old);}
    }
    // A verified, ordinary FocusFlow backup is required before clearing any record.
    static Path dumpAndReset(Path dir, Path documents) throws IOException {
        Files.createDirectories(documents);
        Path target = documents.resolve("FocusFlow-dump-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + "-" + UUID.randomUUID().toString().substring(0,8) + ".zip");
        exportZip(dir, target);
        // Test the actual archive with the same validator used by normal restoration.
        Path check = Files.createTempDirectory("focusflow-verify-");
        try {
            restore(check, target);
            var original=LocalData.snapshot(dir);var copy=LocalData.snapshot(check);
            for(String n:NAMES)if(!Arrays.equals(original.get(n),copy.get(n)))throw new IOException("O dump não corresponde aos dados: "+n);
        } finally { clean(check); }
        Path empty=Files.createTempFile("focusflow-empty-", ".zip");
        try {
            try(var z=new ZipOutputStream(Files.newOutputStream(empty))) { z.putNextEntry(new ZipEntry("focusflow-backup-v1")); z.closeEntry(); }
            // Reuse transactional restoration, including rollback on deletion errors.
            restore(dir, empty);
        } catch(IOException ex) { throw new IOException("Limpeza não concluída. Dump preservado em "+target,ex); }
        finally { try { Files.deleteIfExists(empty); } catch(IOException ignored) {} }
        return target;
    }
    private static void clean(Path p){try(var s=Files.list(p)){for(Path f:s.toList())Files.deleteIfExists(f);}catch(IOException ignored){}try{Files.deleteIfExists(p);}catch(IOException ignored){}}
    static String cell(String s){if(!s.isEmpty() && "=+-@\t\r\n".indexOf(s.stripLeading().isEmpty()?s.charAt(0):s.stripLeading().charAt(0))>=0)s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
    static void csv(Path dest,List<SessionStore.FocusSession> sessions)throws IOException{
        Path target=dest.toAbsolutePath(),tmp=Files.createTempFile(target.getParent(),"csv-",".tmp");try{try(var w=Files.newBufferedWriter(tmp)){w.write("\ufeffObjetivo;Tarefa;Minutos;Inicio;Fim\r\n");for(var s:sessions){w.write(cell(s.goalName())+";"+cell(s.taskName())+";"+s.minutes()+";"+cell(s.startedAt().toString())+";"+cell(s.completedAt().toString())+"\r\n");}}AppSettings.replace(tmp,target);}finally{Files.deleteIfExists(tmp);}
    }
}
