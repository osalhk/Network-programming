package com.niochat.udp;

// Owner: Member 3, UDP Discovery & Presence Server | Lecture topic: UDP Programming (DatagramSocket, DatagramPacket)
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import com.niochat.security.TokenStore;
import com.niochat.server.nio.SessionRegistry;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class DiscoveryServer implements Runnable {
    private final int udpPort;
    private final int chatPort;
    private final int loginPort;
    private final int filePort;
    private final String serverName;
    private final TokenStore tokenStore;
    private final SessionRegistry sessionRegistry;

    private DatagramSocket socket;
    private volatile boolean running = true;
    private final ScheduledExecutorService presenceScheduler = Executors.newSingleThreadScheduledExecutor();

    // Map: clientKey (ip:port) -> Subscriber
    private final ConcurrentHashMap<String, Subscriber> subscribers = new ConcurrentHashMap<>();

    private static class Subscriber {
        final String username;
        final InetAddress address;
        final int port;
        volatile long lastSeen;

        Subscriber(String username, InetAddress address, int port) {
            this.username = username;
            this.address = address;
            this.port = port;
            this.lastSeen = System.currentTimeMillis();
        }
    }

    public DiscoveryServer(int udpPort, int chatPort, int loginPort, int filePort, String serverName,
                           TokenStore tokenStore, SessionRegistry sessionRegistry) {
        this.udpPort = udpPort;
        this.chatPort = chatPort;
        this.loginPort = loginPort;
        this.filePort = filePort;
        this.serverName = serverName;
        this.tokenStore = tokenStore;
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public void run() {
        try {
            socket = new DatagramSocket(udpPort);
            Log.info("DiscoveryServer", "UDP Discovery & Presence listening on port " + udpPort);

            // Periodic presence broadcaster: pushes online users every 3 seconds and purges stale subscribers (>15s)
            presenceScheduler.scheduleAtFixedRate(this::broadcastPresence, 3, 3, TimeUnit.SECONDS);

            byte[] buffer = new byte[1024];
            while (running && !socket.isClosed()) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);

                String message = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8).trim();
                handlePacket(message, packet.getAddress(), packet.getPort());
            }
        } catch (Exception e) {
            if (running) {
                Log.error("DiscoveryServer", "UDP Error: " + e.getMessage(), e);
            }
        } finally {
            stop();
        }
    }

    private void handlePacket(String message, InetAddress senderAddress, int senderPort) {
        if (Protocol.UDP_DISCOVER.equals(message)) {
            // Reply: NIOCHAT_HERE|chatPort|loginPort|filePort|serverName
            String reply = String.format("%s|%d|%d|%d|%s\n",
                    Protocol.UDP_HERE, chatPort, loginPort, filePort, serverName);
            sendDatagram(reply, senderAddress, senderPort);
        } else if (message.startsWith(Protocol.UDP_PRESENCE_SUB)) {
            // PRESENCE_SUB|username|token
            String[] parts = Protocol.split(message, 3);
            if (parts.length == 3) {
                String username = parts[1];
                String token = parts[2];
                String validated = tokenStore.validate(token);
                if (validated != null && validated.equals(username)) {
                    String key = senderAddress.getHostAddress() + ":" + senderPort;
                    Subscriber sub = subscribers.get(key);
                    if (sub == null) {
                        subscribers.put(key, new Subscriber(username, senderAddress, senderPort));
                    } else {
                        sub.lastSeen = System.currentTimeMillis();
                    }
                }
            }
        }
    }

    private void broadcastPresence() {
        long now = System.currentTimeMillis();

        // 1. Purge stale subscribers (no heartbeat in 15s)
        Iterator<Map.Entry<String, Subscriber>> it = subscribers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Subscriber> entry = it.next();
            if (now - entry.getValue().lastSeen > 15000) {
                it.remove();
            }
        }

        // 2. Fetch thread-safe snapshot of online users
        Map<String, String> userHosts = sessionRegistry.userHostsSnapshot();
        List<String> list = new ArrayList<>();
        for (String uh : userHosts.values()) {
            list.add(uh);
        }
        String presenceLine = Protocol.UDP_PRESENCE + Protocol.DELIMITER + String.join(",", list) + "\n";

        // 3. Unicast push to each subscribed client's UDP address
        for (Subscriber sub : subscribers.values()) {
            sendDatagram(presenceLine, sub.address, sub.port);
        }
    }

    private void sendDatagram(String text, InetAddress address, int port) {
        try {
            byte[] data = text.getBytes(StandardCharsets.UTF_8);
            DatagramPacket packet = new DatagramPacket(data, data.length, address, port);
            socket.send(packet);
        } catch (IOException ignored) {}
    }

    public void stop() {
        running = false;
        presenceScheduler.shutdownNow();
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}
