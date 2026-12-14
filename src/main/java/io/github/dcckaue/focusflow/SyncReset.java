package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.SyncEvent;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** PC-authoritative reset barrier. The peer must explicitly acknowledge before its newer events apply.
 * Old events remain in the journal/inbox, but are never materialized after the barrier. */
final class SyncReset {
    private SyncReset(){}
    static final String RESET="RESET_SYNC", RESTORE="RESTORE_SYNC", ACK="RESET_ACK", REQUEST="RESET_REQUEST";
    static boolean marker(SyncEvent e,String action){return e.entityType().equals("MAINTENANCE")&&e.origin().equals("MAINTENANCE")&&e.action().equals(action)&&e.baseVersion()==0&&e.parentEventId()==null&&e.beforeJson()==null&&e.afterJson()!=null&&e.batchId()!=null&&e.entityId().equals(e.batchId().toString());}
    static boolean protocol(SyncEvent e){return e.entityType().equals("MAINTENANCE")&&Set.of(RESET,RESTORE,ACK,REQUEST).contains(e.action());}
    static String payload(UUID id){return EventChanges.json(Map.of("reset",id.toString()));}
    static UUID latest(Connection c)throws SQLException{
        try(var p=c.prepareStatement("SELECT entity_id FROM sync_events WHERE entity_type='MAINTENANCE' AND origin='MAINTENANCE' AND action IN ('RESET_SYNC','RESTORE_SYNC') ORDER BY sequence DESC LIMIT 1");var r=p.executeQuery()){return r.next()?UUID.fromString(r.getString(1)):null;}
    }
    static void record(Connection c,UUID device,Instant now)throws SQLException{
        recordReplacement(c,device,now,true);
    }
    static void recordReplacement(Connection c,UUID device,Instant now,boolean empty)throws SQLException{
        UUID id=UUID.randomUUID();EventJournal.append(c,device,new EventChanges.Change("MAINTENANCE",id.toString(),empty?RESET:RESTORE,null,payload(id)),"MAINTENANCE",id,now);
        if(empty)try(var s=c.createStatement()){s.executeUpdate("DELETE FROM sync_heads WHERE entity_type IN ('TASK','GOAL','SESSION','FOCUS')");}
    }
    static Map<UUID,Long> acknowledgments(UUID reset,List<SyncEvent> raw){
        Map<UUID,Long> result=new HashMap<>();if(reset==null)return result;
        for(var e:raw)if(marker(e,ACK)&&payload(reset).equals(e.afterJson()))result.merge(e.deviceId(),e.sequence(),Math::max);
        return result;
    }
    static List<SyncEvent> eligible(UUID reset,List<SyncEvent> raw){
        var acks=acknowledgments(reset,raw);return raw.stream().filter(e->!protocol(e)&&(reset==null||e.sequence()>acks.getOrDefault(e.deviceId(),Long.MAX_VALUE))).toList();
    }
    static long requests(UUID reset,List<SyncEvent> raw){var acks=acknowledgments(reset,raw);return raw.stream().filter(e->marker(e,REQUEST)&&(reset==null||e.sequence()>acks.getOrDefault(e.deviceId(),Long.MAX_VALUE))).map(SyncEvent::deviceId).distinct().count();}
    static boolean allowed(Connection c,SyncEvent e)throws SQLException{return eligible(latest(c),SyncInbox.readRaw(c,"sync_inbox")).stream().anyMatch(x->x.eventId().equals(e.eventId()));}
}
