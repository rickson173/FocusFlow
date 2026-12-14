package io.github.dcckaue.focusflow;
import io.github.dcckaue.focusflow.core.*;
import java.nio.file.*;
import java.sql.*;
import java.time.Instant;
import java.util.*;
public final class SyncApplyIntegrationTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static TaskStore.Task task(UUID id,String title){return new TaskStore.Task(id,title,"",null,null,TaskStore.Priority.NORMAL,false);}
    static List<SyncEvent> all()throws Exception{return LocalData.eventPage(0,100).events();}
    static SyncEvent remote(UUID device,long seq,UUID id,String title){return new SyncEvent(UUID.randomUUID(),device,seq,Instant.EPOCH,"TASK",id.toString(),"CREATE",0,1,null,null,EventChanges.json(Map.of("title",title)),"LOCAL",null);}
    public static void main(String[] args)throws Exception{
        Path pc=Files.createTempDirectory("ff077-pc-"),phone=Files.createTempDirectory("ff077-phone-");UUID id=UUID.randomUUID(),device=UUID.randomUUID();var a=new TaskStore(pc.resolve("tasks.properties"));var b=new TaskStore(phone.resolve("tasks.properties"));
        // Build actual v3 schema and populate it via the old code path.
        a.save(List.of(task(id,"Original")));byte[] old=Files.readAllBytes(pc.resolve("tasks.properties"));
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+pc.resolve(LocalData.DATABASE));var s=c.createStatement()){
            s.execute("CREATE TABLE metadata(key TEXT PRIMARY KEY NOT NULL,value TEXT NOT NULL)");s.execute("CREATE TABLE documents(name TEXT PRIMARY KEY NOT NULL,payload BLOB NOT NULL,revision INTEGER NOT NULL CHECK(revision>0),updated_at TEXT NOT NULL)");
            try(var p=c.prepareStatement("INSERT INTO metadata VALUES('device_id',?)")){p.setString(1,device.toString());p.executeUpdate();}
            LocalData.upsert(c,"tasks.properties",old);EventJournal.schema(c);SyncInbox.schema(c);for(var change:EventChanges.diff("tasks.properties",null,old))EventJournal.append(c,device,change,"BASELINE",UUID.randomUUID(),Instant.now());s.execute("PRAGMA user_version=3");
        }
        LocalData.open(pc);SyncEvent root,local;try{root=all().get(0);check(root.sequence()==1,"migration retains sequence");}finally{LocalData.close();}
        Files.copy(pc.resolve(LocalData.DATABASE),phone.resolve(LocalData.DATABASE));UUID phoneId=UUID.randomUUID();try(var c=DriverManager.getConnection("jdbc:sqlite:"+phone.resolve(LocalData.DATABASE));var p=c.prepareStatement("UPDATE metadata SET value=? WHERE key='device_id'")){p.setString(1,phoneId.toString());p.executeUpdate();}
        LocalData.open(pc);try{a.save(List.of(task(id,"PC")));local=all().get(1);}finally{LocalData.close();}
        LocalData.open(phone);SyncEvent remote;try{b.save(List.of(task(id,"Mobile")));remote=all().get(1);check(remote.sequence()==1,"origin seq independent");}finally{LocalData.close();}
        LocalData.open(pc);List<SyncEvent> export;SyncEvent merge;try{
            var independent=remote(UUID.randomUUID(),2,UUID.randomUUID(),"Independente");LocalData.receiveEvents(List.of(remote,independent));check(LocalData.applyPlanning()==1,"independent applied through automatic planning mode");check(a.load().size()==2,"two tasks");
            check(LocalData.syncConflicts().size()==1,"one conflict");LocalData.decideSync(remote.eventId(),local.eventId(),SyncInbox.Choice.KEEP_REMOTE);check(LocalData.syncConflicts().get(0).decision().choice()==SyncInbox.Choice.KEEP_REMOTE,"choice stored before application");try{LocalData.resolveSync(remote.eventId(),root.eventId(),SyncInbox.Choice.KEEP_REMOTE);throw new AssertionError("stale");}catch(java.io.IOException expected){}
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+pc.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("CREATE TRIGGER deny_sync BEFORE INSERT ON sync_events WHEN NEW.origin='RESOLUTION' BEGIN SELECT RAISE(ABORT,'test'); END");}
            try{LocalData.resolveSync(remote.eventId(),local.eventId(),SyncInbox.Choice.KEEP_REMOTE);throw new AssertionError("rollback");}catch(java.io.IOException expected){}
            check(a.load().get(0).title().equals("PC")&&LocalData.syncConflicts().size()==1,"resolution rollback");
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+pc.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("DROP TRIGGER deny_sync");}
            LocalData.resolveSync(remote.eventId(),local.eventId(),SyncInbox.Choice.KEEP_REMOTE);check(a.load().get(0).title().equals("Mobile"),"remote selected");check(LocalData.syncConflicts().isEmpty(),"resolved");check(LocalData.receiveEvents(List.of(remote))==0,"echo ignored");export=all();merge=export.get(export.size()-1);check(merge.origin().equals("RESOLUTION")&&merge.batchId().equals(remote.eventId())&&merge.parentEventId().equals(local.eventId()),"both parents");
            var page=LocalData.eventPage(2,1);check(page.cursor()==3&&page.events().get(0).sequence()==2,"cursor distinct");
        }finally{LocalData.close();}
        LocalData.open(phone);try{
            LocalData.receiveEvents(List.of(merge,local));check(LocalData.applyReady()==1,"merge received before branch");check(b.load().get(0).title().equals("Mobile"),"convergence");check(LocalData.syncConflicts().isEmpty(),"no old fork");check(LocalData.receiveEvents(List.of(merge,local))==0,"no duplicates");
            b.save(List.of(task(id,"Depois")));var last=all().get(all().size()-1);check(last.parentEventId().equals(merge.eventId()),"next edit descends merge");
        }finally{LocalData.close();}
        System.out.println("SyncApplyIntegrationTest OK");
    }
}
