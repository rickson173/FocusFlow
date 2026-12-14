package io.github.dcckaue.focusflow.core.net;

import io.github.dcckaue.focusflow.core.SyncEvent;
import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/** Explicitly started TLS endpoint. Receiving means durable staging, NOT applying. */
public final class SyncServer implements AutoCloseable {
    public record Page(long cursor,List<SyncEvent> events){public Page{events=List.copyOf(events);}}
    public static final class PageTooLarge extends IOException {public PageTooLarge(){super("Evento excede o limite de transporte");}}
    public interface Store {Page pull(long cursor,int limit)throws IOException;int stage(List<SyncEvent> events)throws IOException;default Page awaitPage(long cursor,int limit)throws IOException{return pull(cursor,limit);}default byte[] snapshot(UUID peer)throws IOException{throw new IOException("Cópia indisponível");} default int verify(UUID peer,long cursor,boolean clear,byte[] digest)throws IOException{return 0;}}
    @FunctionalInterface public interface Credentials {boolean accepts(UUID device,byte[] token);}
    @FunctionalInterface public interface Pairing {boolean enroll(UUID device,byte[] invitation,byte[] token)throws IOException; default byte[] sealedInvite(){return null;} default byte[] directBegin(UUID peer,byte[] commitment){return null;} default boolean directReveal(UUID peer,byte[] client){return false;} default byte[] directPoll(UUID peer,byte[] client){return null;} default boolean directCancel(UUID peer,byte[] client){return false;}}
    private final UUID device;private final Store store;private final Credentials credentials;private final Pairing pairing;
    private final SSLServerSocket listener;
    private final Set<SSLSocket> connections=ConcurrentHashMap.newKeySet();
    private final ExecutorService workers=new ThreadPoolExecutor(40,40,0,TimeUnit.SECONDS,new SynchronousQueue<>(),r->daemon(r,"FocusFlow-sync-worker"));
    private final ScheduledThreadPoolExecutor deadlines=new ScheduledThreadPoolExecutor(1,r->daemon(r,"FocusFlow-sync-deadline"));
    private final Thread acceptor;private volatile boolean closed;
    private static Thread daemon(Runnable r,String name){Thread t=new Thread(r,name);t.setDaemon(true);return t;}
    /** Pairing supplies an SSLContext with a private server key and an authorized device registry. */
    public SyncServer(SSLContext tls,InetSocketAddress address,UUID device,Store store,Credentials credentials)throws IOException{
        this(tls,address,device,store,credentials,null);
    }
    public SyncServer(SSLContext tls,InetSocketAddress address,UUID device,Store store,Credentials credentials,Pairing pairing)throws IOException{
        this.pairing=pairing;this.device=Objects.requireNonNull(device);this.store=Objects.requireNonNull(store);this.credentials=Objects.requireNonNull(credentials);Objects.requireNonNull(address);if(address.isUnresolved())throw new IOException("Endereço inválido");
        deadlines.setRemoveOnCancelPolicy(true);listener=(SSLServerSocket)tls.getServerSocketFactory().createServerSocket();
        try{listener.setEnabledProtocols(new String[]{"TLSv1.3","TLSv1.2"});listener.bind(address,8);}catch(IOException|RuntimeException e){closeSocket(listener);workers.shutdownNow();deadlines.shutdownNow();throw e;}
        acceptor=daemon(this::acceptLoop,"FocusFlow-sync-listener");acceptor.start();
    }
    public int port(){return listener.getLocalPort();}
    private void acceptLoop(){while(!closed){try{SSLSocket socket=(SSLSocket)listener.accept();connections.add(socket);if(closed){release(socket);break;}try{workers.execute(()->handle(socket));}catch(RejectedExecutionException e){release(socket);}}catch(IOException e){if(!closed)close();break;}}}
    private void handle(SSLSocket socket){ScheduledFuture<?> deadline=null;
        try{socket.setTcpNoDelay(true);deadline=deadlines.schedule(()->closeSocket(socket),10,TimeUnit.SECONDS);socket.setSoTimeout(5000);socket.startHandshake();deadline.cancel(false);deadline=null;while(!closed){deadline=deadlines.schedule(()->closeSocket(socket),30,TimeUnit.SECONDS);var in=SyncWire.receive(socket.getInputStream());long received=System.currentTimeMillis();SyncWire.header(in);int op=in.readUnsignedByte();UUID peer=SyncWire.uuid(in);byte[] token=new byte[SyncWire.TOKEN_BYTES];in.readFully(token);
            if(op>=6&&op<=9){
                try{SyncWire.end(in);byte[] data=null;if(pairing!=null&&!peer.equals(device)){switch(op){case 6:data=pairing.directBegin(peer,token);break;case 7:if(pairing.directReveal(peer,token))data=new byte[0];break;case 8:data=pairing.directPoll(peer,token);break;case 9:if(pairing.directCancel(peer,token))data=new byte[0];break;default:break;}}final byte[] result=data;reply(socket,result==null?SyncWire.AUTH:SyncWire.OK,out->{if(result!=null){out.writeInt(result.length);out.write(result);}});}finally{Arrays.fill(token,(byte)0);}return;
            }
            if(op==5){
                try{SyncWire.end(in);byte[] sealed=pairing==null?null:pairing.sealedInvite();if(sealed==null)reply(socket,SyncWire.AUTH,out->{});else reply(socket,SyncWire.OK,out->{out.writeInt(sealed.length);out.write(sealed);});}finally{Arrays.fill(token,(byte)0);}return;
            }
            if(op==SyncWire.PAIR){
                byte[] proposed=new byte[SyncWire.TOKEN_BYTES];
                try{in.readFully(proposed);SyncWire.end(in);boolean ok=pairing!=null&&!peer.equals(device)&&pairing.enroll(peer,token,proposed);reply(socket,ok?SyncWire.OK:SyncWire.AUTH,out->{});}
                catch(IOException e){reply(socket,SyncWire.RETRY,out->{});}finally{Arrays.fill(token,(byte)0);Arrays.fill(proposed,(byte)0);}return;
            }
            boolean allowed;try{allowed=!peer.equals(device)&&credentials.accepts(peer,token);}finally{Arrays.fill(token,(byte)0);}if(!allowed){reply(socket,SyncWire.AUTH,out->{});return;}
            socket.setSoTimeout(12000);try{switch(op){
                case SyncWire.PING -> {SyncWire.end(in);reply(socket,SyncWire.OK,out->{out.writeLong(received);out.writeLong(System.currentTimeMillis());});}
                case SyncWire.PULL, 11 -> {long cursor=in.readLong();int limit=in.readInt();SyncWire.end(in);if(cursor<0||limit<1||limit>SyncWire.MAX_EVENTS)throw new IllegalArgumentException();Page page=op==11?store.awaitPage(cursor,limit):store.pull(cursor,limit);if(page.events().size()>limit||page.cursor()<cursor||(page.events().isEmpty()?page.cursor()!=cursor:page.cursor()<=cursor))throw new IOException("Página inválida");reply(socket,SyncWire.OK,out->{out.writeLong(page.cursor());SyncWire.events(out,page.events());});}
                case 12 -> {long cursor=in.readLong();boolean clear=in.readBoolean();byte[] digest=new byte[32];in.readFully(digest);SyncWire.end(in);if(cursor<0)throw new IllegalArgumentException();int state=store.verify(peer,cursor,clear,digest);if(state<0||state>2)throw new IOException("Verificação inválida");reply(socket,SyncWire.OK,out->out.writeByte(state));}
                case 10 -> {SyncWire.end(in);byte[] file=store.snapshot(peer);if(file.length>SyncSnapshot.MAX_PACKED+32)throw new PageTooLarge();reply(socket,SyncWire.OK,out->{out.writeInt(file.length);out.write(file);});}
                case SyncWire.PUSH -> {var events=SyncWire.events(in);SyncWire.end(in);if(events.isEmpty()||events.stream().anyMatch(e->!peer.equals(e.deviceId())))throw new IllegalArgumentException();int inserted=store.stage(events);if(inserted<0||inserted>events.size())throw new IOException("Confirmação inválida");reply(socket,SyncWire.OK,out->{out.writeInt(events.size());out.writeInt(inserted);});}
                default -> reply(socket,SyncWire.INVALID,out->{});
            }}catch(SyncWire.TooLarge|PageTooLarge e){reply(socket,SyncWire.LIMIT,out->{});}catch(IllegalArgumentException e){reply(socket,SyncWire.INVALID,out->{});}catch(IOException e){reply(socket,SyncWire.RETRY,out->{});}finally{deadline.cancel(false);deadline=null;}
            }
        }catch(IOException|RuntimeException ignored){/* No credentials or payload in logs. Client retries unconfirmed requests. */}finally{if(deadline!=null)deadline.cancel(false);release(socket);}
    }
    private void reply(SSLSocket socket,int status,SyncWire.Writer body)throws IOException{byte[] response=SyncWire.encode(out->{SyncWire.header(out);out.writeByte(status);SyncWire.uuid(out,device);body.write(out);});SyncWire.send(socket.getOutputStream(),response);}
    public static byte[] tokenHash(byte[] token){if(token.length!=SyncWire.TOKEN_BYTES)throw new IllegalArgumentException("Token deve ter 32 bytes");try{return MessageDigest.getInstance("SHA-256").digest(token);}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    public static boolean matchesHash(byte[] expected,byte[] token){return expected!=null&&expected.length==32&&token.length==32&&MessageDigest.isEqual(expected,tokenHash(token));}
    private void release(SSLSocket socket){connections.remove(socket);closeSocket(socket);}
    private static void closeSocket(java.io.Closeable s){try{s.close();}catch(IOException ignored){}}
    @Override public synchronized void close(){if(closed)return;closed=true;closeSocket(listener);for(var s:connections)closeSocket(s);workers.shutdownNow();deadlines.shutdownNow();}
}
