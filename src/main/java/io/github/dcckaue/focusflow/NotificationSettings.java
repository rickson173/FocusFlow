package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.file.*;
import java.util.*;

final class NotificationSettings {
    record Options(boolean sound, boolean focus, boolean rest, boolean tasks, boolean goals, boolean tray) {}
    static final Options DEFAULT = new Options(true,true,true,true,true,false);
    private final Path file;
    NotificationSettings() { this(defaultPath()); }
    NotificationSettings(Path file) { this.file=file; }
    private static Path defaultPath() {
        String local=System.getenv("LOCALAPPDATA");
        return (local==null||local.isBlank()?Path.of(System.getProperty("user.home"),".focusflow"):Path.of(local,"FocusFlow")).resolve("notifications.properties");
    }
    Options load() throws IOException {
        Properties p=PropertyFiles.load(file);if(p==null)return DEFAULT;
        return new Options(read(p,"sound"),read(p,"focus"),read(p,"rest"),read(p,"tasks"),read(p,"goals"),read(p,"tray"));
    }
    private static boolean read(Properties p,String k) throws IOException {
        String v=p.getProperty(k,k.equals("tray")?"false":"true"); if(!Set.of("true","false").contains(v)) throw new IOException("Opção inválida: "+k); return Boolean.parseBoolean(v);
    }
    void save(Options o) throws IOException {
        Properties p=new Properties();
        p.setProperty("sound",Boolean.toString(o.sound()));p.setProperty("focus",Boolean.toString(o.focus()));p.setProperty("rest",Boolean.toString(o.rest()));p.setProperty("tasks",Boolean.toString(o.tasks()));p.setProperty("goals",Boolean.toString(o.goals()));p.setProperty("tray",Boolean.toString(o.tray()));
        PropertyFiles.save(file,p,"FocusFlow notifications");
    }
}
