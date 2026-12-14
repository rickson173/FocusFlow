package io.github.dcckaue.focusflow.core.net;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/** Local registry persists hashes, not bearer tokens. One outstanding invitation, single use. */
public final class PairingRegistry implements SyncServer.Credentials, SyncServer.Pairing {
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final long TTL_MS=120_000;
    private final Path file; private final UUID local; private final LongSupplier nano, wall;
    private Map<UUID,byte[]> devices=new HashMap<>();
    private byte[] invitationHash, sealedInvite; private UUID inviteTarget; private DirectRequest direct; private String directHost; private int directPort; private byte[] directPin; private boolean directEnabled; private long issued; private boolean enrolled;
    public PairingRegistry(Path file,UUID local)throws IOException{this(file,local,System::nanoTime,System::currentTimeMillis);}
    PairingRegistry(Path file,UUID local,LongSupplier nano,LongSupplier wall)throws IOException{
        this.file=file.toAbsolutePath();this.local=Objects.requireNonNull(local);this.nano=nano;this.wall=wall;
        if(Files.exists(file)){if(Files.size(file)>128*1024)throw new IOException("Registro de dispositivos inválido");Properties p=new Properties();try(var in=Files.newInputStream(file)){p.load(in);}try{if(!local.toString().equals(p.remove("owner")))throw new IllegalArgumentException();for(String k:p.stringPropertyNames()){UUID id=UUID.fromString(k);if(id.equals(local)||devices.size()>=100)throw new IllegalArgumentException();devices.put(id,PairingTicket.secret(p.getProperty(k)));}}catch(IllegalArgumentException e){throw new IOException("Registro de dispositivos inválido",e);}}
    }
    public synchronized PairingTicket issue(String host,int port,byte[] pin){
        if(pin.length!=32)throw new IllegalArgumentException("Impressão digital inválida");byte[] code=new byte[32];RANDOM.nextBytes(code);
        try{PairingTicket ticket=new PairingTicket(local,host,port,PairingTicket.encode(pin),PairingTicket.encode(code),wall.getAsLong()+TTL_MS);cancel();enrolled=false;invitationHash=SyncServer.tokenHash(code);issued=nano.getAsLong();return ticket;}finally{Arrays.fill(code,(byte)0);}
    }
    public synchronized String enableNearby(PairingTicket ticket)throws GeneralSecurityException{if(!pending()||!SyncServer.matchesHash(invitationHash,ticket.invitation()))throw new GeneralSecurityException("Convite não está ativo");String code=NearbyInvite.generate();sealedInvite=NearbyInvite.seal(ticket.toUri(),code);return NearbyInvite.format(code);}
    @Override public synchronized byte[] sealedInvite(){return pending()&&sealedInvite!=null?sealedInvite.clone():null;}
    public synchronized void cancel(){inviteTarget=null;if(sealedInvite!=null){Arrays.fill(sealedInvite,(byte)0);sealedInvite=null;}if(invitationHash!=null){Arrays.fill(invitationHash,(byte)0);invitationHash=null;}}
    public synchronized boolean pending(){if(invitationHash!=null&&nano.getAsLong()-issued>=TimeUnit.MILLISECONDS.toNanos(TTL_MS))cancel();return invitationHash!=null;}
    @Override public synchronized boolean accepts(UUID device,byte[] token){return SyncServer.matchesHash(devices.get(device),token);}
    @Override public synchronized boolean enroll(UUID peer,byte[] code,byte[] token)throws IOException{
        if(peer==null||peer.equals(local)||token.length!=32||!pending()||(inviteTarget!=null&&!inviteTarget.equals(peer))||!SyncServer.matchesHash(invitationHash,code)||MessageDigest.isEqual(code,token)||devices.containsKey(peer)||devices.size()>=100)return false;
        Map<UUID,byte[]> next=new HashMap<>(devices);next.put(peer,SyncServer.tokenHash(token));save(next);devices=next;enrolled=true;cancel();direct=null;return true;
    }
    public synchronized boolean enrolled(){return enrolled;}
    public synchronized Set<UUID> devices(){return Set.copyOf(devices.keySet());}
    public synchronized void revoke(UUID id)throws IOException{if(!devices.containsKey(id))return;var next=new HashMap<>(devices);next.remove(id);save(next);devices=next;}

