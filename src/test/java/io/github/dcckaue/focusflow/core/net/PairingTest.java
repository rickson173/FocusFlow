package io.github.dcckaue.focusflow.core.net;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.TimeUnit;
import io.github.dcckaue.focusflow.core.SyncEvent;

public final class PairingTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    interface Call{void run()throws Exception;}
    static void rejects(Call c)throws Exception{try{c.run();throw new AssertionError("Expected rejection");}catch(IOException|IllegalArgumentException expected){}}
    static byte[] token(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);return b;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("ff081-pairing-");UUID pc=UUID.randomUUID(),mobile=UUID.randomUUID(),other=UUID.randomUUID();byte[] secret=token();
        try{
            Path identityFile=dir.resolve("identity.p12");var identity=PairingIdentity.open(identityFile,pc);check(Arrays.equals(identity.fingerprint(),PairingIdentity.open(identityFile,pc).fingerprint()));rejects(()->PairingIdentity.open(identityFile,other));
            Path registryFile=dir.resolve("devices.properties");AtomicLong nano=new AtomicLong(1),wall=new AtomicLong(1000);var registry=new PairingRegistry(registryFile,pc,nano::get,wall::get);
            var store=new SyncServer.Store(){public SyncServer.Page pull(long c,int l){return new SyncServer.Page(c,List.of());}public int stage(List<SyncEvent> e){throw new AssertionError();}};
            try(var server=new SyncServer(identity.context(),new InetSocketAddress("127.0.0.1",0),pc,store,registry,registry)){
                var ticket=registry.issue("127.0.0.1",server.port(),identity.fingerprint());check(ticket.equals(PairingTicket.parse(ticket.toUri())));check(!ticket.toString().contains(ticket.code()));rejects(()->PairingTicket.parse(ticket.toUri()+"&v=1"));rejects(()->PairingTicket.parse(ticket.toUri().replace("127.0.0.1","example.org")));
                var replaced=registry.issue("127.0.0.1",server.port(),identity.fingerprint());try(var client=new SyncClient(ticket.address(),mobile,pc,secret,ticket.fingerprint())){rejects(()->client.pair(ticket));rejects(client::ping);}
                nano.addAndGet(TimeUnit.MINUTES.toNanos(2));try(var client=new SyncClient(replaced.address(),mobile,pc,secret,replaced.fingerprint())){rejects(()->client.pair(replaced));}check(!registry.pending());
                var fresh=registry.issue("127.0.0.1",server.port(),identity.fingerprint());
                try(var wrong=new SyncClient(fresh.address(),mobile,pc,secret,token())){rejects(()->wrong.pair(fresh));}check(registry.pending());
                try(var client=new SyncClient(fresh.address(),mobile,pc,secret,fresh.fingerprint())){rejects(client::ping);client.pair(fresh);check(!registry.pending()&&registry.enrolled());client.ping();rejects(()->client.pair(fresh));}
                try(var client=new SyncClient(fresh.address(),other,pc,token(),fresh.fingerprint())){rejects(()->client.pair(fresh));}
                check(registry.devices().equals(Set.of(mobile)));check(!Files.readString(registryFile).contains(PairingTicket.encode(secret)));
                var reloaded=new PairingRegistry(registryFile,pc);check(reloaded.accepts(mobile,secret));check(!reloaded.accepts(mobile,token()));check(!reloaded.pending());
                registry.revoke(mobile);try(var client=new SyncClient(fresh.address(),mobile,pc,secret,fresh.fingerprint())){rejects(client::ping);}check(new PairingRegistry(registryFile,pc).devices().isEmpty());
                var canceled=registry.issue("127.0.0.1",server.port(),identity.fingerprint());registry.cancel();try(var client=new SyncClient(canceled.address(),other,pc,token(),canceled.fingerprint())){rejects(()->client.pair(canceled));}
                var failure=registry.issue("127.0.0.1",server.port(),identity.fingerprint());Files.delete(registryFile);Files.createDirectory(registryFile);try(var client=new SyncClient(failure.address(),other,pc,token(),failure.fingerprint())){rejects(()->client.pair(failure));}check(registry.pending()&&registry.devices().isEmpty());
            }
            System.out.println("PairingTest OK: persistent certificate, QR payload, expiry, replacement, TLS pin, single use, registry restart, revoke, cancellation, rollback");
        }finally{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    }
}
