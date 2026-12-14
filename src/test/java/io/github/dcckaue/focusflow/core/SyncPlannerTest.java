package io.github.dcckaue.focusflow.core;
import java.time.Instant;
import java.util.*;
import static io.github.dcckaue.focusflow.core.SyncPlanner.State.*;
public final class SyncPlannerTest {
    static final UUID PC=UUID.randomUUID(), PHONE=UUID.randomUUID();static long seq;
    static SyncEvent event(UUID device,String type,String id,SyncEvent parent,String value,String origin){return new SyncEvent(UUID.randomUUID(),device,++seq,Instant.EPOCH.minusSeconds(seq),type,id,value==null?"DELETE":"UPDATE",parent==null?0:parent.version(),parent==null?1:parent.version()+1,parent==null?null:parent.eventId(),parent==null?null:parent.afterJson(),value,origin,origin.equals("MAINTENANCE")?UUID.randomUUID():null);}
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static void state(List<SyncEvent> local,List<SyncEvent> remote,SyncEvent e,SyncPlanner.State expected){var got=SyncPlanner.inspect(local,remote).stream().filter(x->x.incoming().equals(e)).findFirst().orElseThrow().state();check(got==expected,expected+" != "+got);}
    public static void main(String[] args){
        var root=event(PC,"TASK","a",null,"a","LOCAL");var edit=event(PC,"TASK","a",root,"b","LOCAL");var peer=event(PHONE,"TASK","a",root,"c","LOCAL");var child=event(PHONE,"TASK","a",peer,"d","LOCAL");var other=event(PHONE,"TASK","b",null,"x","LOCAL");
        state(List.of(root,edit),List.of(peer,other),peer,CONFLICT);state(List.of(root,edit),List.of(peer,other),other,READY);
        state(List.of(root),List.of(peer,child),peer,READY);state(List.of(root),List.of(child,peer),child,WAITING_PARENT);state(List.of(root),List.of(child),child,WAITING_PARENT);
        state(List.of(root,edit),List.of(child,peer),child,CONFLICT);
        var sibling=event(PHONE,"TASK","a",root,"e","LOCAL");state(List.of(root),List.of(peer,sibling),peer,CONFLICT);state(List.of(root),List.of(peer,sibling,child),child,CONFLICT);
        var deleted=event(PC,"TASK","a",root,null,"LOCAL");state(List.of(root,deleted),List.of(peer),peer,CONFLICT);
        var maintenance=event(PHONE,"TASK","a",root,null,"MAINTENANCE");var after=event(PHONE,"TASK","a",maintenance,"new","LOCAL");state(List.of(root),List.of(maintenance,after),maintenance,MAINTENANCE);state(List.of(root),List.of(after,maintenance),after,MAINTENANCE);
        var wrong=event(PHONE,"TASK","b",root,"bad","LOCAL");state(List.of(root),List.of(wrong),wrong,INVALID);
        var f1=event(PC,"FOCUS","active",null,"run1","LOCAL");var f2=event(PHONE,"FOCUS","active",null,"run2","LOCAL");state(List.of(f1),List.of(f2),f2,CONFLICT);
        check(SyncPlanner.inspect(List.of(root),List.of(root)).isEmpty(),"echo ignored");
        // wall clock goes backwards in every generated event, yet ancestry determines ordering
        var next=event(PHONE,"TASK","a",edit,"next","LOCAL");state(List.of(root,edit),List.of(next),next,READY);
        System.out.println("SyncPlannerTest OK");
    }
}
