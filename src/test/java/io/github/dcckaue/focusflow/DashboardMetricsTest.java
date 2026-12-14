package io.github.dcckaue.focusflow;
import java.time.*;
import java.util.*;
public class DashboardMetricsTest {
 public static void main(String[] args){
  LocalDate today=LocalDate.of(2026,12,12); ZoneId zone=ZoneId.of("America/Recife");
  Instant end=Instant.parse("2026-12-13T01:00:00Z");
  var s=new SessionStore.FocusSession(UUID.randomUUID(),null,null,"","",50,end.minusSeconds(3000),end);
  var days=DashboardMetrics.days(List.of(s),today,7,zone);
  if(days.size()!=7||days.get(6).minutes()!=50||days.get(6).count()!=1||days.get(0).minutes()!=0)throw new AssertionError("dias");
  if(DashboardMetrics.days(List.of(s),today.minusDays(1),30,zone).stream().anyMatch(d->d.count()!=0))throw new AssertionError("future");
  var late=new TaskStore.Task(UUID.randomUUID(),"late","",null,today.minusDays(1),TaskStore.Priority.BAIXA,false);
  var high=new TaskStore.Task(UUID.randomUUID(),"high","",null,today,TaskStore.Priority.ALTA,false);
  var done=new TaskStore.Task(UUID.randomUUID(),"done","",null,today.minusDays(3),TaskStore.Priority.ALTA,true);
  if(!DashboardMetrics.priorities(List.of(high,done,late),today).equals(List.of(late,high)))throw new AssertionError("priority");
  System.out.println("DashboardMetricsTest OK");
 }
}
