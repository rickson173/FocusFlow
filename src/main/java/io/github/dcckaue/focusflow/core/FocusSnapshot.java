package io.github.dcckaue.focusflow.core;

import java.time.*;
import java.util.*;

/** Portable snapshot. UTC is a time anchor, never an ordering rule. */
public record FocusSnapshot(UUID intervalId, Phase phase, State state, Instant startedAt,
        Instant observedAt, long remainingMillis, int durationMinutes,
        UUID goalId, UUID taskId, String goalName, String taskName) {
    public enum Phase { FOCUS, REST }
    public enum State { RUNNING, PAUSED }
    public FocusSnapshot {
        Objects.requireNonNull(intervalId); Objects.requireNonNull(phase); Objects.requireNonNull(state);
        Objects.requireNonNull(startedAt); Objects.requireNonNull(observedAt);
        if(durationMinutes<1 || durationMinutes>(phase==Phase.REST?60:180) || remainingMillis<0 || remainingMillis>durationMinutes*60_000L || (state==State.PAUSED&&remainingMillis==0)) throw new IllegalArgumentException("Invalid focus duration");
        if(phase==Phase.FOCUS){Objects.requireNonNull(goalName);Objects.requireNonNull(taskName);}
        else if(goalId!=null||taskId!=null||goalName!=null||taskName!=null)throw new IllegalArgumentException("Rest has no task");
    }
    private static UUID optional(String s){return s.isEmpty()?null:UUID.fromString(s);}
    public static FocusSnapshot from(Map<String,String> m){
        var phase=Phase.valueOf(m.get("phase"));var keys=new HashSet<>(Set.of("intervalId","phase","state","startedAt","observedAt","remainingMillis","durationMinutes"));
        if(phase==Phase.FOCUS)keys.addAll(Set.of("goalId","taskId","goalName","taskName"));
        if(!m.keySet().equals(keys))throw new IllegalArgumentException("Invalid focus fields");
        return new FocusSnapshot(UUID.fromString(m.get("intervalId")),phase,State.valueOf(m.get("state")),Instant.parse(m.get("startedAt")),Instant.parse(m.get("observedAt")),Long.parseLong(m.get("remainingMillis")),Integer.parseInt(m.get("durationMinutes")),phase==Phase.FOCUS?optional(m.get("goalId")):null,phase==Phase.FOCUS?optional(m.get("taskId")):null,m.get("goalName"),m.get("taskName"));
    }
    public Map<String,String> fields(){
        Map<String,String> m=new TreeMap<>();m.put("intervalId",intervalId.toString());m.put("phase",phase.name());m.put("state",state.name());m.put("startedAt",startedAt.toString());m.put("observedAt",observedAt.toString());m.put("remainingMillis",Long.toString(remainingMillis));m.put("durationMinutes",Integer.toString(durationMinutes));
        if(phase==Phase.FOCUS){m.put("goalId",Objects.toString(goalId,""));m.put("taskId",Objects.toString(taskId,""));m.put("goalName",goalName);m.put("taskName",taskName);}return Map.copyOf(m);
    }
    /** Offset is the estimated source clock minus the receiving clock. */
    public long remainingAt(Instant receiverNow,long sourceMinusReceiverMillis){
        Objects.requireNonNull(receiverNow);if(state==State.PAUSED)return remainingMillis;
        Instant corrected=receiverNow.plusMillis(sourceMinusReceiverMillis);
        if(!corrected.isAfter(observedAt))return remainingMillis;
        Duration elapsed=Duration.between(observedAt,corrected);
        if(elapsed.compareTo(Duration.ofMillis(remainingMillis))>=0)return 0;
        return remainingMillis-elapsed.toMillis();
    }
    public boolean sameInterval(FocusSnapshot other){return intervalId.equals(other.intervalId)&&phase==other.phase&&durationMinutes==other.durationMinutes&&startedAt.equals(other.startedAt)&&Objects.equals(goalId,other.goalId)&&Objects.equals(taskId,other.taskId)&&Objects.equals(goalName,other.goalName)&&Objects.equals(taskName,other.taskName);}
    public static void validateTransition(String action,FocusSnapshot before,FocusSnapshot after){
        boolean valid=switch(action){
            case "START" -> before==null&&after!=null&&after.state==State.RUNNING&&after.remainingMillis==after.durationMinutes*60_000L;
            case "PAUSE" -> before!=null&&after!=null&&before.state==State.RUNNING&&after.state==State.PAUSED&&before.sameInterval(after)&&after.remainingMillis<=before.remainingMillis;
            case "RESUME" -> before!=null&&after!=null&&before.state==State.PAUSED&&after.state==State.RUNNING&&before.sameInterval(after)&&after.remainingMillis==before.remainingMillis;
            case "FINISH" -> before!=null&&before.state==State.RUNNING&&after==null;
            case "CANCEL","INTERRUPT" -> before!=null&&after==null;
            default -> false;
        };if(!valid)throw new IllegalArgumentException("Invalid focus transition: "+action);
    }
}
