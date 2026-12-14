package io.github.dcckaue.focusflow.core.net;
import java.security.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class DirectPairProof {
    private DirectPairProof(){}
    public static byte[] random(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);return b;}
    private static byte[] hash(String domain,byte[]... fields){try{MessageDigest d=MessageDigest.getInstance("SHA-256");d.update(domain.getBytes(StandardCharsets.US_ASCII));for(byte[] f:fields)d.update(f);return d.digest();}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    private static byte[] id(UUID id){return ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();}
    public static byte[] commitment(UUID pc,UUID phone,byte[] client){return hash("FF-direct-commit-v1",id(pc),id(phone),client);}
    public static String code(UUID pc,UUID phone,byte[] pin,byte[] client,byte[] server){byte[] h=hash("FF-direct-sas-v1",id(pc),id(phone),pin,client,server);return String.format(Locale.ROOT,"%08d",Integer.toUnsignedLong(ByteBuffer.wrap(h).getInt())%100000000L);}
}
