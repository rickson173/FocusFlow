package io.github.dcckaue.focusflow;
import io.github.dcckaue.focusflow.core.*;
import java.nio.file.*;
import java.time.*;
import java.sql.*;
import java.util.*;
public final class SyncInboxIntegrationTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static SyncEvent remote(UUID device,long seq,SyncEvent parent,String id,String payload){return new SyncEvent(UUID.randomUUID(),device,seq,Instant.now().minusSeconds(seq),"TASK",id,"UPDATE",parent==null?0:parent.version(),parent==null?1:parent.version()+1,parent==null?null:parent.eventId(),parent==null?null:parent.afterJson(),payload,"LOCAL",null);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("ff076-");UUID taskId=UUID.randomUUID(),phone=UUID.randomUUID();var store=new TaskStore(dir.resolve("tasks.properties"));var task=new TaskStore.Task(taskId,"Original","",null,null,TaskStore.Priority.NORMAL,false);store.save(List.of(task));
        LocalData.open(dir);try{check(LocalData.eventsAfter(0,100).size()==1,"baseline");}finally{LocalData.close();}
        // Reconstruct v2 database to exercise v2 -> v3 migration.
        try(var c=DriverManager.getConnection("jdbc:sqlite:"+dir.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("DROP TABLE sync_decisions");s.execute("DROP TABLE sync_inbox");s.execute("PRAGMA user_version=2");}
        LocalData.open(dir);SyncEvent competing;UUID localHead;
        try{
            var root=LocalData.eventsAfter(0,100).get(0);var edited=new TaskStore.Task(taskId,"PC edit","",null,null,TaskStore.Priority.NORMAL,false);store.save(List.of(edited));localHead=LocalData.eventsAfter(0,100).get(1).eventId();
            competing=remote(phone,1,root,taskId.toString(),EventChanges.json(Map.of("title","Mobile edit")));var independent=remote(phone,2,null,UUID.randomUUID().toString(),"{}");
            check(LocalData.receiveEvents(List.of(competing,independent))==2,"received");check(LocalData.receiveEvents(List.of(competing,independent))==0,"duplicate");
            var pending=LocalData.pendingSync();check(pending.stream().filter(p->p.assessment().state()==SyncPlanner.State.CONFLICT).count()==1,"one conflict");check(pending.stream().filter(p->p.assessment().state()==SyncPlanner.State.READY).count()==1,"one ready");
            check(store.load().equals(List.of(edited)),"active data untouched");LocalData.decideSync(competing.eventId(),localHead,SyncInbox.Choice.KEEP_REMOTE);
            var collision=remote(phone,1,root,taskId.toString(),"{}");var extra=remote(phone,3,null,UUID.randomUUID().toString(),"{}");try{LocalData.receiveEvents(List.of(extra,collision));throw new AssertionError("expected collision");}catch(java.io.IOException expected){}
            check(LocalData.pendingSync().size()==2,"whole batch rollback");
        }finally{LocalData.close();}
        LocalData.open(dir);try{
            var p=LocalData.pendingSync().stream().filter(x->x.assessment().incoming().equals(competing)).findFirst().orElseThrow();check(p.decision()!=null&&p.decision().choice()==SyncInbox.Choice.KEEP_REMOTE,"persistent choice");
            store.save(List.of(new TaskStore.Task(taskId,"PC changed again","",null,null,TaskStore.Priority.NORMAL,false)));p=LocalData.pendingSync().stream().filter(x->x.assessment().incoming().equals(competing)).findFirst().orElseThrow();check(p.decision()==null,"stale decision invalidated");
            try{LocalData.decideSync(competing.eventId(),localHead,SyncInbox.Choice.KEEP_LOCAL);throw new AssertionError("expected stale choice");}catch(java.io.IOException expected){}
        }finally{LocalData.close();}System.out.println("SyncInboxIntegrationTest OK");
    }
}
