package io.github.dcckaue.focusflow.core.net;

import io.github.dcckaue.focusflow.core.SyncEvent;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.time.Instant;
import java.util.*;

/** Versioned, bounded, binary wire format. Never uses Java object deserialization. */
final class SyncWire {
    static final int MAGIC=0x46465359, VERSION=1, MAX_FRAME=8*1024*1024, MAX_EVENTS=500;
    static final int PING=1, PULL=2, PUSH=3, PAIR=4, OK=0, AUTH=1, INVALID=2, RETRY=3, LIMIT=4;
    static final int TOKEN_BYTES=32;
    private SyncWire(){}
    @FunctionalInterface interface Writer {void write(DataOutputStream out)throws IOException;}
    static final class TooLarge extends IOException {TooLarge(){super("Limite de mensagem excedido");}}
    static byte[] encode(Writer writer)throws IOException {
        var bytes=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(new OutputStream(){
            @Override public void write(int b)throws IOException{if(bytes.size()>=MAX_FRAME)throw new TooLarge();bytes.write(b);}
            @Override public void write(byte[] b,int off,int len)throws IOException{if(len>MAX_FRAME-bytes.size())throw new TooLarge();bytes.write(b,off,len);}
        })){writer.write(out);}
        return bytes.toByteArray();
    }
    static void send(OutputStream stream,byte[] frame)throws IOException {
        if(frame.length<1||frame.length>MAX_FRAME)throw new TooLarge();var out=new DataOutputStream(stream);out.writeInt(frame.length);out.write(frame);out.flush();
    }
    static DataInputStream receive(InputStream stream)throws IOException {
        var in=new DataInputStream(stream);int n=in.readInt();if(n<1||n>MAX_FRAME)throw new TooLarge();byte[] b=new byte[n];in.readFully(b);return new DataInputStream(new ByteArrayInputStream(b));
    }
    static void header(DataOutputStream out)throws IOException{out.writeInt(MAGIC);out.writeByte(VERSION);}
    static void header(DataInputStream in)throws IOException{if(in.readInt()!=MAGIC||in.readUnsignedByte()!=VERSION)throw new IOException("Protocolo incompatível");}
    static void end(DataInputStream in)throws IOException{if(in.read()!=-1)throw new IOException("Dados extras na mensagem");}
    static void uuid(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    static UUID uuid(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    static void optionalUuid(DataOutputStream out,UUID id)throws IOException{out.writeBoolean(id!=null);if(id!=null)uuid(out,id);}
    static UUID optionalUuid(DataInputStream in)throws IOException{return in.readBoolean()?uuid(in):null;}
    static void text(DataOutputStream out,String s)throws IOException{if(s==null){out.writeInt(-1);return;}if(s.length()>MAX_FRAME)throw new TooLarge();byte[] b=s.getBytes(StandardCharsets.UTF_8);if(b.length>MAX_FRAME)throw new TooLarge();out.writeInt(b.length);out.write(b);}
    static String text(DataInputStream in)throws IOException{int n=in.readInt();if(n==-1)return null;if(n<0||n>MAX_FRAME||n>in.available())throw new IOException("Texto inválido");byte[] b=new byte[n];in.readFully(b);return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();}
    static void event(DataOutputStream out,SyncEvent e)throws IOException{
        uuid(out,e.eventId());uuid(out,e.deviceId());out.writeLong(e.sequence());out.writeLong(e.occurredAt().getEpochSecond());out.writeInt(e.occurredAt().getNano());text(out,e.entityType());text(out,e.entityId());text(out,e.action());out.writeLong(e.baseVersion());out.writeLong(e.version());optionalUuid(out,e.parentEventId());text(out,e.beforeJson());text(out,e.afterJson());text(out,e.origin());optionalUuid(out,e.batchId());
    }
    static SyncEvent event(DataInputStream in)throws IOException{
        UUID id=uuid(in),device=uuid(in);long seq=in.readLong(),seconds=in.readLong();int nanos=in.readInt();if(nanos<0||nanos>=1_000_000_000)throw new IOException("Data inválida");
        try{return new SyncEvent(id,device,seq,Instant.ofEpochSecond(seconds,nanos),text(in),text(in),text(in),in.readLong(),in.readLong(),optionalUuid(in),text(in),text(in),text(in),optionalUuid(in));}catch(RuntimeException e){throw new IOException("Evento inválido",e);}
    }
    static void events(DataOutputStream out,List<SyncEvent> events)throws IOException{if(events.size()>MAX_EVENTS)throw new TooLarge();out.writeInt(events.size());for(var e:events)event(out,e);}
    static List<SyncEvent> events(DataInputStream in)throws IOException{int n=in.readInt();if(n<0||n>MAX_EVENTS)throw new IOException("Quantidade inválida");var result=new ArrayList<SyncEvent>(n);for(int i=0;i<n;i++)result.add(event(in));return List.copyOf(result);}
}
