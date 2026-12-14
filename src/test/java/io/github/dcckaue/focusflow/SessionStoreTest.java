package io.github.dcckaue.focusflow;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.io.IOException;
public class SessionStoreTest {
 public static void main(String[] args) throws Exception {
  Path dir=Files.createTempDirectory("ff-session-test"), file=dir.resolve("sessions.properties");
  try {
   var store=new SessionStore(file); assert store.load().isEmpty();
   var a=new SessionStore.FocusSession(UUID.randomUUID(),UUID.randomUUID(),null,"Inglês","Sem tarefa",50,Instant.EPOCH,Instant.EPOCH.plusSeconds(3100));
   var b=new SessionStore.FocusSession(UUID.randomUUID(),null,null,"Sem objetivo","Sem tarefa",1,Instant.EPOCH,Instant.EPOCH.plusSeconds(60));
   store.save(List.of(a,b)); assert new SessionStore(file).load().equals(List.of(a,b));
   store.save(List.of(b)); assert store.load().equals(List.of(b));
   try { store.save(List.of(b,b)); throw new AssertionError(); } catch(IOException expected) {} assert store.load().equals(List.of(b));
   Files.writeString(file,"format=1\norder=invalid"); try { store.load(); throw new AssertionError(); } catch(IOException expected) {} assert Files.readString(file).contains("invalid");
   System.out.println("SessionStore: OK");
  } finally { Files.deleteIfExists(file); Files.deleteIfExists(dir); }
 }
}
