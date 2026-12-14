package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.*;
import java.io.IOException;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** A focus completion and its history entry must commit as one unit. */
final class SyncTemporal {
    private SyncTemporal(){}
    static FocusSnapshot decode(String payload)throws IOException{
        if(payload==null)return null;
        try{return FocusSnapshot.from(SyncMaterializer.decode(payload));}catch(RuntimeException ex){throw new IOException("Estado do cronômetro inválido",ex);}
    }
    static void validate(String action,String before,String after,Instant occurredAt)throws IOException{
        try{var a=decode(before);var b=decode(after);FocusSnapshot.validateTransition(action,a,b);if(b!=null&&!b.observedAt().equals(occurredAt))throw new IllegalArgumentException("Observation differs from event");}
        catch(RuntimeException ex){throw new IOException("Transição do cronômetro inválida",ex);}
    }
    static boolean focus(SyncEvent e){return e.entityType().equals("FOCUS")&&e.entityId().equals("active");}
    static boolean history(SyncEvent e){return e.entityType().equals("SESSION");}
    static boolean baseline(SyncEvent e){return history(e)&&e.origin().equals("BASELINE")&&e.action().equals("CREATE")&&e.beforeJson()==null&&e.afterJson()!=null;}
    static void validateHistory(FocusSnapshot snapshot,String id,String payload)throws IOException{
        if(snapshot==null||snapshot.phase()!=FocusSnapshot.Phase.FOCUS||!snapshot.intervalId().toString().equals(id)||payload==null)throw new IOException("Histórico não corresponde ao intervalo");
        var m=SyncMaterializer.decode(payload);
        try{if(!m.keySet().equals(Set.of("goal","task","goalName","taskName","minutes","start","end"))||!Objects.equals(m.get("goal"),Objects.toString(snapshot.goalId(),""))||!Objects.equals(m.get("task"),Objects.toString(snapshot.taskId(),""))||!Objects.equals(m.get("goalName"),snapshot.goalName())||!Objects.equals(m.get("taskName"),snapshot.taskName())||Integer.parseInt(m.get("minutes"))!=snapshot.durationMinutes()||!Instant.parse(m.get("start")).equals(snapshot.startedAt())||Instant.parse(m.get("end")).isBefore(snapshot.startedAt()))throw new IllegalArgumentException();}
        catch(RuntimeException ex){throw new IOException("Histórico não corresponde ao intervalo",ex);}
    }
    static boolean needsHistory(SyncEvent finish)throws IOException{return focus(finish)&&finish.action().equals("FINISH")&&decode(finish.beforeJson()).phase()==FocusSnapshot.Phase.FOCUS;}
    /** Old 075–077 events have no batch; adjacent original sequence and matching interval are required. */
    static boolean linked(SyncEvent finish,SyncEvent session)throws IOException{
        if(!needsHistory(finish)||!history(session)||!session.action().equals("CREATE")||!session.origin().equals("LOCAL")||session.beforeJson()!=null||session.afterJson()==null||!finish.deviceId().equals(session.deviceId())||!finish.occurredAt().equals(session.occurredAt())||session.sequence()!=finish.sequence()-1||!Objects.equals(finish.batchId(),session.batchId()))return false;
        var snapshot=decode(finish.beforeJson());if(!snapshot.intervalId().toString().equals(session.entityId()))return false;
        validateHistory(snapshot,session.entityId(),session.afterJson());return true;
    }
    /** Completed branches need explicit history reconciliation; do not erase or double count them. */
    static boolean safeFork(Connection c,SyncEvent a,SyncEvent b)throws SQLException,IOException{
        if(!focus(a))return true;
        Map<UUID,SyncEvent> known=new HashMap<>();for(var e:SyncInbox.read(c,"sync_events"))known.put(e.eventId(),e);for(var e:SyncInbox.read(c,"sync_inbox"))known.put(e.eventId(),e);
        Map<UUID,Boolean> left=new HashMap<>();boolean blocked=false;for(var e=a;e!=null;e=known.get(e.parentEventId())){left.put(e.eventId(),blocked);blocked|=e.action().equals("FINISH")||SyncPlanner.resolution(e);if(e.parentEventId()==null)break;if(!known.containsKey(e.parentEventId()))return false;}
        boolean right=false;for(var e=b;e!=null;e=known.get(e.parentEventId())){if(left.containsKey(e.eventId()))return !left.get(e.eventId())&&!right;right|=e.action().equals("FINISH")||SyncPlanner.resolution(e);if(e.parentEventId()==null)break;if(!known.containsKey(e.parentEventId()))return false;}
        return !blocked&&!right;
    }
}
