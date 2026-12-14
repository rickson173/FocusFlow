package io.github.dcckaue.focusflow.core.net;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;

/** Opt-in LAN presence. Names and addresses are unverified hints; never carry invitations or credentials. */
public final class NearbyDevices {
    public static final int PORT=43989, PC=1, MOBILE=2;
    private static final int MAGIC=0x46464e42, VERSION=1, MAX=192;
    private NearbyDevices(){}
    public interface RequestListener {void request(UUID pc,InetAddress address);}
    public static void request(Peer peer,UUID pc)throws IOException{request(peer,pc,null);}
    public static void request(Peer peer,UUID pc,InetAddress source)throws IOException{if(!local(peer.address))throw new IOException("Endereço inválido");ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream o=new DataOutputStream(bytes);o.writeInt(MAGIC);o.writeByte(VERSION);o.writeByte(3);o.writeLong(pc.getMostSignificantBits());o.writeLong(pc.getLeastSignificantBits());o.writeLong(peer.id.getMostSignificantBits());o.writeLong(peer.id.getLeastSignificantBits());byte[] b=bytes.toByteArray();try(DatagramSocket s=new DatagramSocket(new InetSocketAddress(source,0))){s.send(new DatagramPacket(b,b.length,peer.address,PORT));}}

    public static final class Peer {
        public final UUID id;public final String name;public final InetAddress address;
        Peer(UUID id,String name,InetAddress address){this.id=id;this.name=name;this.address=address;}
    }
    private static boolean role(int role){return role==PC||role==MOBILE;}
    private static boolean local(InetAddress a){return a instanceof Inet4Address&&(a.isSiteLocalAddress()||a.isLoopbackAddress());}
    private static byte[] packet(int kind,int role,long nonce,UUID id,String name)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();DataOutputStream o=new DataOutputStream(bytes);o.writeInt(MAGIC);o.writeByte(VERSION);o.writeByte(kind);o.writeByte(role);o.writeLong(nonce);
        if(kind==2){o.writeLong(id.getMostSignificantBits());o.writeLong(id.getLeastSignificantBits());byte[] n=name.getBytes(StandardCharsets.UTF_8);if(n.length>128)throw new IOException("Nome longo");o.writeByte(n.length);o.write(n);}return bytes.toByteArray();
    }
    private static String clean(String name){String s=name==null?"FocusFlow":name.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();if(s.isEmpty())s="FocusFlow";while(s.getBytes(StandardCharsets.UTF_8).length>128)s=s.substring(0,s.offsetByCodePoints(s.length(),-1));return s;}
    public static final class Responder implements AutoCloseable {
        private final DatagramSocket socket;private final Thread worker;private final UUID id;private final String name;private final int role;private final RequestListener requests;
        public Responder(UUID id,String name,int role)throws IOException{this(id,name,role,PORT);}
        public Responder(UUID id,String name,int role,int port)throws IOException{this(id,name,role,port,null);}
        public Responder(UUID id,String name,int role,RequestListener requests)throws IOException{this(id,name,role,PORT,requests);}
        public Responder(UUID id,String name,int role,int port,RequestListener requests)throws IOException{this.requests=requests;
            if(!role(role))throw new IllegalArgumentException();this.id=Objects.requireNonNull(id);this.name=clean(name);this.role=role;
            socket=new DatagramSocket(null);try{socket.bind(new InetSocketAddress("0.0.0.0",port));}catch(IOException|RuntimeException e){socket.close();throw e;}
            worker=new Thread(this::listen,"FocusFlow-nearby");worker.setDaemon(true);worker.start();
        }
        public int port(){return socket.getLocalPort();}
        private void listen(){byte[] b=new byte[MAX+1];DatagramPacket p=new DatagramPacket(b,b.length);long window=System.nanoTime();int replies=0;long lastRequest=0;
            while(!socket.isClosed())try{p.setLength(b.length);socket.receive(p);if(!local(p.getAddress()))continue;if(p.getLength()==38&&role==MOBILE&&requests!=null){DataInputStream r=new DataInputStream(new ByteArrayInputStream(b,0,38));if(r.readInt()==MAGIC&&r.readUnsignedByte()==VERSION&&r.readUnsignedByte()==3){UUID pc=new UUID(r.readLong(),r.readLong()),target=new UUID(r.readLong(),r.readLong());if(target.equals(id)&&!pc.equals(id)&&(lastRequest==0||System.nanoTime()-lastRequest>=2_000_000_000L)){lastRequest=System.nanoTime();requests.request(pc,p.getAddress());}}continue;}if(p.getLength()!=15)continue;DataInputStream i=new DataInputStream(new ByteArrayInputStream(b,0,p.getLength()));if(i.readInt()!=MAGIC||i.readUnsignedByte()!=VERSION||i.readUnsignedByte()!=1||i.readUnsignedByte()!=role)continue;long nonce=i.readLong();long now=System.nanoTime();if(now-window>=1_000_000_000L){window=now;replies=0;}if(replies>=32)continue;byte[] answer=packet(2,role,nonce,id,name);socket.send(new DatagramPacket(answer,answer.length,p.getAddress(),p.getPort()));replies++;}catch(IOException ignored){} }
        public void close(){socket.close();}
    }
    public static List<Peer> scan(int role)throws IOException{
        Set<InetAddress> destinations=new LinkedHashSet<>();for(NetworkInterface nic:Collections.list(NetworkInterface.getNetworkInterfaces()))if(nic.isUp()&&!nic.isLoopback())for(InterfaceAddress a:nic.getInterfaceAddresses())if(a.getBroadcast() instanceof Inet4Address&&local(a.getAddress()))destinations.add(a.getBroadcast());
        return scan(role,destinations,PORT,1500);
    }
    public static List<Peer> scan(int role,Collection<InetAddress> destinations,int port,int millis)throws IOException{
        if(!role(role)||millis<100||millis>5000)throw new IllegalArgumentException();long nonce=new SecureRandom().nextLong();byte[] query=packet(1,role,nonce,null,null);Map<UUID,Peer> peers=new LinkedHashMap<>();
        try(DatagramSocket s=new DatagramSocket(new InetSocketAddress("0.0.0.0",0))){s.setBroadcast(true);int sent=0;for(InetAddress a:destinations)if(a instanceof Inet4Address){try{s.send(new DatagramPacket(query,query.length,a,port));sent++;}catch(IOException ignored){}}if(sent==0)return new ArrayList<>();
            long deadline=System.nanoTime()+millis*1_000_000L;byte[] b=new byte[MAX+1];DatagramPacket p=new DatagramPacket(b,b.length);
            while(peers.size()<64){long left=deadline-System.nanoTime();if(left<=0)break;s.setSoTimeout((int)Math.max(1,left/1_000_000L));try{p.setLength(b.length);s.receive(p);}catch(SocketTimeoutException e){break;}if(p.getPort()!=port||!local(p.getAddress())||p.getLength()<32||p.getLength()>MAX)continue;
                try{DataInputStream i=new DataInputStream(new ByteArrayInputStream(b,0,p.getLength()));if(i.readInt()!=MAGIC||i.readUnsignedByte()!=VERSION||i.readUnsignedByte()!=2||i.readUnsignedByte()!=role||i.readLong()!=nonce)continue;UUID id=new UUID(i.readLong(),i.readLong());int n=i.readUnsignedByte();if(n<1||n>128||n!=i.available())continue;byte[] name=new byte[n];i.readFully(name);peers.putIfAbsent(id,new Peer(id,clean(new String(name,StandardCharsets.UTF_8)),p.getAddress()));}catch(IOException|RuntimeException ignored){}
            }
        }return new ArrayList<>(peers.values());
    }
}
