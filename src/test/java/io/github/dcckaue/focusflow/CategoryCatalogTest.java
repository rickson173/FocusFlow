package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
public class CategoryCatalogTest {
    private static int checks;
    private static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception {
        Path dir=Files.createTempDirectory("ff-categories-");Path file=dir.resolve("categories-local.properties");
        try {
            var c=new CategoryCatalog(file);c.load();check(c.all().size()==10);check(c.get("Trabalho").translatedDefault());
            c.put(null,"Meu projeto","star","#a78bfa");String id=c.all().getLast().id();check(id.startsWith("cat-"));
            c.put(id,"Outro nome","code","#60a5fa");check(c.get(id).name().equals("Outro nome"));check(c.get(id).id().equals(id));
            c.put("Trabalho","Trabalho","star","#ffffff");check(c.get("Trabalho").translatedDefault());
            c.put("Trabalho","Meu trabalho","briefcase","#123456");check(!c.get("Trabalho").translatedDefault());
            try{c.put(null,"Outro nome","star","#ffffff");throw new AssertionError();}catch(IOException expected){check(true);}
            c.delete("Trabalho",id);check(!c.ids().contains("Trabalho"));check(c.resolve("Trabalho").equals(id));check(c.get("Trabalho").name().equals("Outro nome"));
            c.delete(id,"Estudo");check(c.resolve("Trabalho").equals("Estudo"));check(c.resolve(id).equals("Estudo"));
            c.delete("Estudo",CategoryCatalog.NONE);check(c.resolve("Trabalho").equals(CategoryCatalog.NONE));check(c.get(id)==null);
            var reloaded=new CategoryCatalog(file);reloaded.load();check(reloaded.resolve(id).equals(CategoryCatalog.NONE));check(reloaded.all().equals(c.all()));
            check(reloaded.resolve("external-legacy").equals("external-legacy"));
            reloaded.put(null,"Trabalho","star","#ffffff");check(!reloaded.all().getLast().id().equals("Trabalho"));check(reloaded.resolve("Trabalho").equals(CategoryCatalog.NONE));
            try{reloaded.delete("Lazer","Lazer");throw new AssertionError();}catch(IOException expected){check(true);}
            Files.writeString(file,"broken=true\n");var bad=new CategoryCatalog(file);try{bad.load();throw new AssertionError();}catch(IOException expected){check(!bad.writable());}
            try{bad.put(null,"No write","star","#ffffff");throw new AssertionError();}catch(IOException expected){check(Files.readString(file).equals("broken=true\n"));}
            System.out.println("CategoryCatalogTest: "+checks+" checks OK");
        }finally{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
