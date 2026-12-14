package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
public final class EventJournalIntegrationTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void fail(Throwing r)throws Exception{try{r.run();throw new AssertionError("expected failure");}catch(java.io.IOException expected){}}
    interface Throwing{void run()throws Exception;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("ff075-");UUID device=UUID.randomUUID(),id=UUID.randomUUID();
        var store=new TaskStore(dir.resolve("tasks.properties"));var task=new TaskStore.Task(id,"Estudar","",null,null,TaskStore.Priority.NORMAL,false);
        store.save(List.of(task));byte[] old=Files.readAllBytes(dir.resolve("tasks.properties"));
        // Simulate the existing 074 database precisely, without reimporting legacy files.
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var st=c.createStatement()){
            st.execute("CREATE TABLE metadata(key TEXT PRIMARY KEY NOT NULL,value TEXT NOT NULL)");st.execute("CREATE TABLE documents(name TEXT PRIMARY KEY NOT NULL,payload BLOB NOT NULL,revision INTEGER NOT NULL CHECK(revision>0),updated_at TEXT NOT NULL)");st.execute("PRAGMA user_version=1");
            try(var p=c.prepareStatement("INSERT INTO metadata VALUES(?,?)")){p.setString(1,"device_id");p.setString(2,device.toString());p.executeUpdate();}
            try(var p=c.prepareStatement("INSERT INTO documents VALUES(?,?,1,?)")){p.setString(1,"tasks.properties");p.setBytes(2,old);p.setString(3,Instant.now().toString());p.executeUpdate();}
        }
        LocalData.open(dir);try{
            check(LocalData.deviceId().equals(device),"device identity");var events=LocalData.eventsAfter(0,100);check(events.size()==1&&events.get(0).origin().equals("BASELINE"),"baseline");var first=events.get(0);
            store.save(List.of(task));check(LocalData.eventsAfter(0,100).size()==1,"no-op");
            var done=new TaskStore.Task(id,"Estudar","",null,null,TaskStore.Priority.NORMAL,true);store.save(List.of(done));var second=LocalData.eventsAfter(first.sequence(),100).get(0);check(second.parentEventId().equals(first.eventId())&&second.version()==2&&second.action().equals("COMPLETE"),"ancestry");
            store.save(List.of());var deletion=LocalData.eventsAfter(second.sequence(),100).get(0);check(deletion.version()==3&&deletion.afterJson()==null,"tombstone");store.save(List.of(task));check(LocalData.eventsAfter(deletion.sequence(),100).get(0).version()==4,"recreate continues version");
            var before=LocalData.eventsAfter(0,100);try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("CREATE TRIGGER deny_write BEFORE INSERT ON documents BEGIN SELECT RAISE(ABORT,'test'); END");}
            fail(()->store.save(List.of(done)));check(store.load().equals(List.of(task))&&LocalData.eventsAfter(0,100).equals(before),"journal and data rollback together");
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("DROP TRIGGER deny_write");}
            Instant now=Instant.now();UUID interval=UUID.randomUUID();var runningSnapshot=new io.github.dcckaue.focusflow.core.FocusSnapshot(interval,io.github.dcckaue.focusflow.core.FocusSnapshot.Phase.FOCUS,io.github.dcckaue.focusflow.core.FocusSnapshot.State.RUNNING,now,now,1500000,25,null,null,"Sem objetivo","Sem tarefa");String running=EventChanges.json(runningSnapshot.fields());
            var fields=new TreeMap<>(runningSnapshot.fields());fields.put("state","PAUSED");fields.put("observedAt",now.minusSeconds(5).toString());fields.put("remainingMillis","1200000");String paused=EventChanges.json(fields);LocalData.focusEvent("START",running,now);fail(()->LocalData.focusEvent("START",running,now));LocalData.focusEvent("PAUSE",paused,now.minusSeconds(5));fields.put("state","RUNNING");fields.put("observedAt",now.toString());LocalData.focusEvent("RESUME",EventChanges.json(fields),now); // causal sequence, not wall time
            var session=new SessionStore.FocusSession(interval,null,null,"Sem objetivo","Sem tarefa",25,now,now.plusSeconds(1500));var history=new SessionStore(dir.resolve("sessions.properties"));history.save(List.of(session),true);check(history.load().equals(List.of(session)),"atomic focus history");
            var last=LocalData.eventsAfter(0,100);check(last.get(last.size()-1).action().equals("FINISH")&&last.get(last.size()-1).batchId().equals(last.get(last.size()-2).batchId()),"finish journal batch");
            fields=new TreeMap<>(runningSnapshot.fields());fields.put("intervalId",UUID.randomUUID().toString());LocalData.focusEvent("START",EventChanges.json(fields),now);
        }finally{LocalData.close();}
        LocalData.open(dir);try{check(LocalData.activeFocus()!=null,"valid focus survives restart");LocalData.focusEvent("CANCEL",null,Instant.now());var events=LocalData.eventsAfter(0,100);long base=events.get(events.size()-1).sequence();LocalData.replaceAll(dir,Map.of());var batch=LocalData.eventsAfter(base,100);check(batch.get(0).entityType().equals("MAINTENANCE")&&batch.stream().allMatch(e->e.batchId().equals(batch.get(0).batchId())),"maintenance batch");check(LocalData.snapshot(dir).isEmpty(),"active records cleared");}finally{LocalData.close();}
        System.out.println("EventJournalIntegrationTest OK");
    }
}
