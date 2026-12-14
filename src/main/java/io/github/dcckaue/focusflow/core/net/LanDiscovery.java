package io.github.dcckaue.focusflow.core.net;

import java.io.IOException;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Targeted IPv4 LAN discovery. Advertisements are hints, never proof of identity. */
public final class LanDiscovery {
    public static final int PORT = 43987;
    private static final int MAGIC = 0x46464453, VERSION = 1, QUERY = 1, REPLY = 2;
    private static final int SIZE = 40, MAX_CANDIDATES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();
    private LanDiscovery() {}

    private record Message(int kind, UUID target, long nonceA, long nonceB, int port) {}
    private static byte[] encode(Message m) {
        return ByteBuffer.allocate(SIZE).putInt(MAGIC).put((byte)VERSION).put((byte)m.kind())
                .putLong(m.target().getMostSignificantBits()).putLong(m.target().getLeastSignificantBits())
                .putLong(m.nonceA()).putLong(m.nonceB()).putShort((short)m.port()).array();
    }
    private static Message decode(DatagramPacket p) {
        if (p.getLength() != SIZE) return null;
        ByteBuffer b = ByteBuffer.wrap(p.getData(), p.getOffset(), SIZE);
        if (b.getInt() != MAGIC || Byte.toUnsignedInt(b.get()) != VERSION) return null;
        int kind = Byte.toUnsignedInt(b.get());
        UUID target = new UUID(b.getLong(), b.getLong());
        long a = b.getLong(), c = b.getLong(); int port = Short.toUnsignedInt(b.getShort());
        if (!(kind == QUERY && port == 0 || kind == REPLY && port > 0)) return null;
        return new Message(kind, target, a, c, port);
    }

    /** Start only alongside an explicitly enabled, live TLS listener. No credentials in UDP. */
    public static final class Responder implements AutoCloseable {
        private final DatagramSocket socket;
        private final Thread worker;
        private final UUID device;
        private final int tlsPort;
        private final InetAddress tlsBind;
        private volatile boolean closed;
        public Responder(UUID device, int tlsPort, InetAddress tlsBind) throws IOException {
            this(device, tlsPort, tlsBind, new InetSocketAddress("0.0.0.0", PORT));
        }
        // Allows unprivileged ephemeral-port integration tests and explicit deployment configuration.
        public Responder(UUID device, int tlsPort, InetAddress tlsBind, InetSocketAddress udpBind) throws IOException {
            this.device = Objects.requireNonNull(device);
            this.tlsBind = Objects.requireNonNull(tlsBind);
            if (tlsPort < 1 || tlsPort > 65535 || udpBind.isUnresolved() || !(udpBind.getAddress() instanceof Inet4Address)) throw new IllegalArgumentException("Endereço/porta inválidos");
            if (!(tlsBind instanceof Inet4Address) && !tlsBind.isAnyLocalAddress()) throw new IllegalArgumentException("Descoberta requer TLS IPv4 ou dual stack");
            this.tlsPort = tlsPort;
            socket = new DatagramSocket(null);
            try { socket.bind(udpBind); } catch (IOException | RuntimeException e) { socket.close(); throw e; }
            worker = new Thread(this::listen, "FocusFlow-LAN-discovery"); worker.setDaemon(true); worker.start();
        }
        public int port() { return socket.getLocalPort(); }
        private void listen() {
            byte[] bytes = new byte[SIZE + 1];
            DatagramPacket packet = new DatagramPacket(bytes, bytes.length);
            long window = System.nanoTime(); int replies = 0;
            while (!closed) {
                try {
                    packet.setLength(bytes.length); socket.receive(packet);
                    Message q = decode(packet);
                    if (q == null || q.kind() != QUERY || !device.equals(q.target())) continue;
                    if (!(packet.getAddress() instanceof Inet4Address source) || !isLocalPeer(source, tlsBind)) continue;
                    long now = System.nanoTime();
                    if (now - window >= TimeUnit.SECONDS.toNanos(1)) { window = now; replies = 0; }
                    if (replies >= 32) continue;
                    byte[] response = encode(new Message(REPLY, device, q.nonceA(), q.nonceB(), tlsPort));
                    replies++; socket.send(new DatagramPacket(response, response.length, source, packet.getPort()));
                } catch (IOException e) { if (closed || socket.isClosed()) break; }
            }
        }
        @Override public void close() { closed = true; socket.close(); }
    }

