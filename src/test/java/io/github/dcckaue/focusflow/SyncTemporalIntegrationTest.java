package io.github.dcckaue.focusflow;
import io.github.dcckaue.focusflow.core.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
public final class SyncTemporalIntegrationTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static List<SyncEvent> all()throws Exception{return LocalData.eventPage(0,100).events();}
    public static void main(String[] args)throws Exception{
        Path a=Files.createTempDirectory("ff078-pc"),b=Files.createTempDirectory("ff078-mobile");UUID id=UUID.randomUUID();var snap=SyncTemporalTest.snapshot(id,FocusSnapshot.State.RUNNING,1500000,SyncTemporalTest.T);var store=new SessionStore(a.resolve("sessions.properties"));List<SyncEvent> events;
        LocalData.open(a);try{LocalData.focusEvent("START",SyncTemporalTest.json(snap),snap.observedAt());store.save(List.of(new SessionStore.FocusSession(id,null,null,snap.goalName(),snap.taskName(),25,snap.startedAt(),snap.startedAt().plusSeconds(1500))),true);events=all();check(events.size()==3,"start+history+finish");}finally{LocalData.close();}
        LocalData.open(b);try{
            var history=new SessionStore(b.resolve("sessions.properties"));LocalData.receiveEvents(List.of(events.get(2),events.get(0)));check(LocalData.applyReady(false)==0&&LocalData.activeFocus()==null&&history.load().isEmpty(),"manual UI does not apply temporal events");check(LocalData.applyReady()==1&&history.load().isEmpty()&&LocalData.activeFocus()!=null,"finish waits for history");
            LocalData.receiveEvents(List.of(events.get(1)));try(var c=DriverManager.getConnection("jdbc:sqlite:"+b.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("CREATE TRIGGER reject_finish BEFORE INSERT ON sync_events WHEN NEW.action='FINISH' BEGIN SELECT RAISE(ABORT,'test'); END");}
            try{LocalData.applyReady();throw new AssertionError("rollback expected");}catch(java.io.IOException expected){}check(history.load().isEmpty()&&LocalData.activeFocus()!=null,"atomic rollback");
            try(var c=DriverManager.getConnection("jdbc:sqlite:"+b.resolve(LocalData.DATABASE));var s=c.createStatement()){s.execute("DROP TRIGGER reject_finish");}check(LocalData.applyReady()==2&&history.load().size()==1&&LocalData.activeFocus()==null,"atomic completion");check(LocalData.receiveEvents(events)==0&&LocalData.applyReady()==0,"no duplicate");
        }finally{LocalData.close();}
        // Two offline roots: both stay in conflict until user chooses, then converge.
        Path c=Files.createTempDirectory("ff078-conflict");LocalData.open(c);try{var local=SyncTemporalTest.snapshot(UUID.randomUUID(),FocusSnapshot.State.RUNNING,1500000,SyncTemporalTest.T);LocalData.focusEvent("START",SyncTemporalTest.json(local),local.observedAt());var head=all().get(0);LocalData.receiveEvents(List.of(events.get(0)));check(LocalData.applyReady()==0&&LocalData.syncConflicts().size()==1,"concurrent start");LocalData.resolveSync(events.get(0).eventId(),head.eventId(),SyncInbox.Choice.KEEP_REMOTE);check(LocalData.activeFocus().intervalId().equals(id),"selected remote");LocalData.receiveEvents(List.of(events.get(1),events.get(2)));check(LocalData.applyReady()==0,"finish from pre-merge branch waits for reconciliation");}finally{LocalData.close();}
        System.out.println("SyncTemporalIntegrationTest OK");
    }
}
