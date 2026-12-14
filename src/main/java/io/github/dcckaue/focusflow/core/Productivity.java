package io.github.dcckaue.focusflow.core;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure calculations. No device clock, UI, filesystem or network dependencies. */
public final class Productivity {
    private Productivity() {}
    public record Day(LocalDate date, long count, long minutes) {}
    public record Total(long count, long minutes, long activeDays) {}

    public static LocalDate date(CompletedSession session, ZoneId zone) {
        return session.completedAt().atZone(zone).toLocalDate();
    }
    public static <T extends CompletedSession> List<T> between(List<T> sessions, LocalDate from, LocalDate until, ZoneId zone) {
        List<T> result = new ArrayList<>();
        for (T session : sessions) {
            LocalDate day = date(session, zone);
            if (!day.isBefore(from) && day.isBefore(until)) result.add(session);
        }
        return Collections.unmodifiableList(result);
    }
    public static Total total(List<? extends CompletedSession> sessions, ZoneId zone) {
        long minutes = 0;
        Set<LocalDate> dates = new HashSet<>();
        for (CompletedSession session : sessions) {
            minutes += session.minutes(); dates.add(date(session, zone));
        }
        return new Total(sessions.size(), minutes, dates.size());
    }
    public static List<Day> days(List<? extends CompletedSession> sessions, LocalDate today, int days, ZoneId zone) {
        if (days < 1 || days > 366) throw new IllegalArgumentException("Intervalo inválido");
        LocalDate first = today.minusDays(days-1L);
        Map<LocalDate,long[]> totals = new HashMap<>();
        for (CompletedSession session : sessions) {
            LocalDate d = date(session, zone);
            if (d.isBefore(first) || d.isAfter(today)) continue;
            long[] a = totals.computeIfAbsent(d,k->new long[2]);
            a[0]++; a[1]+=session.minutes();
        }
        List<Day> result = new ArrayList<>();
        for (int i=0;i<days;i++) {
            LocalDate d=first.plusDays(i);
            long[] a=totals.get(d);
            result.add(new Day(d,a==null?0:a[0],a==null?0:a[1]));
        }
        return Collections.unmodifiableList(result);
    }
    public static int streak(List<? extends CompletedSession> sessions, LocalDate today, ZoneId zone) {
        Set<LocalDate> dates = new HashSet<>();
        for (CompletedSession session : sessions) dates.add(date(session,zone));
        LocalDate day=dates.contains(today)?today:today.minusDays(1);
        int n=0;
        while (dates.contains(day)) { n++; day=day.minusDays(1); }
        return n;
    }
}