    private static boolean sameSubnet(Inet4Address a, Inet4Address b, int prefix) {
        if (prefix < 1 || prefix > 32) return false;
        int x = ByteBuffer.wrap(a.getAddress()).getInt(), y = ByteBuffer.wrap(b.getAddress()).getInt();
        return ((x ^ y) & (-1 << (32-prefix))) == 0;
    }
    private static boolean isLocalPeer(Inet4Address peer, InetAddress bind) throws SocketException {
        if (peer.isAnyLocalAddress() || peer.isMulticastAddress()) return false;
        if (peer.isLoopbackAddress()) return bind.isAnyLocalAddress() || bind.isLoopbackAddress();
        if (bind.isLoopbackAddress()) return false;
        for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!nic.isUp() || nic.isLoopback()) continue;
            for (InterfaceAddress ia : nic.getInterfaceAddresses()) {
                if (ia.getAddress() instanceof Inet4Address local && (bind.isAnyLocalAddress() || bind.equals(local)) && sameSubnet(peer, local, ia.getNetworkPrefixLength())) return true;
            }
        }
        return false;
    }

    /** Re-enumerate interfaces on every scan, so DHCP changes require no saved IP update. */
    public static List<InetSocketAddress> discover(UUID target, int timeoutMillis) throws IOException {
        LinkedHashSet<InetAddress> destinations = new LinkedHashSet<>();
        for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!nic.isUp() || nic.isLoopback()) continue;
            for (InterfaceAddress ia : nic.getInterfaceAddresses()) if (ia.getBroadcast() instanceof Inet4Address) destinations.add(ia.getBroadcast());
        }
        if (destinations.isEmpty()) return List.of();
        return discover(target, destinations, PORT, timeoutMillis);
    }

    /** Can include a last-known IP as a hint. Run on a worker, not UI thread. */
    public static List<InetSocketAddress> discover(UUID target, Collection<InetAddress> destinations, int discoveryPort, int timeoutMillis) throws IOException {
        Objects.requireNonNull(target); Objects.requireNonNull(destinations);
        if (timeoutMillis < 100 || timeoutMillis > 10000 || discoveryPort < 1 || discoveryPort > 65535) throw new IllegalArgumentException("Limites inválidos");
        long a = RANDOM.nextLong(), b = RANDOM.nextLong();
        byte[] query = encode(new Message(QUERY, target, a, b, 0));
        LinkedHashSet<InetSocketAddress> found = new LinkedHashSet<>();
        try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress("0.0.0.0", 0))) {
            socket.setBroadcast(true);
            List<InetAddress> sent = new ArrayList<>(); IOException last = null;
            for (InetAddress destination : new LinkedHashSet<>(destinations)) {
                if (!(destination instanceof Inet4Address) || destination.isMulticastAddress() || destination.isAnyLocalAddress()) continue;
                try { socket.send(new DatagramPacket(query, query.length, destination, discoveryPort)); sent.add(destination); }
                catch (IOException e) { last = e; }
            }
            if (sent.isEmpty()) { if (last != null) throw last; return List.of(); }
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
            long retry = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis / 2);
            boolean retried = false;
            byte[] data = new byte[SIZE+1]; DatagramPacket p = new DatagramPacket(data, data.length);
            while (found.size() < MAX_CANDIDATES) {
                if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException("Busca cancelada");
                long now = System.nanoTime(), left = deadline - now;
                if (left <= 0) break;
                if (!retried && now >= retry) {
                    retried = true;
                    for (InetAddress dest : sent) try { socket.send(new DatagramPacket(query, query.length, dest, discoveryPort)); } catch (IOException ignored) {}
                }
                socket.setSoTimeout((int)Math.max(1, Math.min(100, TimeUnit.NANOSECONDS.toMillis(left))));
                try { p.setLength(data.length); socket.receive(p); } catch (SocketTimeoutException e) { continue; }
                Message m = decode(p);
                if (m == null || m.kind() != REPLY || !target.equals(m.target()) || m.nonceA() != a || m.nonceB() != b || p.getPort() != discoveryPort) continue;
                if (p.getAddress() instanceof Inet4Address source && isLocalPeer(source, InetAddress.getByName("0.0.0.0"))) found.add(new InetSocketAddress(source, m.port()));
            }
        }
        return List.copyOf(found);
    }
}
