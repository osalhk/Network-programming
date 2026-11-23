package com.niochat.udp;

// Owner: Member 3, UDP Discovery Client | Lecture topic: UDP Broadcasts & Socket Timeouts
import com.niochat.common.Protocol;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

public class DiscoveryClient {

    /**
     * Broadcasts discovery request and waits up to 2 seconds for server reply.
     * @param udpPort discovery port (typically 5002)
     * @return ServerInfo or null if not found
     */
    public static ServerInfo discoverServer(int udpPort) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(2000); // 2 second timeout

            byte[] requestData = Protocol.UDP_DISCOVER.getBytes(StandardCharsets.UTF_8);

            // 1. Broadcast to LAN
            try {
                DatagramPacket broadcastPacket = new DatagramPacket(
                        requestData, requestData.length, InetAddress.getByName("255.255.255.255"), udpPort);
                socket.send(broadcastPacket);
            } catch (Exception ignored) {}

            // 2. Also send to localhost probe
            try {
                DatagramPacket loopbackPacket = new DatagramPacket(
                        requestData, requestData.length, InetAddress.getByName("127.0.0.1"), udpPort);
                socket.send(loopbackPacket);
            } catch (Exception ignored) {}

            // Receive response
            byte[] buffer = new byte[1024];
            DatagramPacket replyPacket = new DatagramPacket(buffer, buffer.length);
            socket.receive(replyPacket);

            String reply = new String(replyPacket.getData(), replyPacket.getOffset(), replyPacket.getLength(), StandardCharsets.UTF_8).trim();
            String[] parts = Protocol.split(reply, 5);

            if (Protocol.UDP_HERE.equalsIgnoreCase(parts[0]) && parts.length >= 5) {
                String host = replyPacket.getAddress().getHostAddress();
                int chatPort = Integer.parseInt(parts[1]);
                int loginPort = Integer.parseInt(parts[2]);
                int filePort = Integer.parseInt(parts[3]);
                String serverName = parts[4];
                return new ServerInfo(host, chatPort, loginPort, filePort, serverName);
            }
        } catch (SocketTimeoutException e) {
            // Normal when no server exists on network
        } catch (Exception ignored) {}
        return null;
    }
}
