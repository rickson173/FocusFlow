package io.github.dcckaue.focusflow;
import java.nio.file.*;import java.time.*;import java.util.*;import io.github.dcckaue.focusflow.core.*;
/** Run with the SQLite JDBC driver, in isolated temporary profiles. */
public final class LiveFocusOwnershipTest {
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 public static void main(String[] args)throws Exception{
  Path a=Files.createTempDirectory("ff084-owner"),b=Files.createTempDirectory("ff084-peer");UUID id=UUID.randomUUID();var snapshot=SyncTemporalTest.snapshot(id,FocusSnapshot.State.RUNNING,1500000,SyncTemporalTest.T);List<SyncEvent> start;
  LocalData.open(a);try{LocalData.focusEvent("START",SyncTemporalTest.json(snapshot),snapshot.observedAt());check(LocalData.mayFinishFocus(id),"origin may finish");start=LocalData.eventPage(0,100).events();}finally{LocalData.close();}
  LocalData.open(b);try{LocalData.receiveEvents(start);check(LocalData.applyLive()==1,"remote start applied");check(!LocalData.mayFinishFocus(id),"peer must not finish");check(LocalData.activeFocus().intervalId().equals(id),"same interval");}finally{LocalData.close();}
  System.out.println("LiveFocusOwnershipTest OK");
 }
}
