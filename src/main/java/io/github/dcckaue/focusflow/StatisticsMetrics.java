package io.github.dcckaue.focusflow;
import java.time.*;
import java.util.*;
import io.github.dcckaue.focusflow.core.DateRange;
import io.github.dcckaue.focusflow.core.Productivity;
final class StatisticsMetrics {
    enum Range { DAY("Hoje"), WEEK("Semanal"), MONTH("Mensal"), YEAR("Anual"), LAST_7("Últimos 7 dias"), LAST_30("Últimos 30 dias");
        final String text; Range(String text){this.text=text;} public String toString(){return text;}
        private DateRange core(){return DateRange.valueOf(name());}
        LocalDate start(LocalDate d){return core().start(d);}
        LocalDate shift(LocalDate d,int n){return core().shift(d,n);}
        LocalDate anchor(LocalDate start){return core().anchor(start);}
    }
    record Total(long count,long minutes,long activeDays) {}
    record Group(UUID id,String name,long count,long minutes) {}
    record Compliance(long achieved,long periods) {}
    static LocalDate date(SessionStore.FocusSession s,ZoneId z){return Productivity.date(s,z);}
    static List<SessionStore.FocusSession> between(List<SessionStore.FocusSession> s,LocalDate from,LocalDate until,ZoneId z){return Productivity.between(s,from,until,z);}
    static Total total(List<SessionStore.FocusSession> s,ZoneId z){var t=Productivity.total(s,z);return new Total(t.count(),t.minutes(),t.activeDays());}
    static List<Group> groups(List<SessionStore.FocusSession> s,List<GoalStore.Goal> goals){
        Map<UUID,String> names=new HashMap<>(); for(var g:goals) names.put(g.id(),g.name());
        Map<UUID,List<SessionStore.FocusSession>> map=new HashMap<>(); for(var x:s) map.computeIfAbsent(x.goalId(),k->new ArrayList<>()).add(x);
        return map.entrySet().stream().map(e->{var v=e.getValue();return new Group(e.getKey(),e.getKey()==null?"Sem objetivo":names.getOrDefault(e.getKey(),v.get(v.size()-1).goalName()),v.size(),v.stream().mapToLong(SessionStore.FocusSession::minutes).sum());}).sorted(Comparator.comparingLong(Group::minutes).reversed().thenComparing(Group::name)).toList();
    }
    static int streak(List<SessionStore.FocusSession> s,LocalDate today,ZoneId z){return Productivity.streak(s,today,z);}
    // Only complete periods with an unchanged revision are scored; archive dates were not recorded.
    static Compliance compliance(List<SessionStore.FocusSession> sessions,List<GoalStore.Goal> goals,LocalDate from,LocalDate until,ZoneId z){
        long achieved=0, periods=0;
        for(var g:goals){if(g.archived())continue;for(LocalDate d=from;d.isBefore(until);d=d.plusDays(1)){
            var r=g.at(d);if(r.isEmpty())continue;var v=r.get();if(!v.period().start(d).equals(d))continue;var end=v.period().end(d);if(end.isAfter(until))continue;
            LocalDate day=d; if(g.revisions().stream().anyMatch(x->x.from().isAfter(day)&&x.from().isBefore(end)))continue;
            periods++;long count=between(sessions,d,end,z).stream().filter(x->g.id().equals(x.goalId())).count();if(count>=v.target())achieved++;
        }}return new Compliance(achieved,periods);
    }
}
