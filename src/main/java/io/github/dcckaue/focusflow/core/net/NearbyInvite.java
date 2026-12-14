package io.github.dcckaue.focusflow.core.net;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;

/** A high entropy, out-of-band code seals the invitation. The code never travels over the network. */
public final class NearbyInvite {
    private static final String ALPHABET="23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM=new SecureRandom();
    private NearbyInvite(){}
    public static String generate(){StringBuilder b=new StringBuilder();for(int i=0;i<20;i++)b.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));return b.toString();}
    public static String format(String code){return code.replaceAll("(.{4})(?!$)","$1 ");}
    private static SecretKeySpec key(String code)throws GeneralSecurityException{
        String c=code.replace(" ","").replace("-","").toUpperCase(Locale.ROOT);
        if(c.length()!=20||!c.chars().allMatch(x->ALPHABET.indexOf(x)>=0))throw new GeneralSecurityException("Código inválido");
        return new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(("FocusFlow-nearby-invite-v1:"+c).getBytes(StandardCharsets.UTF_8)),"AES");
    }
    public static byte[] seal(String ticket,String code)throws GeneralSecurityException{
        byte[] iv=new byte[12];RANDOM.nextBytes(iv);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(code),new GCMParameterSpec(128,iv));byte[] encrypted=c.doFinal(ticket.getBytes(StandardCharsets.UTF_8));byte[] out=Arrays.copyOf(iv,iv.length+encrypted.length);System.arraycopy(encrypted,0,out,iv.length,encrypted.length);return out;
    }
    public static String open(byte[] sealed,String code)throws GeneralSecurityException{
        if(sealed==null||sealed.length<29||sealed.length>1024)throw new GeneralSecurityException("Convite inválido");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(code),new GCMParameterSpec(128,Arrays.copyOf(sealed,12)));return new String(c.doFinal(sealed,12,sealed.length-12),StandardCharsets.UTF_8);
    }
}
