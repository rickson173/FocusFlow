package io.github.dcckaue.focusflow;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

final class SessionStore {
    record FocusSession(UUID id, UUID goalId, UUID taskId, String goalName, String taskName, int minutes, Instant startedAt, Instant completedAt) implements io.github.dcckaue.focusflow.core.CompletedSession {
        FocusSession {
            Objects.requireNonNull(id); Objects.requireNonNull(goalName); Objects.requireNonNull(taskName); Objects.requireNonNull(startedAt); Objects.requireNonNull(completedAt);
            if(minutes<1 || minutes>180) throw new IllegalArgumentException("Duração inválida");
        }
    }
    private final Path file;
    SessionStore() { this(defaultPath()); }
    SessionStore(Path file) { this.file=file; }
    private static Path defaultPath() {
        String local=System.getenv("LOCALAPPDATA");
        return (local==null || local.isBlank()?Path.of(System.getProperty("user.home"),".focusflow"):Path.of(local,"FocusFlow")).resolve("sessions.properties");
    }
    private static UUID optional(String s) { return s.isEmpty()?null:UUID.fromString(s); }
    List<FocusSession> load() throws IOException {
        Properties p=PropertyFiles.load(file); if(p==null)return new ArrayList<>(); List<FocusSession> result=new ArrayList<>(); Set<UUID> seen=new HashSet<>();
        try {
            if(!"1".equals(p.getProperty("format"))) throw new IllegalArgumentException("Formato desconhecido");
            for(String key:Objects.requireNonNull(p.getProperty("order")).split(",")) {
                if(key.isEmpty()) continue;
                UUID id=UUID.fromString(key); if(!seen.add(id)) throw new IllegalArgumentException("ID duplicado");
                String k=key+".";
                result.add(new FocusSession(id,optional(p.getProperty(k+"goal")),optional(p.getProperty(k+"task")),p.getProperty(k+"goalName"),p.getProperty(k+"taskName"),Integer.parseInt(p.getProperty(k+"minutes")),Instant.parse(p.getProperty(k+"start")),Instant.parse(p.getProperty(k+"end"))));
            }
        } catch(RuntimeException e) { throw new IOException("Histórico inválido",e); }
        return result;
    }
    void save(List<FocusSession> sessions) throws IOException {save(sessions,false);}
    void save(List<FocusSession> sessions,boolean finishFocus) throws IOException {
        Properties p=new Properties(); p.setProperty("format","1"); StringJoiner order=new StringJoiner(","); Set<UUID> seen=new HashSet<>();
        for(var x:sessions) {
            if(!seen.add(x.id())) throw new IOException("ID duplicado"); order.add(x.id().toString()); String k=x.id()+".";
            p.setProperty(k+"goal",Objects.toString(x.goalId(),"")); p.setProperty(k+"task",Objects.toString(x.taskId(),""));
            p.setProperty(k+"goalName",x.goalName()); p.setProperty(k+"taskName",x.taskName()); p.setProperty(k+"minutes",Integer.toString(x.minutes()));
            p.setProperty(k+"start",x.startedAt().toString()); p.setProperty(k+"end",x.completedAt().toString());
        }
        p.setProperty("order",order.toString()); PropertyFiles.save(file,p,"FocusFlow sessions",finishFocus);
    }
}
