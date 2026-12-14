package io.github.dcckaue.focusflow.core.net;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;

/** SHA-256 of ordered authoritative heads, including deletions and ancestry. */
public final class SyncDigest {
    public static final String TYPES="('TASK','GOAL','SESSION','FOCUS')";
    private final MessageDigest digest;
    private final DataOutputStream out;
    public SyncDigest() {
        try{digest=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        out=new DataOutputStream(new DigestOutputStream(new OutputStream(){public void write(int b){} public void write(byte[] b,int off,int len){}},digest));
        try{out.writeInt(0x46464431);}catch(IOException e){throw new IllegalStateException(e);}
    }
    private void field(String value)throws IOException {if(value==null){out.writeInt(-1);return;}byte[] b=value.getBytes(StandardCharsets.UTF_8);out.writeInt(b.length);out.write(b);}
    public void head(String type,String id,long version,String event,String payload){try{field(type);field(id);out.writeLong(version);field(event);field(payload);}catch(IOException e){throw new IllegalStateException(e);}}
    public byte[] finish(){return digest.digest();}
    public static int compare(long localCursor,long remoteCursor,boolean localClear,boolean remoteClear,byte[] local,byte[] remote){if(localCursor!=remoteCursor||!localClear||!remoteClear)return 0;return MessageDigest.isEqual(local,remote)?1:2;}
}
