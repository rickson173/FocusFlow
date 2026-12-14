package io.github.dcckaue.focusflow;
import io.github.dcckaue.focusflow.core.SyncEvent;
import java.time.Instant;
import java.nio.file.*;
import java.util.*;
public final class SyncMaterializerTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    interface Run{void run()throws Exception;}
    static void fail(Run r)throws Exception{try{r.run();throw new AssertionError("expected IOException");}catch(java.io.IOException expected){}}
    static SyncEvent e(String type,String id,String next){return new SyncEvent(UUID.randomUUID(),UUID.randomUUID(),1,Instant.EPOCH,type,id,"CREATE",0,1,null,null,next,"LOCAL",null);}
    public static void main(String[] args)throws Exception{
        var fields=Map.of("title","Estudar Java \"Android\" 🚀\n\\","done","false");String a=EventChanges.json(fields);check(SyncMaterializer.decode(a).equals(fields),"unicode roundtrip");
        fail(()->SyncMaterializer.decode("{\"a\":\"x\",\"a\":\"y\"}"));fail(()->SyncMaterializer.decode("{ \"a\":\"x\"}"));
        String id=UUID.randomUUID().toString(),other=UUID.randomUUID().toString();var one=e("TASK",id,a);var two=e("TASK",other,EventChanges.json(Map.of("title","Outra")));
        byte[] first=SyncMaterializer.materialize(one,null,null,a);byte[] both=SyncMaterializer.materialize(two,first,null,two.afterJson());
        String edited=EventChanges.json(Map.of("title","Atualizada","done","true"));byte[] next=SyncMaterializer.materialize(one,both,a,edited);
        check(EventChanges.entities("tasks.properties",next).get(other).get("title").equals("Outra"),"unrelated task preserved");
        byte[] removed=SyncMaterializer.materialize(one,next,edited,null);check(EventChanges.entities("tasks.properties",removed).size()==1,"delete only one");
        fail(()->SyncMaterializer.materialize(one,both,null,edited));fail(()->SyncMaterializer.materialize(one,both,a,EventChanges.json(Map.of("title","bad","due","not-a-date"))));
        fail(()->SyncMaterializer.materialize(one,both,a,EventChanges.json(Map.of("title","","done","true"))));
        var goal=e("GOAL",UUID.randomUUID().toString(),EventChanges.json(Map.of("name","Meta","target","3","period","WEEKLY","revisions","2026-12-01,3,WEEKLY")));check(SyncMaterializer.materialize(goal,null,null,goal.afterJson()).length>0,"goal");
        var set=e("SETTING","focus",EventChanges.json(Map.of("value","25")));check(SyncMaterializer.materialize(set,null,null,set.afterJson()).length>0,"setting");fail(()->SyncMaterializer.materialize(set,null,null,EventChanges.json(Map.of("value","0"))));
        var temp=e("TEMPLATES","personal",EventChanges.json(Map.of("count","0")));check(SyncMaterializer.materialize(temp,null,null,temp.afterJson()).length>0,"templates");
        check(SyncMaterializer.supported(e("FOCUS","active",null))&&SyncMaterializer.supported(e("SESSION",id,null)),"focus/history codecs supported; apply enforces pairing");
        System.out.println("SyncMaterializerTest OK");
    }
}
