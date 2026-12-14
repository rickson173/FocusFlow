package io.github.dcckaue.focusflow.core.net;

import java.io.*;
import java.math.BigInteger;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.time.*;
import java.util.*;
import javax.net.ssl.*;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.*;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** Desktop identity; local OS account protects the PKCS12 file. Never sent to clients. */
public final class PairingIdentity {
    private final SSLContext context;private final byte[] pin;
    private PairingIdentity(SSLContext context,byte[] pin){this.context=context;this.pin=pin;}
    public SSLContext context(){return context;}
    public byte[] fingerprint(){return pin.clone();}
    public static PairingIdentity open(Path file,UUID device)throws Exception{
        // The PKCS12 password is not an independent security boundary; rely on user directory ACLs.
        char[] password=new char[0];String alias=device.toString();KeyStore ks=KeyStore.getInstance("PKCS12");
        if(Files.exists(file)){if(Files.size(file)>64*1024)throw new IOException("Identidade TLS inválida");try(var in=Files.newInputStream(file)){ks.load(in,password);}}
        else{
            ks.load(null,password);KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(2048);KeyPair pair=generator.generateKeyPair();
            X500Name name=new X500Name("CN=FocusFlow-"+device);Instant now=Instant.now();
            var builder=new JcaX509v3CertificateBuilder(name,new BigInteger(159,new SecureRandom()).add(BigInteger.ONE),Date.from(now.minus(Duration.ofDays(1))),Date.from(now.plus(Duration.ofDays(3650))),name,pair.getPublic());
            var signer=new JcaContentSignerBuilder("SHA256withRSA").build(pair.getPrivate());X509Certificate cert=new JcaX509CertificateConverter().getCertificate(builder.build(signer));cert.verify(pair.getPublic());
            ks.setKeyEntry(alias,pair.getPrivate(),password,new java.security.cert.Certificate[]{cert});ByteArrayOutputStream out=new ByteArrayOutputStream();ks.store(out,password);PairingRegistry.atomic(file,out.toByteArray());
        }
        if(!ks.isKeyEntry(alias)||ks.size()!=1)throw new IOException("Identidade TLS não pertence a este dispositivo");X509Certificate cert=(X509Certificate)ks.getCertificate(alias);cert.checkValidity();cert.verify(cert.getPublicKey());
        KeyManagerFactory km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(ks,password);SSLContext tls=SSLContext.getInstance("TLS");tls.init(km.getKeyManagers(),null,null);return new PairingIdentity(tls,MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
    }
}
