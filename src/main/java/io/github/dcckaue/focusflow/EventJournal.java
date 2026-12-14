package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.SyncEvent;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Journal and entity heads are updated in the same transaction as the business data. */
final class EventJournal {
    private EventJournal(){}
    static void schema(Connection c)throws SQLException{
        try(var s=c.createStatement()){
            s.execute("CREATE TABLE sync_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, event_id TEXT NOT NULL UNIQUE, device_id TEXT NOT NULL, occurred_at TEXT NOT NULL, entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, action TEXT NOT NULL, base_version INTEGER NOT NULL, version INTEGER NOT NULL, parent_event_id TEXT, before_json TEXT, after_json TEXT, origin TEXT NOT NULL, batch_id TEXT, CHECK(version=base_version+1), UNIQUE(entity_type,entity_id,version))");
            s.execute("CREATE TABLE sync_heads (entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, version INTEGER NOT NULL, event_id TEXT NOT NULL, payload TEXT, PRIMARY KEY(entity_type,entity_id))");
            s.execute("CREATE INDEX sync_events_batch ON sync_events(batch_id)");
        }
    }
    // v4: database cursor and originating sequence are different concepts.
    static void upgrade(Connection c)throws SQLException{
        try(var s=c.createStatement()){
            s.execute("ALTER TABLE sync_events RENAME TO sync_events_v3");
            s.execute("DROP INDEX sync_events_batch");
            s.execute("CREATE TABLE sync_events (sequence INTEGER PRIMARY KEY AUTOINCREMENT, origin_sequence INTEGER NOT NULL, event_id TEXT NOT NULL UNIQUE, device_id TEXT NOT NULL, occurred_at TEXT NOT NULL, entity_type TEXT NOT NULL, entity_id TEXT NOT NULL, action TEXT NOT NULL, base_version INTEGER NOT NULL, version INTEGER NOT NULL, parent_event_id TEXT, before_json TEXT, after_json TEXT, origin TEXT NOT NULL, batch_id TEXT, CHECK(version=base_version+1), UNIQUE(device_id,origin_sequence))");
            s.execute("INSERT INTO sync_events(sequence,origin_sequence,event_id,device_id,occurred_at,entity_type,entity_id,action,base_version,version,parent_event_id,before_json,after_json,origin,batch_id) SELECT sequence,sequence,event_id,device_id,occurred_at,entity_type,entity_id,action,base_version,version,parent_event_id,before_json,after_json,origin,batch_id FROM sync_events_v3 ORDER BY sequence");
            s.execute("DROP TABLE sync_events_v3");
            s.execute("CREATE INDEX sync_events_batch ON sync_events(batch_id)");
            s.execute("CREATE INDEX sync_events_entity ON sync_events(entity_type,entity_id)");
        }
    }
    static boolean modern(Connection c)throws SQLException{try(var s=c.createStatement();var r=s.executeQuery("PRAGMA table_info(sync_events)")){while(r.next())if(r.getString("name").equals("origin_sequence"))return true;}return false;}
    static long nextSequence(Connection c,UUID device)throws SQLException{try(var p=c.prepareStatement("SELECT COALESCE(MAX(origin_sequence),0)+1 FROM sync_events WHERE device_id=?")){p.setString(1,device.toString());try(var r=p.executeQuery()){r.next();return r.getLong(1);}}}
    static void archive(Connection c,SyncEvent e)throws SQLException{
        try(var p=c.prepareStatement("INSERT INTO sync_events(origin_sequence,event_id,device_id,occurred_at,entity_type,entity_id,action,base_version,version,parent_event_id,before_json,after_json,origin,batch_id) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)")){
            p.setLong(1,e.sequence());p.setString(2,e.eventId().toString());p.setString(3,e.deviceId().toString());p.setString(4,e.occurredAt().toString());p.setString(5,e.entityType());p.setString(6,e.entityId());p.setString(7,e.action());p.setLong(8,e.baseVersion());p.setLong(9,e.version());p.setString(10,Objects.toString(e.parentEventId(),null));p.setString(11,e.beforeJson());p.setString(12,e.afterJson());p.setString(13,e.origin());p.setString(14,Objects.toString(e.batchId(),null));p.executeUpdate();
        }
    }
    static void setHead(Connection c,SyncEvent e)throws SQLException{
        try(var p=c.prepareStatement("INSERT INTO sync_heads(entity_type,entity_id,version,event_id,payload) VALUES(?,?,?,?,?) ON CONFLICT(entity_type,entity_id) DO UPDATE SET version=excluded.version,event_id=excluded.event_id,payload=excluded.payload")){
            p.setString(1,e.entityType());p.setString(2,e.entityId());p.setLong(3,e.version());p.setString(4,e.eventId().toString());p.setString(5,e.afterJson());p.executeUpdate();
        }
    }
    record Head(long version,UUID eventId,String payload){}
    static Head head(Connection c,String type,String id)throws SQLException{
        try(var p=c.prepareStatement("SELECT version,event_id,payload FROM sync_heads WHERE entity_type=? AND entity_id=?")){p.setString(1,type);p.setString(2,id);try(var r=p.executeQuery()){return r.next()?new Head(r.getLong(1),UUID.fromString(r.getString(2)),r.getString(3)):new Head(0,null,null);}}
    }
    static void append(Connection c,UUID device,EventChanges.Change change,String origin,UUID batch,Instant now)throws SQLException{
        var h=head(c,change.type(),change.id());if(!Objects.equals(h.payload(),change.before()))throw new SQLException("Versão local divergente: "+change.type()+"/"+change.id());
        if(modern(c)){var e=new SyncEvent(UUID.randomUUID(),device,nextSequence(c,device),now,change.type(),change.id(),change.action(),h.version(),h.version()+1,h.eventId(),change.before(),change.after(),origin,batch);archive(c,e);setHead(c,e);return;}
        var event=UUID.randomUUID().toString();long v=h.version()+1;
        try(var p=c.prepareStatement("INSERT INTO sync_events(event_id,device_id,occurred_at,entity_type,entity_id,action,base_version,version,parent_event_id,before_json,after_json,origin,batch_id) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)")){
            p.setString(1,event);p.setString(2,device.toString());p.setString(3,now.toString());p.setString(4,change.type());p.setString(5,change.id());p.setString(6,change.action());p.setLong(7,h.version());p.setLong(8,v);p.setString(9,Objects.toString(h.eventId(),null));p.setString(10,change.before());p.setString(11,change.after());p.setString(12,origin);p.setString(13,Objects.toString(batch,null));p.executeUpdate();
        }
        try(var p=c.prepareStatement("INSERT INTO sync_heads(entity_type,entity_id,version,event_id,payload) VALUES(?,?,?,?,?) ON CONFLICT(entity_type,entity_id) DO UPDATE SET version=excluded.version,event_id=excluded.event_id,payload=excluded.payload")){
            p.setString(1,change.type());p.setString(2,change.id());p.setLong(3,v);p.setString(4,event);p.setString(5,change.after());p.executeUpdate();
        }
    }
    static List<SyncEvent> read(Connection c,long after,int limit)throws SQLException{
        if(after<0||limit<1||limit>1000)throw new IllegalArgumentException("Invalid page");
        var out=new ArrayList<SyncEvent>();try(var p=c.prepareStatement("SELECT * FROM sync_events WHERE sequence>? ORDER BY sequence LIMIT ?")){p.setLong(1,after);p.setInt(2,limit);try(var r=p.executeQuery()){while(r.next())out.add(new SyncEvent(UUID.fromString(r.getString("event_id")),UUID.fromString(r.getString("device_id")),r.getLong("origin_sequence"),Instant.parse(r.getString("occurred_at")),r.getString("entity_type"),r.getString("entity_id"),r.getString("action"),r.getLong("base_version"),r.getLong("version"),uuid(r.getString("parent_event_id")),r.getString("before_json"),r.getString("after_json"),r.getString("origin"),uuid(r.getString("batch_id"))));}}return List.copyOf(out);
    }
    record Page(long cursor,List<SyncEvent> events){}
    static Page page(Connection c,long after,int limit)throws SQLException{
        var events=read(c,after,limit);long cursor=after;
        try(var p=c.prepareStatement("SELECT sequence FROM sync_events WHERE sequence>? ORDER BY sequence LIMIT ?")){p.setLong(1,after);p.setInt(2,limit);try(var r=p.executeQuery()){while(r.next())cursor=r.getLong(1);}}
        return new Page(cursor,events);
    }
    private static UUID uuid(String v){return v==null?null:UUID.fromString(v);}
}
