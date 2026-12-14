package io.github.dcckaue.focusflow.core.net;

import java.net.*;
import java.util.*;

/** QR payload version 1. Treat the complete URI as a temporary secret. */
public record PairingTicket(UUID device, String host, int port, String pin, String code, long expiresAtMillis) {
    public PairingTicket {
        Objects.requireNonNull(device); Objects.requireNonNull(host);
        String[] parts=host.split("\\.",-1);
        if(parts.length!=4)throw new IllegalArgumentException("IPv4 inválido");
        for(String p:parts)if(!p.matches("0|[1-9][0-9]{0,2}")||Integer.parseInt(p)>255)throw new IllegalArgumentException("IPv4 inválido");
        if(host.equals("0.0.0.0")||Integer.parseInt(parts[0])>=224||port<1||port>65535||expiresAtMillis<=0)throw new IllegalArgumentException("Endereço ou validade inválida");
        secret(pin); secret(code);
    }
    static String encode(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static byte[] secret(String s){if(s==null||!s.matches("[A-Za-z0-9_-]{43}"))throw new IllegalArgumentException("Chave inválida");byte[] b=Base64.getUrlDecoder().decode(s);if(b.length!=32||!encode(b).equals(s))throw new IllegalArgumentException("Chave inválida");return b;}
    public byte[] fingerprint(){return secret(pin);}
    public byte[] invitation(){return secret(code);}
    public InetSocketAddress address(){return new InetSocketAddress(host,port);}
    public String toUri(){return "focusflow://pair?v=1&device="+device+"&host="+host+"&port="+port+"&pin="+pin+"&code="+code+"&expires="+expiresAtMillis;}
    @Override public String toString(){return "PairingTicket[device="+device+", host="+host+", port="+port+"]";}
    public static PairingTicket parse(String raw){
        if(raw==null||raw.length()>512)throw new IllegalArgumentException("QR inválido");
        URI uri=URI.create(raw);if(!"focusflow".equals(uri.getScheme())||!"pair".equals(uri.getRawAuthority())||uri.getRawFragment()!=null||!"".equals(uri.getRawPath())||uri.getRawQuery()==null)throw new IllegalArgumentException("QR inválido");
        Map<String,String> m=new HashMap<>();for(String p:uri.getRawQuery().split("&",-1)){String[] kv=p.split("=",-1);if(kv.length!=2||m.putIfAbsent(kv[0],kv[1])!=null)throw new IllegalArgumentException("QR inválido");}
        if(!m.keySet().equals(Set.of("v","device","host","port","pin","code","expires"))||!"1".equals(m.get("v")))throw new IllegalArgumentException("QR incompatível");
        UUID id=UUID.fromString(m.get("device"));if(!id.toString().equals(m.get("device")))throw new IllegalArgumentException("UUID inválido");
        return new PairingTicket(id,m.get("host"),Integer.parseInt(m.get("port")),m.get("pin"),m.get("code"),Long.parseLong(m.get("expires")));
    }
}
