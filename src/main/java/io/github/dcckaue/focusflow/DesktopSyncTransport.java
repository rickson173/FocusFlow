package io.github.dcckaue.focusflow;

import io.github.dcckaue.focusflow.core.net.SyncServer;
import io.github.dcckaue.focusflow.core.net.LanDiscovery;
import io.github.dcckaue.focusflow.core.SyncEvent;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;

/** Lifecycle adapter. Explicit opt-in only; never applies remote events on network threads. */
final class DesktopSyncTransport implements AutoCloseable {
    private SyncServer server;
    private record PeerCheck(long revision,int state,long checkedAt){}
    private final java.util.concurrent.ConcurrentHashMap<java.util.UUID,PeerCheck> checks=new java.util.concurrent.ConcurrentHashMap<>();
    int verification(java.util.UUID peer){var c=checks.get(peer);return c!=null&&c.revision()==LocalData.SYNC_CHANGES.revision()&&System.nanoTime()-c.checkedAt()<10_000_000_000L?c.state():0;}

    private final java.util.concurrent.atomic.AtomicBoolean incoming=new java.util.concurrent.atomic.AtomicBoolean();
    boolean consumeIncoming(){return incoming.getAndSet(false);}
    private LanDiscovery.Responder discovery;
    synchronized boolean discovering(){return discovery!=null;}
    synchronized int start(SSLContext tls,InetSocketAddress bind,SyncServer.Credentials credentials)throws IOException{
        return start(tls,bind,credentials,false);
    }
    /** Discovery remains off until the user explicitly enables networking. */
    synchronized int start(SSLContext tls,InetSocketAddress bind,SyncServer.Credentials credentials,boolean advertise)throws IOException{
        return start(tls,bind,credentials,advertise,null);
    }
    synchronized int start(SSLContext tls,InetSocketAddress bind,SyncServer.Credentials credentials,boolean advertise,SyncServer.Pairing pairing)throws IOException{
        return start(tls,bind,credentials,advertise,pairing,pairing==null);
    }
    synchronized int start(SSLContext tls,InetSocketAddress bind,SyncServer.Credentials credentials,boolean advertise,SyncServer.Pairing pairing,boolean dataEnabled)throws IOException{
        if(server!=null)throw new IOException("Servidor já iniciado");
        server=new SyncServer(tls,bind,LocalData.deviceId(),new SyncServer.Store(){
            public SyncServer.Page pull(long cursor,int limit)throws IOException{if(!dataEnabled)throw new IOException("Sincronização ainda desativada");var page=LocalData.transportPage(cursor,limit);return new SyncServer.Page(page.cursor(),page.events());}
            public SyncServer.Page awaitPage(long cursor,int limit)throws IOException{
                long revision=LocalData.SYNC_CHANGES.revision();SyncServer.Page page=pull(cursor,limit);
                if(!page.events().isEmpty())return page;
                LocalData.SYNC_CHANGES.await(revision,650);return LocalData.SYNC_CHANGES.revision()==revision?page:pull(cursor,limit);
            }
            public int verify(java.util.UUID peer,long cursor,boolean clear,byte[] hash)throws IOException{if(!dataEnabled)throw new IOException("Sincronização ainda desativada");var state=LocalData.verifySync(peer,cursor,clear,hash);checks.put(peer,new PeerCheck(state.revision(),state.state(),System.nanoTime()));return state.state();}
            public byte[] snapshot(java.util.UUID peer)throws IOException{if(!dataEnabled)throw new IOException("Sincronização ainda desativada");return LocalData.fullSnapshot(peer);}
            public int stage(List<SyncEvent> events)throws IOException{if(!dataEnabled)throw new IOException("Sincronização ainda desativada");int n=LocalData.receiveEvents(events);if(n>0)incoming.set(true);return n;}
        },credentials,pairing);
        try { if(advertise) discovery=new LanDiscovery.Responder(LocalData.deviceId(),server.port(),bind.getAddress()); }
        catch(IOException e){ if(!advertise){close();throw e;} /* Direct authenticated TCP remains available. */ }
        catch(RuntimeException e){close();throw e;}
        return server.port();
    }
    @Override public synchronized void close(){checks.clear();if(discovery!=null){discovery.close();discovery=null;}if(server!=null){server.close();server=null;}}
}
