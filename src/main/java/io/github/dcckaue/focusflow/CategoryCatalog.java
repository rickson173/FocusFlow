package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Local category metadata. Existing category values remain stable legacy identifiers. */
final class CategoryCatalog {
    static final String NONE="Sem categoria", ALL="@all-categories";
    record Entry(String id,String name,String icon,String color,boolean translatedDefault) {}
    private final Path file;
    private Map<String,Entry> entries=defaults();
    private Map<String,String> redirects=new LinkedHashMap<>();
    private boolean writable=true;
    CategoryCatalog(Path file){this.file=file;}
    private static Map<String,Entry> defaults(){
        var out=new LinkedHashMap<String,Entry>();
        String[][] values={{"Trabalho","briefcase","#60a5fa"},{"Estudo","graduation_cap","#a78bfa"},{"Lazer","gamepad","#4ade80"},{"Filmes e séries","film","#f472b6"},{"Tecnologia","code","#38bdf8"},{"Leitura","book","#fbbf24"},{"Organização","calendar","#818cf8"},{"Bem-estar","heart","#2dd4bf"},{"Finanças","money","#34d399"},{"Criatividade","paint_brush","#fb923c"}};
        for(var v:values)out.put(v[0],new Entry(v[0],v[0],v[1],v[2],true));return out;
    }
    void load()throws IOException {
        if(Files.notExists(file))return;
        try(var r=Files.newBufferedReader(file,StandardCharsets.UTF_8)){
            Properties p=new Properties();p.load(r);if(!"1".equals(p.getProperty("schema")))throw new IOException("Invalid category schema");
            var next=new LinkedHashMap<String,Entry>();var aliases=new LinkedHashMap<String,String>();
            int n=Integer.parseInt(p.getProperty("count")), a=Integer.parseInt(p.getProperty("redirects"));
            if(n<0||n>1000||a<0||a>10000)throw new IOException("Invalid category count");
            for(int i=0;i<n;i++){String k="entry."+i+".";var e=new Entry(required(p,k+"id"),required(p,k+"name"),required(p,k+"icon"),required(p,k+"color"),Boolean.parseBoolean(required(p,k+"default")));validate(e);if(next.putIfAbsent(e.id(),e)!=null)throw new IOException("Duplicate category ID");}
            for(int i=0;i<a;i++){String k="redirect."+i+".";String id=required(p,k+"id"),to=required(p,k+"to");if(id.equals(NONE)||id.equals(ALL)||next.containsKey(id)||aliases.putIfAbsent(id,to)!=null)throw new IOException("Invalid category redirect");}
            for(String id:aliases.keySet()) {String resolved=resolve(id,aliases);if(!resolved.equals(NONE)&&!next.containsKey(resolved))throw new IOException("Invalid category target");}
            entries=next;redirects=aliases;
        }catch(IOException|RuntimeException ex){writable=false;throw new IOException("Category catalog preserved: "+file.getFileName(),ex);}
    }
    private static String required(Properties p,String k){return Objects.requireNonNull(p.getProperty(k),k);}
    private static void validate(Entry e){if(e.id().isBlank()||e.id().equals(NONE)||e.id().equals(ALL)||e.name().isBlank()||e.name().length()>80||!e.color().matches("#[0-9a-fA-F]{6}")||!e.icon().matches("[a-z0-9_]+"))throw new IllegalArgumentException("Invalid category");}
    boolean writable(){return writable;}
    List<Entry> all(){return List.copyOf(entries.values());}
    List<String> ids(){return List.copyOf(entries.keySet());}
    String resolve(String id){return resolve(id,redirects);}
    private static String resolve(String id,Map<String,String> aliases){
        if(id==null||id.isBlank())return NONE;
        var seen=new HashSet<String>();while(aliases.containsKey(id)){if(!seen.add(id))throw new IllegalArgumentException("Category redirect cycle");id=aliases.get(id);}return id;
    }
    Entry get(String id){return entries.get(resolve(id));}
    void put(String id,String name,String icon,String color)throws IOException {
        if(id!=null&&!entries.containsKey(id))throw new IOException("Unknown category");
        Entry old=id==null?null:entries.get(id);if(id==null)id="cat-"+UUID.randomUUID();
        name=name.strip();var e=new Entry(id,name,icon,color,old!=null&&old.translatedDefault()&&name.equals(old.name()));validate(e);
        if(entries.size()>=1000&&old==null)throw new IOException("Category limit reached");
        for(var other:entries.values())if(!other.id().equals(id)&&other.name().equalsIgnoreCase(name))throw new IOException("Duplicate category name");
        var next=new LinkedHashMap<>(entries);next.put(id,e);persist(next,redirects);
    }
    void delete(String id,String destination)throws IOException {
        if(!entries.containsKey(id))throw new IOException("Unknown category");destination=resolve(destination);
        if(id.equals(destination)||(!destination.equals(NONE)&&!entries.containsKey(destination)))throw new IOException("Invalid destination");
        var next=new LinkedHashMap<>(entries);next.remove(id);var aliases=new LinkedHashMap<>(redirects);aliases.put(id,destination);
        // Flatten old redirects so repeated deletions never require a dependency chain.
        for(String key:new ArrayList<>(aliases.keySet()))aliases.put(key,resolve(key,aliases));
        persist(next,aliases);
    }
    private void persist(Map<String,Entry> next,Map<String,String> aliases)throws IOException {
        if(!writable)throw new IOException("Category catalog is read-only");if(aliases.size()>10000)throw new IOException("Category redirect limit reached");
        Properties p=new Properties();p.setProperty("schema","1");p.setProperty("count",Integer.toString(next.size()));p.setProperty("redirects",Integer.toString(aliases.size()));int i=0;
        for(var e:next.values()){String k="entry."+(i++)+".";p.setProperty(k+"id",e.id());p.setProperty(k+"name",e.name());p.setProperty(k+"icon",e.icon());p.setProperty(k+"color",e.color());p.setProperty(k+"default",Boolean.toString(e.translatedDefault()));}
        i=0;for(var e:aliases.entrySet()){String k="redirect."+(i++)+".";p.setProperty(k+"id",e.getKey());p.setProperty(k+"to",e.getValue());}
        Files.createDirectories(file.toAbsolutePath().getParent());Path tmp=Files.createTempFile(file.toAbsolutePath().getParent(),"categories-",".tmp");
        try{try(var w=Files.newBufferedWriter(tmp,StandardCharsets.UTF_8)){p.store(w,"FocusFlow local categories");}try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}entries=new LinkedHashMap<>(next);redirects=new LinkedHashMap<>(aliases);}finally{Files.deleteIfExists(tmp);}
    }
}
