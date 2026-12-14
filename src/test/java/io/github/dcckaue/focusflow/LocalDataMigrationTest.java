package io.github.dcckaue.focusflow;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import java.sql.*;

/** Integration test, needs sqlite-jdbc and its Maven runtime dependencies. */
public class LocalDataMigrationTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void fail(IO action)throws Exception{try{action.run();throw new AssertionError("Expected IOException");}catch(IOException expected){}}
    @FunctionalInterface interface IO {void run()throws Exception;}
    public static void main(String[] args)throws Exception{
        Path base=Files.createTempDirectory("ff074-test-"),dir=base.resolve("data");Files.createDirectories(dir);
        var settings=new AppSettings(dir.resolve("settings.properties"));
        var options=new AppSettings.Options(true,AppSettings.Accent.VERDE,40,7);
        var goals=new GoalStore(dir.resolve("goals.properties"));var tasks=new TaskStore(dir.resolve("tasks.properties"));
        var sessions=new SessionStore(dir.resolve("sessions.properties"));var notifications=new NotificationSettings(dir.resolve("notifications.properties"));
        var templates=new PersonalTemplates(dir.resolve("templates.properties"));
        UUID gid=UUID.randomUUID(),tid=UUID.randomUUID();LocalDate day=LocalDate.of(2026,12,13);Instant start=Instant.parse("2026-12-13T15:00:00Z");
        var goal=new GoalStore.Goal(gid,"Meta ação","Descrição",3,false,GoalStore.Period.DAILY,List.of(new GoalStore.Revision(day,3,GoalStore.Period.DAILY)));
        var task=new TaskStore.Task(tid,"Tarefa ç","Descrição",gid,day,TaskStore.Priority.ALTA,false);
        var session=new SessionStore.FocusSession(UUID.randomUUID(),gid,tid,goal.name(),task.title(),40,start,start.plusSeconds(2400));
        var note=new NotificationSettings.Options(false,true,false,true,true,true);
        var template=new PlanningTemplates.Template("Modelo",PlanningTemplates.CATEGORIES.iterator().next(),"Descrição",0,null);
        settings.save(options);goals.save(List.of(goal));tasks.save(List.of(task));sessions.save(List.of(session));notifications.save(note);templates.save(List.of(template));
        var original=LocalData.legacySnapshot(dir);UUID device;
        try {
            LocalData.open(dir);device=LocalData.deviceId();
            check(Files.isRegularFile(dir.resolve(LocalData.DATABASE)),"database");check(Files.isRegularFile(dir.resolve(LocalData.MIGRATION_BACKUP)),"backup");
            check(settings.load().equals(options)&&goals.load().equals(List.of(goal))&&tasks.load().equals(List.of(task))&&sessions.load().equals(List.of(session))&&notifications.load().equals(note)&&templates.load().equals(List.of(template)),"migration contents");
            for(var e:original.entrySet())check(Arrays.equals(e.getValue(),Files.readAllBytes(dir.resolve(e.getKey()))),"legacy unchanged");
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var st=c.createStatement();var r=st.executeQuery("SELECT count(*) FROM documents")){check(r.next()&&r.getInt(1)==6,"six migrated documents");}
            settings.save(AppSettings.DEFAULT);tasks.save(List.of());
            check(settings.load().equals(AppSettings.DEFAULT)&&tasks.load().isEmpty(),"db writes");
            Path zip=base.resolve("backup.zip");DataBackup.exportZip(dir,zip);
            settings.save(options);DataBackup.restore(dir,zip);check(settings.load().equals(AppSettings.DEFAULT)&&tasks.load().isEmpty(),"backup database contents");
            Path broken=base.resolve("bad.zip");try(var z=new ZipOutputStream(Files.newOutputStream(broken))){z.putNextEntry(new ZipEntry("../evil"));z.closeEntry();}
            fail(()->DataBackup.restore(dir,broken));check(settings.load().equals(AppSettings.DEFAULT),"invalid restore unchanged");
            // Inject an SQL failure in the middle of restoration; all earlier deletes must roll back.
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var st=c.createStatement()) {st.execute("CREATE TRIGGER reject_settings BEFORE INSERT ON documents WHEN NEW.name='settings.properties' BEGIN SELECT RAISE(ABORT,'test rollback'); END");}
            var before=LocalData.snapshot(dir);fail(()->LocalData.replaceAll(dir,Map.of("settings.properties",original.get("settings.properties"))));
            var after=LocalData.snapshot(dir);check(before.keySet().equals(after.keySet()),"rollback keys");for(String key:before.keySet())check(Arrays.equals(before.get(key),after.get(key)),"rollback payload");
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var st=c.createStatement()){st.execute("DROP TRIGGER reject_settings");}
            Path dump=DataBackup.dumpAndReset(dir,base.resolve("dumps"));check(LocalData.snapshot(dir).isEmpty()&&tasks.load().isEmpty()&&sessions.load().isEmpty(),"reset");
            check(device.equals(LocalData.deviceId()),"identity preserved after reset");DataBackup.restore(dir,dump);check(sessions.load().equals(List.of(session)),"dump restore");
        }finally{LocalData.close();}
        fail(settings::load); // not allowed to return stale legacy data while db is closed
        LocalData.open(dir);try{check(device.equals(LocalData.deviceId())&&tasks.load().isEmpty(),"reopen without reimport");}finally{LocalData.close();}
        Files.move(dir.resolve(LocalData.DATABASE),base.resolve("db.saved"));fail(()->LocalData.open(dir));check(Files.notExists(dir.resolve(LocalData.DATABASE)),"missing db not reimported");
        Path badDir=base.resolve("bad-data");Files.createDirectories(badDir);Files.writeString(badDir.resolve("sessions.properties"),"format=bad\n");fail(()->LocalData.open(badDir));check(Files.notExists(badDir.resolve(LocalData.DATABASE))&&Files.readString(badDir.resolve("sessions.properties")).equals("format=bad\n"),"invalid migration preserves legacy");
        System.out.println("LocalDataMigrationTest OK");
    }
}
