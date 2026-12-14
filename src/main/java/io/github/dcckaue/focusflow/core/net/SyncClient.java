package io.github.dcckaue.focusflow.core.net;

import io.github.dcckaue.focusflow.core.SyncEvent;
import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.*;
import java.util.*;
import java.util.concurrent.*;

/** Reconnects for each request. Persist the pull cursor only AFTER durable local receipt. */
public final class SyncClient implements AutoCloseable {
    public record Ack(int received,int inserted){}
    public record ClockSample(long offsetMillis,long roundTripMillis){}
    public static final class RemoteError extends IOException {private final int status;RemoteError(int status){super("Servidor recusou a operação ("+status+")");this.status=status;}public boolean authenticationFailed(){return status==SyncWire.AUTH;}public boolean tooLarge(){return status==SyncWire.LIMIT;}public boolean retryable(){return status==SyncWire.RETRY;}}
    private final UUID local,remote;private final byte[] token,certificatePin;private final SSLContext tls;private final InetSocketAddress address;private boolean closed;
    private final ScheduledThreadPoolExecutor deadline=new ScheduledThreadPoolExecutor(1,r->{Thread t=new Thread(r,"FocusFlow-sync-client-deadline");t.setDaemon(true);return t;});
    public SyncClient(InetSocketAddress address,UUID local,UUID remote,byte[] token,byte[] certificateSha256)throws GeneralSecurityException{
        this.address=Objects.requireNonNull(address);this.local=Objects.requireNonNull(local);this.remote=Objects.requireNonNull(remote);if(local.equals(remote)||token.length!=32||certificateSha256.length!=32)throw new IllegalArgumentException("Credenciais inválidas");this.token=token.clone();byte[] pin=certificateSha256.clone();this.certificatePin=pin;
        tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException("Não é um servidor");}
            public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{if(chain==null||chain.length==0)throw new CertificateException("Certificado ausente");chain[0].checkValidity();try{if(!MessageDigest.isEqual(pin,MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())))throw new CertificateException("Identidade TLS não corresponde ao pareamento");}catch(NoSuchAlgorithmException e){throw new CertificateException(e);}}
        }},null);deadline.setRemoveOnCancelPolicy(true);
    }
    @FunctionalInterface private interface Reader<T>{T read(DataInputStream in)throws IOException;}
    private synchronized <T>T request(int op,SyncWire.Writer body,Reader<T> reader)throws IOException{return request(op,body,reader,null);}
    private synchronized <T>T request(int op,SyncWire.Writer body,Reader<T> reader,long[] timing)throws IOException{
        return requestWithToken(op,token,body,reader,timing);
    }
    private synchronized <T>T requestWithToken(int op,byte[] auth,SyncWire.Writer body,Reader<T> reader,long[] timing)throws IOException{
        if(closed)throw new IOException("Cliente encerrado");byte[] payload=SyncWire.encode(out->{SyncWire.header(out);out.writeByte(op);SyncWire.uuid(out,local);out.write(auth);body.write(out);});
        try(var socket=(SSLSocket)tls.getSocketFactory().createSocket()){
            var timeout=deadline.schedule(()->{try{socket.close();}catch(IOException ignored){}},20,TimeUnit.SECONDS);
            try{socket.setSoTimeout(5000);socket.connect(address,4000);var supported=Arrays.asList(socket.getSupportedProtocols());socket.setEnabledProtocols(supported.contains("TLSv1.3")?new String[]{"TLSv1.3","TLSv1.2"}:new String[]{"TLSv1.2"});socket.startHandshake();if(timing!=null){timing[0]=System.currentTimeMillis();timing[1]=System.nanoTime();}SyncWire.send(socket.getOutputStream(),payload);var in=SyncWire.receive(socket.getInputStream());if(timing!=null){timing[2]=System.currentTimeMillis();timing[3]=System.nanoTime();}SyncWire.header(in);int status=in.readUnsignedByte();if(!remote.equals(SyncWire.uuid(in)))throw new IOException("Identidade do dispositivo incorreta");if(status!=SyncWire.OK){SyncWire.end(in);throw new RemoteError(status);}T value=reader.read(in);SyncWire.end(in);return value;}finally{timeout.cancel(false);}
        }finally{Arrays.fill(payload,(byte)0);}
    }
    /** Caller generates and durably stores a fresh random 32-byte token BEFORE pairing.
     * If the response is lost, ping using that same token; never generate another on retry. */
    public void pair(PairingTicket ticket)throws IOException{
        if(!remote.equals(ticket.device())||!address.equals(ticket.address())||!MessageDigest.isEqual(certificatePin,ticket.fingerprint()))throw new IllegalArgumentException("QR não corresponde ao cliente");
        byte[] code=ticket.invitation();try{requestWithToken(SyncWire.PAIR,code,out->out.write(token),in->null,null);}finally{Arrays.fill(code,(byte)0);}
    }
    public ClockSample ping()throws IOException{long[] timing=new long[4];long[] times=request(SyncWire.PING,out->{},in->new long[]{in.readLong(),in.readLong()},timing);long wall=timing[0],finish=timing[2],elapsed=TimeUnit.NANOSECONDS.toMillis(timing[3]-timing[1]);if(Math.abs((finish-wall)-elapsed)>1000||times[1]<times[0])throw new IOException("Relógio mudou durante a medição");long offset=((times[0]-wall)+(times[1]-finish))/2;return new ClockSample(offset,Math.max(0,elapsed-(times[1]-times[0])));}
    public SyncServer.Page pull(long cursor,int limit)throws IOException{if(cursor<0||limit<1||limit>SyncWire.MAX_EVENTS)throw new IllegalArgumentException("Página inválida");return request(SyncWire.PULL,out->{out.writeLong(cursor);out.writeInt(limit);},in->{long next=in.readLong();var events=SyncWire.events(in);if(events.size()>limit||next<cursor||(events.isEmpty()?next!=cursor:next<=cursor))throw new IOException("Cursor inválido");return new SyncServer.Page(next,events);});}
    public Ack push(List<SyncEvent> batch)throws IOException{var events=List.copyOf(batch);if(events.isEmpty()||events.size()>SyncWire.MAX_EVENTS||events.stream().anyMatch(e->!local.equals(e.deviceId())))throw new IllegalArgumentException("Lote inválido");return request(SyncWire.PUSH,out->SyncWire.events(out,events),in->{int received=in.readInt(),inserted=in.readInt();if(received!=events.size()||inserted<0||inserted>received)throw new IOException("Confirmação inválida");return new Ack(received,inserted);});}
    @Override public synchronized void close(){closed=true;Arrays.fill(token,(byte)0);deadline.shutdownNow();}
}
