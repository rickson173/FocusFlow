package io.github.dcckaue.focusflow;
import java.nio.file.*;import java.util.*;import java.time.*;
public class PersonalTemplatesTest {
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("ff-models");var store=new PersonalTemplates(dir.resolve("templates.properties"));var model=new PlanningTemplates.Template("Meu estudo","Estudo","Descrição",5,GoalStore.Period.WEEKLY);store.add(model);store.add(model);if(!store.load().equals(List.of(model)))throw new AssertionError();
  var tasks=new TaskStore(dir.resolve("tasks.properties"));var task=new TaskStore.Task(UUID.randomUUID(),"Filme","",null,null,TaskStore.Priority.NORMAL,false,"Filmes e séries");tasks.save(List.of(task));if(!tasks.load().equals(List.of(task)))throw new AssertionError();
  var goals=new GoalStore(dir.resolve("goals.properties"));var goal=new GoalStore.Goal(UUID.randomUUID(),"Estudo","",5,false,GoalStore.Period.WEEKLY,List.of(new GoalStore.Revision(LocalDate.now(),5,GoalStore.Period.WEEKLY)),"Estudo");goals.save(List.of(goal));if(!goals.load().equals(List.of(goal))||!goal.archive(true).category().equals("Estudo"))throw new AssertionError();
  Path zip=dir.resolve("backup.zip");DataBackup.exportZip(dir,zip);Path dest=dir.resolve("restored");DataBackup.restore(dest,zip);if(!new PersonalTemplates(dest.resolve("templates.properties")).load().equals(List.of(model)))throw new AssertionError();System.out.println("PersonalTemplatesTest OK");
 }
}
