package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

final class TaskStore {
    enum Priority { BAIXA, NORMAL, ALTA }
    record Task(UUID id, String title, String description, UUID goalId, LocalDate due, Priority priority, boolean done, String category) {
        Task(UUID id,String title,String description,UUID goalId,LocalDate due,Priority priority,boolean done){this(id,title,description,goalId,due,priority,done,"Sem categoria");}
    }
    private final Path file;
    TaskStore() { this(defaultPath()); }
    TaskStore(Path file) { this.file = file; }
    private static Path defaultPath() {
        String local = System.getenv("LOCALAPPDATA");
        return (local == null || local.isBlank() ? Path.of(System.getProperty("user.home"), ".focusflow") : Path.of(local, "FocusFlow")).resolve("tasks.properties");
    }
    List<Task> load() throws IOException {
        var result = new ArrayList<Task>();
        var props=PropertyFiles.load(file); if(props==null)return result;
        try {
            var seen = new HashSet<UUID>();
            for (String raw : props.getProperty("order", "").split(",")) {
                if (raw.isBlank()) continue;
                UUID id = UUID.fromString(raw); String p = raw + ".";
                String title = Objects.requireNonNull(props.getProperty(p + "title"));
                String goal = props.getProperty(p + "goal", ""), due = props.getProperty(p + "due", "");
                String done = props.getProperty(p + "done", "false");
                if (!seen.add(id) || title.isBlank() || !Set.of("true", "false").contains(done)) throw new IllegalArgumentException("Tarefa inválida");
                result.add(new Task(id, title, props.getProperty(p + "description", ""), goal.isEmpty() ? null : UUID.fromString(goal), due.isEmpty() ? null : LocalDate.parse(due), Priority.valueOf(props.getProperty(p + "priority", "NORMAL")), Boolean.parseBoolean(done), props.getProperty(p+"category","Sem categoria")));
            }
        } catch (RuntimeException e) { throw new IOException("Arquivo de tarefas inválido", e); }
        return result;
    }
    void save(List<Task> tasks) throws IOException {
        var props = new Properties(); var order = new StringJoiner(",");
        for (Task t : tasks) {
            String id = t.id().toString(), p = id + "."; order.add(id);
            props.setProperty(p+"title", t.title()); props.setProperty(p+"description", t.description());
            props.setProperty(p+"goal", t.goalId()==null ? "" : t.goalId().toString());
            props.setProperty(p+"due", t.due()==null ? "" : t.due().toString());
            props.setProperty(p+"priority", t.priority().name()); props.setProperty(p+"done", Boolean.toString(t.done())); props.setProperty(p+"category",t.category());
        }
        props.setProperty("order", order.toString()); PropertyFiles.save(file,props,"FocusFlow tasks");
    }
}
