package io.github.dcckaue.focusflow;
import java.nio.file.*;
public class NotificationSettingsTest {
 public static void main(String[] args) throws Exception {
  Path dir=Files.createTempDirectory("ff-notify-test"), file=dir.resolve("settings.properties");
  try {var store=new NotificationSettings(file);if(!store.load().equals(NotificationSettings.DEFAULT))throw new AssertionError();var options=new NotificationSettings.Options(false,true,false,true,false,false);store.save(options);if(!store.load().equals(options))throw new AssertionError();Files.writeString(file,"sound=invalid");try{store.load();throw new AssertionError();}catch(java.io.IOException expected){}if(!Files.readString(file).equals("sound=invalid"))throw new AssertionError();System.out.println("Notification settings: OK");}finally{Files.deleteIfExists(file);Files.deleteIfExists(dir);}
 }
}
