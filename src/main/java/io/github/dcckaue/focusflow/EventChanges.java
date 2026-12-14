package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Semantic diffs ignore Properties timestamps, field ordering and serialization noise. */
final class EventChanges {
    record Change(String type,String id,String action,String before,String after) {}
    private EventChanges() {}
    static List<Change> diff(String name,byte[] oldBytes,byte[] newBytes)throws IOException {
        String type=switch(name){case "tasks.properties"->"TASK";case "goals.properties"->"GOAL";case "sessions.properties"->"SESSION";case "settings.properties"->"SETTING";case "notifications.properties"->"NOTIFICATION";case "templates.properties"->"TEMPLATES";default->throw new IOException("Documento desconhecido: "+name);};
        var before=entities(name,oldBytes);var after=entities(name,newBytes);
        var keys=new TreeSet<String>(before.keySet());keys.addAll(after.keySet());var changes=new ArrayList<Change>();
        for(String id:keys){var a=before.get(id);var b=after.get(id);if(Objects.equals(a,b))continue;
            String action=a==null?"CREATE":b==null?"DELETE":"UPDATE";
            if(type.equals("TASK")&&a!=null&&b!=null&&!Objects.equals(a.get("done"),b.get("done")))action="true".equals(b.get("done"))?"COMPLETE":"REOPEN";
            if(type.equals("GOAL")&&a!=null&&b!=null&&!Objects.equals(a.get("archived"),b.get("archived")))action="true".equals(b.get("archived"))?"ARCHIVE":"UNARCHIVE";
            changes.add(new Change(type,id,action,a==null?null:json(a),b==null?null:json(b)));
        }return changes;
    }
    static Map<String,Map<String,String>> entities(String name,byte[] bytes)throws IOException {
        var result=new TreeMap<String,Map<String,String>>();if(bytes==null)return result;
        Properties p=new Properties();try(var reader=new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8)){p.load(reader);}catch(IllegalArgumentException e){throw new IOException("Documento inválido",e);}
        if(Set.of("tasks.properties","goals.properties","sessions.properties").contains(name)){
            Map<String,Map<String,String>> indexed=new HashMap<>();
            for(String key:p.stringPropertyNames()){int dot=key.indexOf('.');if(dot>0)indexed.computeIfAbsent(key.substring(0,dot),ignored->new TreeMap<>()).put(key.substring(dot+1),p.getProperty(key));}
            for(String raw:p.getProperty("order","").split(",")){if(raw.isBlank())continue;
                String id;try{id=UUID.fromString(raw).toString();}catch(IllegalArgumentException e){throw new IOException("ID inválido",e);}
                var fields=indexed.getOrDefault(raw,Map.of());
                if(result.put(id,fields)!=null)throw new IOException("ID duplicado: "+id);
            }
        }else if(name.equals("templates.properties")){
            var fields=new TreeMap<String,String>();for(String key:p.stringPropertyNames())fields.put(key,p.getProperty(key));if(!fields.isEmpty())result.put("personal",fields);
        }else for(String key:p.stringPropertyNames())result.put(key,Map.of("value",p.getProperty(key)));
        return result;
    }
    static String json(Map<String,String> fields){var out=new StringJoiner(",","{","}");new TreeMap<>(fields).forEach((k,v)->out.add(quote(k)+":"+quote(v)));return out.toString();}
    private static String quote(String s){StringBuilder b=new StringBuilder("\"");for(int i=0;i<s.length();i++){char c=s.charAt(i);switch(c){case '"'->b.append("\\\"");case '\\'->b.append("\\\\");default->{if(c<32||Character.isSurrogate(c))b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));else b.append(c);}}}return b.append('"').toString();}
}
