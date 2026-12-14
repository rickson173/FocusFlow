package io.github.dcckaue.focusflow.core;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Calendar periods shared by desktop and mobile. End dates are exclusive. */
public enum DateRange {
    DAY, WEEK, MONTH, YEAR, LAST_7, LAST_30;
    public LocalDate start(LocalDate d) {
        return switch (this) {
            case DAY -> d;
            case WEEK -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> d.withDayOfMonth(1);
            case YEAR -> d.withDayOfYear(1);
            case LAST_7 -> d.minusDays(6);
            case LAST_30 -> d.minusDays(29);
        };
    }
    public LocalDate shift(LocalDate start, int n) {
        return switch (this) {
            case DAY -> start.plusDays(n);
            case WEEK -> start.plusWeeks(n);
            case MONTH -> start.plusMonths(n);
            case YEAR -> start.plusYears(n);
            case LAST_7 -> start.plusDays(7L*n);
            case LAST_30 -> start.plusDays(30L*n);
        };
    }
    public LocalDate anchor(LocalDate start) {
        return this==LAST_7 || this==LAST_30 ? shift(start,1).minusDays(1) : start;
    }
    public LocalDate end(LocalDate date) { return shift(start(date),1); }
}
