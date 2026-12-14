package io.github.dcckaue.focusflow.core.net;

import io.github.dcckaue.focusflow.core.SyncEvent;
import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

public final class LanDiscoveryTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        var ks=KeyStore.getInstance("PKCS12");try(var in=Files.newInputStream(Path.of(args[0]))){ks.load(in,args[1].toCharArray());}
        var km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(ks,args[1].toCharArray());var tls=SSLContext.getInstance("TLS");tls.init(km.getKeyManagers(),null,null);
        byte[] pin=MessageDigest.getInstance("SHA-256").digest(ks.getCertificate("sync").getEncoded());byte[] token=new byte[32];new SecureRandom().nextBytes(token);
        UUID pc=UUID.randomUUID(),mobile=UUID.randomUUID();InetAddress loop=InetAddress.getByName("127.0.0.1"),any=InetAddress.getByName("0.0.0.0");
        var store=new SyncServer.Store(){public SyncServer.Page pull(long cursor,int limit){return new SyncServer.Page(cursor,List.of());}public int stage(List<SyncEvent> events){return 0;}};
        int udp,firstPort;
        try(var server=new SyncServer(tls,new InetSocketAddress(any,0),pc,store,(id,secret)->mobile.equals(id)&&SyncServer.matchesHash(SyncServer.tokenHash(token),secret));var responder=new LanDiscovery.Responder(pc,server.port(),any,new InetSocketAddress(any,0))){
            udp=responder.port();firstPort=server.port();
            check(LanDiscovery.discover(UUID.randomUUID(),List.of(loop),udp,200).isEmpty(),"wrong UUID");
            try(var raw=new DatagramSocket()){raw.setSoTimeout(150);raw.send(new DatagramPacket(new byte[41],41,loop,udp));try{raw.receive(new DatagramPacket(new byte[80],80));throw new AssertionError("malformed query got answer");}catch(SocketTimeoutException expected){}}
            var found=LanDiscovery.discover(pc,List.of(loop,loop),udp,300);check(found.equals(List.of(new InetSocketAddress(loop,firstPort))),"dedup/address/port");
            try(var client=new SyncClient(found.get(0),mobile,pc,token,pin)){check(client.pull(0,1).events().isEmpty(),"TLS at discovered endpoint");}
            try(var client=new SyncClient(found.get(0),mobile,pc,token,new byte[32])){try{client.ping();throw new AssertionError("discovery bypassed TLS pin");}catch(IOException expected){}}
            // Real interface-directed broadcast, when the environment exposes one.
            var broadcasts=new ArrayList<InetAddress>();for(var nic:Collections.list(NetworkInterface.getNetworkInterfaces()))if(nic.isUp()&&!nic.isLoopback())for(var ia:nic.getInterfaceAddresses())if(ia.getBroadcast()!=null)broadcasts.add(ia.getBroadcast());
            if(!broadcasts.isEmpty()){var lan=LanDiscovery.discover(pc,broadcasts,udp,700);check(lan.stream().anyMatch(x->!x.getAddress().isLoopbackAddress()&&x.getPort()==firstPort),"real directed broadcast");System.out.println("Directed broadcast OK: "+lan);}
        }
        check(LanDiscovery.discover(pc,List.of(loop),udp,200).isEmpty(),"closed responder");
        // Same identity at a different address and TLS port (simulated relocation, not real DHCP).
        InetAddress changed=InetAddress.getByName("127.0.0.2");int newPort=firstPort==65535?65534:firstPort+1;
        try(var responder=new LanDiscovery.Responder(pc,newPort,changed,new InetSocketAddress(changed,udp))){var found=LanDiscovery.discover(pc,List.of(changed),udp,300);check(found.equals(List.of(new InetSocketAddress(changed,newPort))),"relocated endpoint");}
        // Forge a reply with the wrong nonce from the correct UDP port.
        try(var fake=new DatagramSocket(new InetSocketAddress(loop,0))){Thread t=new Thread(()->{try{var p=new DatagramPacket(new byte[40],40);fake.receive(p);var data=p.getData();data[5]=2;data[22]^=1;data[38]=0x12;data[39]=0x34;fake.send(new DatagramPacket(data,data.length,p.getAddress(),p.getPort()));}catch(IOException ignored){}});t.setDaemon(true);t.start();check(LanDiscovery.discover(pc,List.of(loop),fake.getLocalPort(),250).isEmpty(),"wrong nonce");}
        System.out.println("LanDiscoveryTest OK: UUID, malformed packet, duplicate, close, relocation, nonce and TLS pin");
    }
}
