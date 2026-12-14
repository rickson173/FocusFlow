package io.github.dcckaue.focusflow;
import java.time.*;import java.util.*;
public class StatisticsMetricsTest {
 public static void main(String[] args){
  var z=ZoneId.of("UTC");var day=LocalDate.of(2026,12,7);var id=UUID.randomUUID();var g=new GoalStore.Goal(id,"Inglês","",2,false,GoalStore.Period.WEEKLY,List.of(new GoalStore.Revision(day,2,GoalStore.Period.WEEKLY)));
  var a=day.atStartOfDay(z).toInstant();var b=a.plusSeconds(86400);var s=List.of(new SessionStore.FocusSession(UUID.randomUUID(),id,null,"Inglês","",50,a,a.plusSeconds(3000)),new SessionStore.FocusSession(UUID.randomUUID(),id,null,"Inglês","",25,b,b.plusSeconds(1500)));
  assert StatisticsMetrics.total(s,z).minutes()==75;assert StatisticsMetrics.between(s,day,day.plusDays(1),z).size()==1;assert StatisticsMetrics.streak(s,day.plusDays(2),z)==2;assert StatisticsMetrics.streak(s,day.plusDays(3),z)==0;assert StatisticsMetrics.groups(s,List.of(g)).getFirst().count()==2;assert StatisticsMetrics.compliance(s,List.of(g),day,day.plusWeeks(1),z).achieved()==1;assert StatisticsMetrics.compliance(s,List.of(g),day,day.plusDays(6),z).periods()==0;assert StatisticsMetrics.Range.YEAR.start(day).equals(LocalDate.of(2026,1,1));for(var r:List.of(StatisticsMetrics.Range.LAST_7,StatisticsMetrics.Range.LAST_30)){
   var start=r.start(day);assert r.shift(start,1).equals(day.plusDays(1));assert r.anchor(start).equals(day);
   var previous=r.shift(start,-1);assert r.start(r.anchor(previous)).equals(previous);assert r.shift(previous,1).equals(start);
  } var daily=StatisticsMetrics.Range.DAY; assert daily.start(day).equals(day); assert daily.shift(day,1).equals(day.plusDays(1)); assert daily.shift(day,-1).equals(day.minusDays(1)); assert daily.anchor(day).equals(day); System.out.println("StatisticsMetrics OK");
 }
}