    private static final class DirectRequest {
        final UUID peer; final byte[] commit, server; final long started; byte[] client; String code; PairingTicket ticket;
        DirectRequest(UUID peer,byte[] commit,long started){this.peer=peer;this.commit=commit.clone();this.started=started;this.server=DirectPairProof.random();}
    }
    public record DirectPrompt(UUID peer,String code){}
    public synchronized void directEndpoint(String host,int port,byte[] pin){directHost=host;directPort=port;directPin=pin.clone();}
    public synchronized void directEnabled(boolean value){directEnabled=value;if(!value)clearDirect();}
    private void clearDirect(){if(direct!=null&&direct.ticket!=null&&inviteTarget!=null&&inviteTarget.equals(direct.peer))cancel();direct=null;}
    private void expireDirect(){if(direct!=null&&nano.getAsLong()-direct.started>=TimeUnit.MILLISECONDS.toNanos(TTL_MS))clearDirect();}
    @Override public synchronized byte[] directBegin(UUID peer,byte[] commit){expireDirect();if(!directEnabled||directPin==null||peer.equals(local)||devices.containsKey(peer)||pending()||direct!=null)return null;direct=new DirectRequest(peer,commit,nano.getAsLong());return direct.server.clone();}
    @Override public synchronized boolean directReveal(UUID peer,byte[] client){expireDirect();if(direct==null||!direct.peer.equals(peer)||!MessageDigest.isEqual(direct.commit,DirectPairProof.commitment(local,peer,client)))return false;if(direct.client==null){direct.client=client.clone();direct.code=DirectPairProof.code(local,peer,directPin,client,direct.server);}return true;}
    public synchronized DirectPrompt directPrompt(){expireDirect();return direct!=null&&direct.code!=null&&direct.ticket==null?new DirectPrompt(direct.peer,direct.code):null;}
    public synchronized boolean directApprove(DirectPrompt prompt){expireDirect();if(direct==null||direct.client==null||!direct.peer.equals(prompt.peer())||!Objects.equals(direct.code,prompt.code())||direct.ticket!=null||pending())return false;direct.ticket=issue(directHost,directPort,directPin);inviteTarget=direct.peer;return true;}
    public synchronized void directReject(DirectPrompt prompt){expireDirect();if(direct!=null&&direct.peer.equals(prompt.peer())&&Objects.equals(direct.code,prompt.code()))clearDirect();}
    @Override public synchronized byte[] directPoll(UUID peer,byte[] client){expireDirect();if(direct==null||!direct.peer.equals(peer)||direct.client==null||!MessageDigest.isEqual(direct.client,client))return null;if(direct.ticket==null)return new byte[0];if(!pending()||!peer.equals(inviteTarget))return null;return direct.ticket.toUri().getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    @Override public synchronized boolean directCancel(UUID peer,byte[] client){expireDirect();if(direct==null||!direct.peer.equals(peer)||!MessageDigest.isEqual(direct.commit,DirectPairProof.commitment(local,peer,client)))return false;clearDirect();return true;}
    private void save(Map<UUID,byte[]> values)throws IOException{Properties p=new Properties();p.setProperty("owner",local.toString());values.forEach((id,hash)->p.setProperty(id.toString(),PairingTicket.encode(hash)));ByteArrayOutputStream out=new ByteArrayOutputStream();p.store(out,"FocusFlow - authorized device token hashes");atomic(file,out.toByteArray());}
    static void atomic(Path path,byte[] bytes)throws IOException{
        Path parent=path.toAbsolutePath().getParent();Files.createDirectories(parent);Path tmp;
        try{tmp=Files.createTempFile(parent,"sync-",".tmp",PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));}catch(UnsupportedOperationException e){tmp=Files.createTempFile(parent,"sync-",".tmp");}
        try{try(var channel=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){var buffer=java.nio.ByteBuffer.wrap(bytes);while(buffer.hasRemaining())channel.write(buffer);channel.force(true);}Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
    }
}
