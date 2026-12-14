package io.github.dcckaue.focusflow.core;

import java.time.*;
import java.util.*;

public final class PortableCoreTest {
    record Sample(Instant completedAt,int minutes) implements CompletedSession {}
    public static void main(String[] args) {
        long[] now={0}; Countdown c=new Countdown(()->now[0]);
        c.reset(1); c.start(); now[0]=15_000_000_000L;
        assert c.seconds()==45 && c.progress()==.25;
        assert !c.pause(); now[0]+=80_000_000_000L;
        assert c.seconds()==45 && c.state()==Countdown.State.PAUSED;
        c.start(); now[0]+=45_000_000_000L;
        assert c.poll() && !c.poll() && c.state()==Countdown.State.FINISHED;
        LocalDate leap=LocalDate.of(2024,2,29);
        assert DateRange.MONTH.end(leap).equals(LocalDate.of(2024,3,1));
        for (DateRange r:DateRange.values()) {
            LocalDate start=r.start(leap);
            assert r.start(r.anchor(start)).equals(start);
            assert r.shift(r.shift(start,1),-1).equals(start);
        }
        ZoneId zone=ZoneId.of("America/Recife");
        var data=List.of(new Sample(Instant.parse("2026-12-13T01:00:00Z"),50),new Sample(Instant.parse("2026-12-13T04:00:00Z"),25));
        LocalDate day=LocalDate.of(2026,12,13);
        assert Productivity.days(data,day,2,zone).equals(List.of(new Productivity.Day(day.minusDays(1),1,50),new Productivity.Day(day,1,25)));
        assert Productivity.total(data,zone).equals(new Productivity.Total(2,75,2));
        assert Productivity.between(data,day,day.plusDays(1),zone).size()==1;
        assert Productivity.streak(data,day.plusDays(1),zone)==2;
        assert Productivity.streak(data,day.plusDays(2),zone)==0;
        assert Productivity.days(List.of(),leap,366,zone).size()==366;
        assert Productivity.total(List.of(),zone).equals(new Productivity.Total(0,0,0));
        System.out.println("PortableCoreTest OK");
    }
}
