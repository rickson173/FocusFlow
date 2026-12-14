package io.github.dcckaue.focusflow;
import io.github.dcckaue.focusflow.core.*;
import java.time.*;
import java.util.*;
public final class SyncTemporalTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    interface Run{void run()throws Exception;}
    static void fail(Run r)throws Exception{try{r.run();throw new AssertionError("expected IOException");}catch(java.io.IOException expected){}}
    static final Instant T=Instant.parse("2026-12-13T12:00:00Z");
    static FocusSnapshot snapshot(UUID id,FocusSnapshot.State state,long remaining,Instant observed){return new FocusSnapshot(id,FocusSnapshot.Phase.FOCUS,state,T,observed,remaining,25,null,null,"Sem objetivo","Sem tarefa");}
    static String json(FocusSnapshot s){return EventChanges.json(s.fields());}
    static String history(FocusSnapshot s){return EventChanges.json(Map.of("goal","","task","","goalName",s.goalName(),"taskName",s.taskName(),"minutes","25","start",s.startedAt().toString(),"end",T.plusSeconds(1500).toString()));}
    public static void main(String[] args)throws Exception{
        UUID id=UUID.randomUUID(),device=UUID.randomUUID(),batch=UUID.randomUUID();var s=snapshot(id,FocusSnapshot.State.RUNNING,1500000,T);var paused=snapshot(id,FocusSnapshot.State.PAUSED,1200000,T.plusSeconds(300));var resumed=snapshot(id,FocusSnapshot.State.RUNNING,1200000,T.plusSeconds(400));
        check(SyncTemporal.decode(json(s)).equals(s),"codec");check(s.remainingAt(T.plusSeconds(5),2000)==1493000,"offset");check(s.remainingAt(T.minusSeconds(1),0)==1500000,"negative elapsed clamped");check(s.remainingAt(T.plusSeconds(2000),0)==0,"expired");check(paused.remainingAt(T.plusSeconds(10000),0)==1200000,"paused unaffected");
        long[] mono={10};var timer=new Countdown(()->mono[0]);timer.restore(s,T.plusSeconds(10),0);mono[0]+=3_000_000_000L;check(timer.remainingMillis()==1487000,"monotonic restored");timer.restore(paused,T.plusSeconds(1000),0);mono[0]+=20_000_000_000L;check(timer.remainingMillis()==1200000,"restored pause");timer.restore(s,T.plusSeconds(1600),0);check(timer.poll()&&!timer.poll(),"expiration once");
        SyncTemporal.validate("START",null,json(s),T);SyncTemporal.validate("PAUSE",json(s),json(paused),paused.observedAt());SyncTemporal.validate("RESUME",json(paused),json(resumed),resumed.observedAt());SyncTemporal.validate("FINISH",json(resumed),null,T.plusSeconds(1600));fail(()->SyncTemporal.validate("RESUME",json(s),json(resumed),resumed.observedAt()));fail(()->SyncTemporal.validate("PAUSE",json(s),json(snapshot(UUID.randomUUID(),FocusSnapshot.State.PAUSED,1200000,paused.observedAt())),paused.observedAt()));
        var finish=new SyncEvent(UUID.randomUUID(),device,5,T.plusSeconds(1600),"FOCUS","active","FINISH",3,4,UUID.randomUUID(),json(resumed),null,"LOCAL",batch);var session=new SyncEvent(UUID.randomUUID(),device,4,finish.occurredAt(),"SESSION",id.toString(),"CREATE",0,1,null,null,history(s),"LOCAL",batch);
        check(SyncTemporal.linked(finish,session),"linked");var other=new SyncEvent(UUID.randomUUID(),device,4,finish.occurredAt(),"SESSION",id.toString(),"CREATE",0,1,null,null,history(s),"LOCAL",UUID.randomUUID());check(!SyncTemporal.linked(finish,other),"wrong batch");
        byte[] doc=SyncMaterializer.materialize(session,null,null,session.afterJson());check(EventChanges.entities("sessions.properties",doc).size()==1,"single history");fail(()->SyncMaterializer.materialize(session,doc,null,session.afterJson()));
        var startA=new SyncEvent(UUID.randomUUID(),device,1,T,"FOCUS","active","START",0,1,null,null,json(s),"LOCAL",null);var startB=new SyncEvent(UUID.randomUUID(),UUID.randomUUID(),1,T.plusSeconds(3),"FOCUS","active","START",0,1,null,null,json(snapshot(UUID.randomUUID(),FocusSnapshot.State.RUNNING,1500000,T.plusSeconds(3))),"LOCAL",null);check(SyncPlanner.inspect(List.of(startA),List.of(startB)).get(0).state()==SyncPlanner.State.CONFLICT,"simultaneous starts");
        System.out.println("SyncTemporalTest OK");
    }
}
