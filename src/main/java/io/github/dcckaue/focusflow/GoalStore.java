package io.github.dcckaue.focusflow;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.time.*;

/** Local storage for goals; no external database required. */
final class GoalStore {
    enum Period {
        DAILY("Diária"), WEEKLY("Semanal"), MONTHLY("Mensal");
        final String label; Period(String label) { this.label=label; }
        public String toString(){ return label; }
        private io.github.dcckaue.focusflow.core.DateRange core(){return switch(this){
            case DAILY -> io.github.dcckaue.focusflow.core.DateRange.DAY;
            case WEEKLY -> io.github.dcckaue.focusflow.core.DateRange.WEEK;
            case MONTHLY -> io.github.dcckaue.focusflow.core.DateRange.MONTH;
        };}
        LocalDate start(LocalDate d){return core().start(d);}
        LocalDate end(LocalDate d){return core().end(d);}
    }
    record Revision(LocalDate from, int target, Period period) {
        Revision { Objects.requireNonNull(from); Objects.requireNonNull(period); if(target<1 || target>200) throw new IllegalArgumentException("Meta inválida"); }
    }
    record Goal(UUID id, String name, String description, int target, boolean archived, Period period, List<Revision> revisions, String category) {
        Goal(UUID id,String name,String description,int target,boolean archived,Period period,List<Revision> revisions){this(id,name,description,target,archived,period,revisions,"Sem categoria");}
        Goal withCategory(String value){return new Goal(id,name,description,target,archived,period,revisions,value);}
        Goal { revisions=List.copyOf(revisions); if(revisions.isEmpty()) throw new IllegalArgumentException("Sem revisão"); }
        Goal archive(boolean value){ return new Goal(id,name,description,target,value,period,revisions,category); }
        Goal edit(String name,String description,int target,Period period,LocalDate date){
            var next=new ArrayList<>(revisions);
            if(this.target!=target || this.period!=period){ next.removeIf(r->r.from().equals(date)); next.add(new Revision(date,target,period)); next.sort(Comparator.comparing(Revision::from)); }
            return new Goal(id,name,description,target,archived,period,next,category);
        }
        Optional<Revision> at(LocalDate date){ return revisions.stream().filter(r->!r.from().isAfter(date)).max(Comparator.comparing(Revision::from)); }
    }
    private final Path file;
    GoalStore(Path file) { this.file=file; }
    GoalStore() {
        String local = System.getenv("LOCALAPPDATA");
        file = (local == null || local.isBlank() ? Path.of(System.getProperty("user.home"), ".focusflow") : Path.of(local, "FocusFlow")).resolve("goals.properties");
    }
    List<Goal> load() throws IOException {
        List<Goal> result = new ArrayList<>();
        boolean migration=false;
        Properties props=PropertyFiles.load(file); if(props==null)return result;
        try {
            for (String id : props.getProperty("order", "").split(",")) {
                if (id.isBlank()) continue;
                String prefix = id + ".";
                String name = Objects.requireNonNull(props.getProperty(prefix + "name"));
                int target = Integer.parseInt(props.getProperty(prefix + "target"));
                if (name.isBlank() || target < 1 || target > 200) throw new IllegalArgumentException("Meta inválida");
                Period period=Period.valueOf(props.getProperty(prefix+"period","WEEKLY"));
                List<Revision> revisions=new ArrayList<>();
                String raw=props.getProperty(prefix+"revisions");
                if(raw==null) { migration=true; revisions.add(new Revision(period.start(LocalDate.now()),target,period)); }
                else for(String part:raw.split(";")){ String[] a=part.split(","); revisions.add(new Revision(LocalDate.parse(a[0]),Integer.parseInt(a[1]),Period.valueOf(a[2]))); }
                result.add(new Goal(UUID.fromString(id), name, props.getProperty(prefix + "description", ""), target, Boolean.parseBoolean(props.getProperty(prefix + "archived", "false")),period,revisions,props.getProperty(prefix+"category","Sem categoria")));
            }
        } catch (RuntimeException e) { throw new IOException("Arquivo de objetivos inválido", e); }
        if(migration) save(result);
        return result;
    }
    void save(List<Goal> goals) throws IOException {
        Properties props = new Properties();
        StringJoiner order = new StringJoiner(",");
        for (Goal goal : goals) {
            String id = goal.id().toString(); order.add(id);
            props.setProperty(id + ".name", goal.name()); props.setProperty(id+".category",goal.category());
            props.setProperty(id + ".description", goal.description());
            props.setProperty(id + ".target", Integer.toString(goal.target()));
            props.setProperty(id + ".archived", Boolean.toString(goal.archived()));
            props.setProperty(id+".period",goal.period().name());
            StringJoiner revisions=new StringJoiner(";");
            for(var r:goal.revisions()) revisions.add(r.from()+","+r.target()+","+r.period().name());
            props.setProperty(id+".revisions",revisions.toString());
        }
        props.setProperty("order", order.toString()); PropertyFiles.save(file,props,"FocusFlow goals");
    }
}
