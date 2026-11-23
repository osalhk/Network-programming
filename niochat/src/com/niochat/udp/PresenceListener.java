package com.niochat.udp;

// Owner: Member 3, UDP Presence Listener | Lecture topic: UDP Periodic Heartbeats & Datagram Listeners
import com.niochat.common.Protocol;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class PresenceListener {
    private final String serverHost;
    private final int serverUdpPort;
    private final String username;
    private final String token;
    private final Consumer<List<String>> onPresenceUpdate;

    private DatagramSocket socket;
    private volatile boolean running = true;
    private ScheduledExecutorService heartbeatScheduler;
    private Thread listenerThread;

    public PresenceListener(String serverHost, int serverUdpPort, String username, String token, Consumer<List<String>> onPresenceUpdate) {
        this.serverHost = serverHost;
        this.serverUdpPort = serverUdpPort;
        this.username = username;
        this.token = token;
        this.onPresenceUpdate = onPresenceUpdate;
    }

    public void start() {
        try {
            socket = new DatagramSocket(); // Any available local port
            InetAddress serverAddr = InetAddress.getByName(serverHost);

            // Schedule heartbeat every 5 seconds
            heartbeatScheduler = Executors.newSingleThreadScheduledExecutor();
            heartbeatScheduler.scheduleAtFixedRate(() -> {
                if (running && !socket.isClosed()) {
                    try {
                        String subMsg = String.format("%s|%s|%s", Protocol.UDP_PRESENCE_SUB, username, token);
                        byte[] data = subMsg.getBytes(StandardCharsets.UTF_8);
                        DatagramPacket packet = new DatagramPacket(data, data.length, serverAddr, serverUdpPort);
                        socket.send(packet);
                    } catch (IOException ignored) {}
                }
            }, 0, 5, TimeUnit.SECONDS);

            // Listener thread for presence broadcast datagrams
            listenerThread = new Thread(() -> {
                byte[] buffer = new byte[2048];
                while (running && !socket.isClosed()) {
                    try {
                        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                        socket.receive(packet);

                        String message = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8).trim();
                        if (message.startsWith(Protocol.UDP_PRESENCE)) {
                            String[] parts = Protocol.split(message, 2);
                            List<String> users = new ArrayList<>();
                            if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                                users = Arrays.asList(parts[1].split(","));
                            }
                            onPresenceUpdate.accept(users);
                        }
                    } catch (Exception e) {
                        if (!running) break;
                    }
                }
            }, "udp-presence-listener");
            listenerThread.setDaemon(true);
            listenerThread.start();
        } catch (Exception e) {
            System.err.println("Failed to start presence listener: " + e.getMessage());
        }
    }

    public void stop() {
        running = false;
        if (heartbeatScheduler != null) heartbeatScheduler.shutdownNow();
        if (socket != null && !socket.isClosed()) socket.close();
    }
}
