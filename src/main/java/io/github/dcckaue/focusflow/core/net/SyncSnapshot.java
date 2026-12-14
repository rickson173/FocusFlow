package io.github.dcckaue.focusflow.core.net;
import io.github.dcckaue.focusflow.core.SyncEvent;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import java.security.MessageDigest;
/** Compressed current state, not a replay of the journal. */
public final class SyncSnapshot {
    public static final int MAX_RAW=32*1024*1024, MAX_PACKED=7*1024*1024, MAX_ROWS=100000;
    private SyncSnapshot(){}
    public static byte[] encode(UUID pc,long cursor,List<SyncEvent> rows)throws IOException {
        if(cursor<0||rows.size()>MAX_ROWS)throw new IOException("Limite de dados da cópia completa");
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(new OutputStream(){
            public void write(int b)throws IOException{if(raw.size()>=MAX_RAW)throw new IOException("Cópia muito grande");raw.write(b);}
            public void write(byte[] b,int off,int n)throws IOException{if(n>MAX_RAW-raw.size())throw new IOException("Cópia muito grande");raw.write(b,off,n);}
        })){out.writeInt(0x4646534e);out.writeInt(1);SyncWire.uuid(out,pc);out.writeLong(cursor);out.writeInt(rows.size());for(SyncEvent row:rows)SyncWire.event(out,row);}
        ByteArrayOutputStream packed=new ByteArrayOutputStream();try(GZIPOutputStream zip=new GZIPOutputStream(packed)){raw.writeTo(zip);}
        byte[] data=packed.toByteArray();if(data.length>MAX_PACKED)throw new IOException("Cópia compactada muito grande");
        ByteArrayOutputStream envelope=new ByteArrayOutputStream();envelope.write(digest(data));envelope.write(data);return envelope.toByteArray();
    }
    private static byte[] digest(byte[] data){try{return MessageDigest.getInstance("SHA-256").digest(data);}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}
