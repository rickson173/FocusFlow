package io.github.dcckaue.focusflow;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class EventChangesTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception{
        String a=UUID.randomUUID().toString(),b=UUID.randomUUID().toString();
        String initial="order="+a+","+b+"\n"+a+".title=Estudar\n"+a+".done=false\n"+b+".title=Ler\n"+b+".done=false\n";
        var changes=EventChanges.diff("tasks.properties",null,bytes(initial));check(changes.size()==2,"baseline");
        check(EventChanges.diff("tasks.properties",bytes(initial),bytes("# changed date\n"+initial)).isEmpty(),"no serialization event");
        String done=initial.replace(a+".done=false",a+".done=true");changes=EventChanges.diff("tasks.properties",bytes(initial),bytes(done));check(changes.size()==1&&changes.get(0).id().equals(a)&&changes.get(0).action().equals("COMPLETE"),"individual task completion");
        check(EventChanges.diff("tasks.properties",bytes(done),bytes(initial)).get(0).action().equals("REOPEN"),"reopen");
        changes=EventChanges.diff("tasks.properties",bytes(initial),bytes("order="+b+"\n"+b+".title=Ler\n"+b+".done=false\n"));check(changes.size()==1&&changes.get(0).after()==null&&changes.get(0).action().equals("DELETE"),"deletion");
        check(EventChanges.diff("settings.properties",bytes("focus=50\nrest=10"),bytes("rest=10\nfocus=25")).size()==1,"per preference");
        check(EventChanges.json(Map.of("a","\"\n\\😀")).equals("{\"a\":\"\\\"\\u000a\\\\\\ud83d\\ude00\"}"),"json escapes");
        try{EventChanges.diff("tasks.properties",null,bytes("order="+a+","+a));throw new AssertionError("duplicate accepted");}catch(java.io.IOException expected){}
        System.out.println("EventChangesTest OK");
    }
}
