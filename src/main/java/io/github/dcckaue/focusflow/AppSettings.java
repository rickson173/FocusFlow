package io.github.dcckaue.focusflow;
import java.io.*;
import java.nio.file.*;
import java.util.*;

final class AppSettings {
    enum Accent { ROXO, AZUL, VERDE }
    record Options(boolean light, Accent accent, int focus, int rest) {
        Options { Objects.requireNonNull(accent); if(focus<1||focus>180||rest<1||rest>60) throw new IllegalArgumentException("Duração inválida"); }
    }
    static final Options DEFAULT=new Options(false,Accent.ROXO,50,10);
    static Path directory(){String local=System.getenv("LOCALAPPDATA");return local==null||local.isBlank()?Path.of(System.getProperty("user.home"),".focusflow"):Path.of(local,"FocusFlow");}
    private final Path file;
    AppSettings(){this(directory().resolve("settings.properties"));}
    AppSettings(Path file){this.file=file;}
    Options load() throws IOException {
        Properties p=PropertyFiles.load(file);if(p==null)return DEFAULT;try{String light=p.getProperty("light","false");if(!Set.of("true","false").contains(light))throw new IllegalArgumentException();return new Options(Boolean.parseBoolean(light),Accent.valueOf(p.getProperty("accent","ROXO")),Integer.parseInt(p.getProperty("focus","50")),Integer.parseInt(p.getProperty("rest","10")));}catch(IllegalArgumentException ex){throw new IOException("Preferências inválidas",ex);}
    }
    void save(Options o)throws IOException{Properties p=new Properties();p.setProperty("light",Boolean.toString(o.light()));p.setProperty("accent",o.accent().name());p.setProperty("focus",Integer.toString(o.focus()));p.setProperty("rest",Integer.toString(o.rest()));PropertyFiles.save(file,p,"FocusFlow settings");}
    static void replace(Path from,Path to)throws IOException{try{Files.move(from,to,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(from,to,StandardCopyOption.REPLACE_EXISTING);}}
}
