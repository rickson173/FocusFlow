package io.github.dcckaue.focusflow.core;

import java.util.*;

/** Pure, transport-independent causal comparison. Wall clock is display metadata only. */
public final class SyncPlanner {
    private SyncPlanner() {}
    public enum State { READY, WAITING_PARENT, CONFLICT, MAINTENANCE, INVALID }
    public record Key(String type,String id) { public static Key of(SyncEvent e){return new Key(e.entityType(),e.entityId());} }
    public record Assessment(SyncEvent incoming, SyncEvent localHead, State state) {}
    public static boolean maintenance(SyncEvent e){return "MAINTENANCE".equals(e.origin()) || "MAINTENANCE".equals(e.entityType());}
    /** Local journal must be complete. Incoming is the durable, uncommitted inbox. */
    public static List<Assessment> inspect(Collection<SyncEvent> local, Collection<SyncEvent> incoming) {
        Map<Key,SyncEvent> heads=new HashMap<>();for(var e:local)heads.merge(Key.of(e),e,(a,b)->a.version()>b.version()?a:b);
        return inspect(local,incoming,heads);
    }
    /** Explicit heads are necessary when the journal contains discarded branches. */
    public static List<Assessment> inspect(Collection<SyncEvent> local,Collection<SyncEvent> incoming,Map<Key,SyncEvent> heads){
        Map<UUID,SyncEvent> known=new HashMap<>();Set<UUID> committed=new HashSet<>();
        for(var e:local){known.put(e.eventId(),e);committed.add(e.eventId());}
        Map<Key,Map<UUID,Integer>> siblings=new HashMap<>();
        for(var e:incoming){if(committed.contains(e.eventId()))continue;known.put(e.eventId(),e);siblings.computeIfAbsent(Key.of(e),k->new HashMap<>()).merge(e.parentEventId(),1,Integer::sum);}
        List<Assessment> result=new ArrayList<>();
        for(var e:incoming){if(committed.contains(e.eventId()))continue;var head=heads.get(Key.of(e)); State state=resolution(e)?State.WAITING_PARENT:classify(e,head,known,committed,siblings.get(Key.of(e)));result.add(new Assessment(e,head,state));}
        result.sort(Comparator.comparing((Assessment a)->a.incoming().entityType()).thenComparing(a->a.incoming().entityId()).thenComparingLong(a->a.incoming().version()).thenComparing(a->a.incoming().eventId()));
        return List.copyOf(result);
    }
    public static boolean resolution(SyncEvent e){return "RESOLUTION".equals(e.origin());}
    private static State classify(SyncEvent event,SyncEvent head,Map<UUID,SyncEvent> known,Set<UUID> committed,Map<UUID,Integer> siblings){
        SyncEvent e=event;boolean waiting=false, fork=false, blocked=false;
        while(true){
            if(maintenance(e))blocked=true;
            if(resolution(e))return blocked?State.MAINTENANCE:State.WAITING_PARENT;
            if(siblings.getOrDefault(e.parentEventId(),0)>1)fork=true;
            UUID parent=e.parentEventId();
            if(parent==null){if(e.beforeJson()!=null)return State.INVALID; if(blocked)return State.MAINTENANCE; if(fork||head!=null)return State.CONFLICT;return waiting?State.WAITING_PARENT:State.READY;}
            var p=known.get(parent);if(p==null)return blocked?State.MAINTENANCE:State.WAITING_PARENT;
            if(!Key.of(p).equals(Key.of(e))||p.version()!=e.baseVersion()||!Objects.equals(p.afterJson(),e.beforeJson()))return State.INVALID;
            if(committed.contains(parent)){if(blocked)return State.MAINTENANCE;if(fork||head==null||!head.eventId().equals(parent))return State.CONFLICT;return waiting?State.WAITING_PARENT:State.READY;}
            waiting=true;e=p; // version decreases strictly, so a malformed cycle cannot loop
        }
    }
}
