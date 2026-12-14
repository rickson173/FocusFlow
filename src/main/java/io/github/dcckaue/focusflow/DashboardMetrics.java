package io.github.dcckaue.focusflow;
import java.time.*;
import java.util.*;
final class DashboardMetrics {
    record Day(LocalDate date, long count, long minutes) {}
    static List<Day> days(List<SessionStore.FocusSession> sessions, LocalDate today, int days, ZoneId zone) {
        return io.github.dcckaue.focusflow.core.Productivity.days(sessions,today,days,zone)
            .stream().map(d->new Day(d.date(),d.count(),d.minutes())).toList();
    }
    static List<TaskStore.Task> priorities(List<TaskStore.Task> tasks, LocalDate today){
        return tasks.stream().filter(t->!t.done()).sorted(Comparator.<TaskStore.Task,Boolean>comparing(t->t.due()==null||!t.due().isBefore(today)).thenComparing(TaskStore.Task::priority,Comparator.reverseOrder()).thenComparing(TaskStore.Task::due,Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(TaskStore.Task::title)).toList();
    }
}
