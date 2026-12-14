package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.net.PairingIdentity;
import java.io.IOException;
import java.net.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Explicit, session-only LAN opt-in. No network thread mutates active records. */
final class DesktopSyncCenter implements AutoCloseable {
    private final DesktopSyncTransport transport;
    private final Map<UUID,Instant> activity=new ConcurrentHashMap<>();
    private InetSocketAddress endpoint;
    private byte[] fingerprint;
    private io.github.dcckaue.focusflow.core.net.PairingRegistry registry;
    DesktopSyncCenter(DesktopSyncTransport transport){this.transport=transport;}
    boolean running(){return endpoint!=null;}
    boolean discovering(){return transport.discovering();}
    InetSocketAddress endpoint(){return endpoint;}
    Set<UUID> devices()throws IOException{return running()?registry.devices():DesktopPairing.openRegistry(AppSettings.directory()).devices();}
    Instant lastSeen(UUID id){return activity.get(id);}
    void start(Inet4Address host)throws Exception{
        if(running())throw new IOException("Rede já habilitada");
        if(!DesktopPairing.addresses().contains(host))throw new IOException("Selecione um endereço IPv4 privado ativo");
        Path data=AppSettings.directory();UUID id=LocalData.deviceId();
        var next=DesktopPairing.openRegistry(data);
        var identity=PairingIdentity.open(data.resolve("sync-security").resolve("identity-"+id+".p12"),id);
        int port=transport.start(identity.context(),new InetSocketAddress(host,43988),(peer,token)->{
            boolean ok=next.accepts(peer,token);if(ok)activity.put(peer,Instant.now());return ok;
        },true,next,true);
        fingerprint=identity.fingerprint();registry=next;endpoint=new InetSocketAddress(host,port);registry.directEndpoint(host.getHostAddress(),port,fingerprint);
    }
    io.github.dcckaue.focusflow.core.net.PairingTicket issuePairing(){if(!running())throw new IllegalStateException("Rede desativada");return registry.issue(endpoint.getAddress().getHostAddress(),endpoint.getPort(),fingerprint);}
    void directEnabled(boolean value){if(registry!=null)registry.directEnabled(value);}
    io.github.dcckaue.focusflow.core.net.PairingRegistry.DirectPrompt directPrompt(){return registry==null?null:registry.directPrompt();}
    boolean approveDirect(io.github.dcckaue.focusflow.core.net.PairingRegistry.DirectPrompt p){return registry!=null&&registry.directApprove(p);}
    void rejectDirect(io.github.dcckaue.focusflow.core.net.PairingRegistry.DirectPrompt p){if(registry!=null)registry.directReject(p);}
    String enableNearbyPairing(io.github.dcckaue.focusflow.core.net.PairingTicket ticket)throws java.security.GeneralSecurityException{return registry.enableNearby(ticket);}
    boolean pairingPending(){return registry!=null&&registry.pending();}
    boolean pairingEnrolled(){return registry!=null&&registry.enrolled();}
    void cancelPairing(){if(registry!=null)registry.cancel();}
    void revoke(UUID id)throws IOException{
        // Stop existing connections first. Reload the file; do not keep two mutable registries.
        close();DesktopPairing.openRegistry(AppSettings.directory()).revoke(id);activity.remove(id);
    }
    @Override public void close(){directEnabled(false);cancelPairing();transport.close();endpoint=null;registry=null;fingerprint=null;activity.clear();}
}
