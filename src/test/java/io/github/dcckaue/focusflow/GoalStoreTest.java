package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.time.*;
import java.util.*;
public class GoalStoreTest {
 public static void main(String[] args) throws Exception {
  Path dir=Files.createTempDirectory("ff-goals"); Path file=dir.resolve("goals.properties");
  try {
   UUID id=UUID.randomUUID(); Files.writeString(file,"order="+id+"\n"+id+".name=English\n"+id+".target=15\n");
   var store=new GoalStore(file); var old=store.load().getFirst();
   assert old.period()==GoalStore.Period.WEEKLY; assert old.at(LocalDate.now()).orElseThrow().target()==15;
   assert Files.readString(file).contains("revisions");
   LocalDate tomorrow=LocalDate.now().plusDays(1); var changed=old.edit("English","",20,GoalStore.Period.MONTHLY,tomorrow);
   store.save(List.of(changed)); var loaded=store.load().getFirst();
   assert loaded.at(LocalDate.now()).orElseThrow().target()==15;
   assert loaded.at(tomorrow).orElseThrow().target()==20;
   assert loaded.archive(true).revisions().equals(loaded.revisions());
   assert GoalStore.Period.MONTHLY.end(LocalDate.of(2028,2,29)).equals(LocalDate.of(2028,3,1));
   assert GoalStore.Period.WEEKLY.start(LocalDate.of(2026,12,13)).equals(LocalDate.of(2026,12,7));
   assert GoalStore.Period.DAILY.end(tomorrow).equals(tomorrow.plusDays(1));
   System.out.println("GoalStore tests passed");
  } finally { Files.deleteIfExists(file); Files.deleteIfExists(dir); }
 }
}
