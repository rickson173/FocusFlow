package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.net.*;
import java.net.*;
import java.nio.file.Path;
import java.util.*;

/** Explicitly opened pairing session. Normal event transfer stays disabled in Update 081. */
final class DesktopPairing implements AutoCloseable {
    private final DesktopSyncTransport transport;private final io.github.dcckaue.focusflow.core.net.PairingRegistry registry;private final PairingTicket ticket;
    DesktopPairing(DesktopSyncTransport transport,Path data,Inet4Address host)throws Exception{
        this.transport=transport;UUID id=LocalData.deviceId();Path dir=data.resolve("sync-security");
        var identity=PairingIdentity.open(dir.resolve("identity-"+id+".p12"),id);
        registry=openRegistry(data);
        int port=transport.start(identity.context(),new InetSocketAddress(host,0),registry,false,registry);
        try{ticket=registry.issue(host.getHostAddress(),port,identity.fingerprint());}catch(RuntimeException e){transport.close();throw e;}
    }
    PairingTicket ticket(){return ticket;}
    boolean pending(){return registry.pending();}
    boolean enrolled(){return registry.enrolled();}
    @Override public void close(){registry.cancel();transport.close();}
    static io.github.dcckaue.focusflow.core.net.PairingRegistry openRegistry(Path data)throws java.io.IOException{
        UUID id=LocalData.deviceId();return new io.github.dcckaue.focusflow.core.net.PairingRegistry(data.resolve("sync-security").resolve("devices-"+id+".properties"),id);
    }
    static List<Inet4Address> addresses()throws SocketException{
        List<Inet4Address> result=new ArrayList<>();for(var nic:Collections.list(NetworkInterface.getNetworkInterfaces()))if(nic.isUp()&&!nic.isLoopback())for(var addr:Collections.list(nic.getInetAddresses()))if(addr instanceof Inet4Address ip&&!ip.isLoopbackAddress()&&!ip.isLinkLocalAddress()&&ip.isSiteLocalAddress())result.add(ip);return result;
    }
}
