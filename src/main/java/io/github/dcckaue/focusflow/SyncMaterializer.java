package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import io.github.dcckaue.focusflow.core.SyncEvent;

/** Strict canonical payload codec and single-entity patch of the existing document format. */
final class SyncMaterializer {
    private SyncMaterializer(){}
    static boolean supported(SyncEvent e){return switch(e.entityType()){
        case "TASK","GOAL","TEMPLATES","SESSION" -> true;
        case "FOCUS" -> e.entityId().equals("active");
        case "SETTING" -> Set.of("focus","rest").contains(e.entityId());
        default -> false;
    };}
    static String name(SyncEvent e){return switch(e.entityType()){
        case "TASK" -> "tasks.properties";case "GOAL" -> "goals.properties";case "SESSION" -> "sessions.properties";
        case "TEMPLATES" -> "templates.properties";case "SETTING" -> "settings.properties";
        default -> throw new IllegalArgumentException("Entidade não suportada nesta etapa");
    };}
    static Map<String,String> decode(String json)throws IOException{
        if(json==null)return null;
        try{
            var r=new Reader(json);var map=new TreeMap<String,String>();r.take('{');
            if(!r.peek('}')){while(true){String k=r.string();r.take(':');String v=r.string();if(map.put(k,v)!=null)throw new IllegalArgumentException("Chave duplicada");if(!r.peek(','))break;r.take(',');}}
            r.take('}');if(r.pos!=json.length()||!EventChanges.json(map).equals(json))throw new IllegalArgumentException("JSON não canônico");return map;
        }catch(RuntimeException ex){throw new IOException("Payload remoto inválido",ex);}
    }
    private static final class Reader {
        final String s;int pos;Reader(String s){this.s=s;}
        boolean peek(char ch){return pos<s.length()&&s.charAt(pos)==ch;}
        void take(char ch){if(!peek(ch))throw new IllegalArgumentException("JSON inválido");pos++;}
        String string(){take('"');var b=new StringBuilder();while(!peek('"')){char c=s.charAt(pos++);if(c=='\\'){char esc=s.charAt(pos++);switch(esc){case '"','\\' -> b.append(esc);case 'u' -> {b.append((char)Integer.parseInt(s.substring(pos,pos+4),16));pos+=4;}default -> throw new IllegalArgumentException("Escape inválido");}}else{if(c<32)throw new IllegalArgumentException("Controle inválido");b.append(c);}}take('"');return b.toString();}
    }
    static void validatePayload(SyncEvent e,String payload)throws IOException{
        if(SyncTemporal.focus(e)){SyncTemporal.decode(payload);return;}
        var fields=decode(payload);if(fields==null)return;
        switch(e.entityType()){
            case "TASK" -> {allowed(fields,Set.of("title","description","goal","due","priority","done","category"));if(!fields.containsKey("title"))throw new IOException("Tarefa sem título");}
            case "GOAL" -> {allowed(fields,Set.of("name","description","target","archived","period","revisions","category"));if(!fields.keySet().containsAll(Set.of("name","target","revisions")))throw new IOException("Objetivo sem revisão ou meta");if(fields.containsKey("archived")&&!Set.of("true","false").contains(fields.get("archived")))throw new IOException("Estado do objetivo inválido");}
            case "SESSION" -> {if(!fields.keySet().equals(Set.of("goal","task","goalName","taskName","minutes","start","end")))throw new IOException("Campos do histórico inválidos");try{if(java.time.Instant.parse(fields.get("end")).isBefore(java.time.Instant.parse(fields.get("start"))))throw new IllegalArgumentException();}catch(RuntimeException ex){throw new IOException("Datas do histórico inválidas",ex);}}
            case "SETTING" -> {if(!fields.keySet().equals(Set.of("value")))throw new IOException("Configuração inválida");}
            case "TEMPLATES" -> {if(!fields.containsKey("count"))throw new IOException("Modelos sem contagem");int count;try{count=Integer.parseInt(fields.get("count"));}catch(NumberFormatException ex){throw new IOException("Contagem inválida",ex);}if(count<0||count>10000)throw new IOException("Contagem inválida");for(String key:fields.keySet()){if(key.equals("count"))continue;int dot=key.indexOf('.');try{if(dot<1||Integer.parseInt(key.substring(0,dot))<0||Integer.parseInt(key.substring(0,dot))>=count||!Set.of("name","category","description","target","period").contains(key.substring(dot+1)))throw new IllegalArgumentException();}catch(IllegalArgumentException ex){throw new IOException("Campo de modelo inválido",ex);}}}
            default -> throw new IOException("Tipo não suportado");
        }
        byte[] sample=patch(e,null,fields);validateDocument(name(e),sample);
    }
    private static void allowed(Map<String,String> fields,Set<String> allowed)throws IOException{if(!allowed.containsAll(fields.keySet()))throw new IOException("Campos desconhecidos");}
    static byte[] materialize(SyncEvent e,byte[] old,String expected,String next)throws IOException{
        String name=name(e);var current=EventChanges.entities(name,old).get(e.entityId());String actual=current==null?null:EventChanges.json(current);
        if(!Objects.equals(actual,expected))throw new IOException("Documento ativo diverge do head: "+e.entityId());
        validatePayload(e,next);byte[] result=patch(e,old,decode(next));
        var changes=EventChanges.diff(name,old,result);
        if(Objects.equals(expected,next)){if(!changes.isEmpty())throw new IOException("Alteração inesperada");}
        else if(changes.size()!=1||!changes.get(0).id().equals(e.entityId())||!Objects.equals(changes.get(0).after(),next))throw new IOException("Patch alteraria outras entidades");
        validateDocument(name,result);return result;
    }
    private static byte[] patch(SyncEvent e,byte[] old,Map<String,String> fields)throws IOException{
        var p=new Properties();if(old!=null)try(var r=new InputStreamReader(new ByteArrayInputStream(old),StandardCharsets.UTF_8)){p.load(r);}
        switch(e.entityType()){
            case "TASK","GOAL","SESSION" -> {
                if(e.entityType().equals("SESSION"))p.setProperty("format","1");
                var id=UUID.fromString(e.entityId());String prefix=id+".";var order=new ArrayList<String>();boolean found=false;
                for(String raw:p.getProperty("order","").split(",")){if(raw.isBlank())continue;if(UUID.fromString(raw).equals(id)){if(found)throw new IOException("ID duplicado");found=true;p.stringPropertyNames().stream().filter(k->k.startsWith(raw+".")).forEach(p::remove);if(fields!=null)order.add(id.toString());}else order.add(raw);}
                if(fields!=null){if(!found)order.add(id.toString());fields.forEach((k,v)->p.setProperty(prefix+k,v));}p.setProperty("order",String.join(",",order));
            }
            case "TEMPLATES" -> {p.clear();if(fields!=null)p.putAll(fields);}
            case "SETTING" -> {if(fields==null)p.remove(e.entityId());else p.setProperty(e.entityId(),fields.get("value"));}
            default -> throw new IOException("Tipo não suportado");
        }
        var out=new ByteArrayOutputStream();try(var w=new OutputStreamWriter(out,StandardCharsets.UTF_8)){p.store(w,"FocusFlow sync");}if(out.size()>LocalData.LIMIT)throw new IOException("Documento excede limite");return out.toByteArray();
    }
    private static void validateDocument(String name,byte[] bytes)throws IOException{
        // Reuse the application's actual validators in a temporary legacy profile; never touch the active database.
        Path dir=Files.createTempDirectory("ff-sync-"),file=dir.resolve(name);
        try{Files.write(file,bytes);LocalData.validate(dir);}finally{Files.deleteIfExists(file);Files.deleteIfExists(dir);}
    }
}
