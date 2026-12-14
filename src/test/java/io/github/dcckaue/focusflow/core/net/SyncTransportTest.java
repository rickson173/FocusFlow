package io.github.dcckaue.focusflow.core.net;

import io.github.dcckaue.focusflow.core.SyncEvent;
import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;

/** Real loopback TLS test, no SQLite or JavaFX needed. Requires a temporary PKCS12 from keytool. */
public final class SyncTransportTest {
    private static void check(boolean condition){if(!condition)throw new AssertionError();}
    @FunctionalInterface interface Call {void run()throws Exception;}
    private static void fails(Call c)throws Exception{try{c.run();throw new AssertionError("Expected failure");}catch(IOException|IllegalArgumentException expected){}}
    private static SyncEvent event(UUID device,long seq){return new SyncEvent(UUID.randomUUID(),device,seq,Instant.now(),"TASK",UUID.randomUUID().toString(),"CREATE",0,1,null,null,"{\"name\":\"ação 🚀\"}","LOCAL",null);}
    public static void main(String[] args)throws Exception{
        var ks=KeyStore.getInstance("PKCS12");try(var in=Files.newInputStream(Path.of(args[0]))){ks.load(in,args[1].toCharArray());}
        var km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(ks,args[1].toCharArray());var tls=SSLContext.getInstance("TLS");tls.init(km.getKeyManagers(),null,null);
        byte[] pin=MessageDigest.getInstance("SHA-256").digest(ks.getCertificate("sync").getEncoded());byte[] token=new byte[32];new SecureRandom().nextBytes(token);byte[] hash=SyncServer.tokenHash(token);
        UUID pc=UUID.randomUUID(),mobile=UUID.randomUUID();var first=event(pc,1);var second=event(pc,2);var remote=event(mobile,1);var received=new LinkedHashMap<UUID,SyncEvent>();
        var store=new SyncServer.Store(){public synchronized SyncServer.Page pull(long cursor,int limit)throws IOException{if(cursor==99)throw new SyncServer.PageTooLarge();var events=List.of(first,second);int from=(int)Math.min(cursor,2),to=Math.min(2,from+limit);return new SyncServer.Page(from==to?cursor:to,events.subList(from,to));}public synchronized int stage(List<SyncEvent> events)throws IOException{if(events.get(0).sequence()==3)throw new IOException("Simulated rollback");int n=0;for(var e:events){if(received.putIfAbsent(e.eventId(),e)==null)n++;}return n;}};
        try(var server=new SyncServer(tls,new InetSocketAddress(InetAddress.getLoopbackAddress(),0),pc,store,(id,secret)->mobile.equals(id)&&SyncServer.matchesHash(hash,secret))){
            var address=new InetSocketAddress(InetAddress.getLoopbackAddress(),server.port());
            try(var client=new SyncClient(address,mobile,pc,token,pin)){
                check(Math.abs(client.ping().offsetMillis())<2000);var p=client.pull(0,1);check(p.cursor()==1&&p.events().equals(List.of(first)));p=client.pull(p.cursor(),100);check(p.cursor()==2&&p.events().equals(List.of(second)));check(client.pull(2,100).events().isEmpty());
                check(client.push(List.of(remote)).inserted()==1);check(client.push(List.of(remote)).inserted()==0);check(received.size()==1);
                try{client.push(List.of(event(mobile,3)));throw new AssertionError();}catch(SyncClient.RemoteError e){check(e.retryable());}
                try{client.pull(99,1);throw new AssertionError();}catch(SyncClient.RemoteError e){check(e.tooLarge());}
                fails(()->client.push(List.of(first)));fails(()->client.pull(-1,1));
            }
            try(var wrong=new SyncClient(address,mobile,pc,new byte[32],pin)){try{wrong.ping();throw new AssertionError();}catch(SyncClient.RemoteError e){check(e.authenticationFailed());}}
            try(var wrong=new SyncClient(address,UUID.randomUUID(),pc,token,pin)){try{wrong.ping();throw new AssertionError();}catch(SyncClient.RemoteError e){check(e.authenticationFailed());}}
            try(var wrong=new SyncClient(address,mobile,pc,token,new byte[32])){fails(wrong::ping);}
            try(var wrong=new SyncClient(address,mobile,UUID.randomUUID(),token,pin)){fails(wrong::ping);}
            check(received.size()==1);
        }
        byte[] bytes=SyncWire.encode(out->SyncWire.event(out,remote));check(SyncWire.event(new DataInputStream(new ByteArrayInputStream(bytes))).equals(remote));
        fails(()->SyncWire.receive(new ByteArrayInputStream(new byte[]{127,0,0,0})));fails(()->SyncWire.receive(new ByteArrayInputStream(new byte[]{0,0,0,10,1})));
        fails(()->SyncWire.encode(out->out.write(new byte[SyncWire.MAX_FRAME+1])));
        System.out.println("SyncTransportTest OK: TLS pin, device authentication, pagination, duplicate ACK, rollback/retry, limits, Unicode and truncated frames");
    }
}
