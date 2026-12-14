package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public class DataBackupTest {
 public static void main(String[] args)throws Exception{
  Path base=Files.createTempDirectory("ff-test"),dir=base.resolve("data"),zip=base.resolve("backup.zip");
  AppSettings s=new AppSettings(dir.resolve("settings.properties"));var opts=new AppSettings.Options(true,AppSettings.Accent.VERDE,40,5);s.save(opts);if(!s.load().equals(opts))throw new AssertionError();
  new GoalStore(dir.resolve("goals.properties")).save(List.of());DataBackup.exportZip(dir,zip);s.save(AppSettings.DEFAULT);new NotificationSettings(dir.resolve("notifications.properties")).save(NotificationSettings.DEFAULT);DataBackup.restore(dir,zip);if(!s.load().equals(opts)||Files.exists(dir.resolve("notifications.properties")))throw new AssertionError();
  Path bad=base.resolve("bad.zip");try(var z=new ZipOutputStream(Files.newOutputStream(bad))){z.putNextEntry(new ZipEntry("../evil"));z.closeEntry();}try{DataBackup.restore(dir,bad);throw new AssertionError();}catch(java.io.IOException expected){}if(!s.load().equals(opts))throw new AssertionError();
  Path csv=base.resolve("history.csv");DataBackup.csv(csv,List.of());if(!Files.readString(csv).contains("Objetivo;Tarefa"))throw new AssertionError();if(!DataBackup.cell("=1+1").equals("\"'=1+1\""))throw new AssertionError();System.out.println("OK");
 }
}
