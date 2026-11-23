package com.niochat.server;

// Owner: Member 1, Server Entrypoint & Lifecycle | Lecture topic: Multi-service Architecture & Orchestration
import com.niochat.common.Config;
import com.niochat.common.Log;
import com.niochat.file.FileRegistry;
import com.niochat.file.FileServer;
import com.niochat.security.SecureLoginServer;
import com.niochat.security.TokenStore;
import com.niochat.security.UserStore;
import com.niochat.server.nio.ChatServer;
import com.niochat.server.nio.SessionRegistry;
import com.niochat.udp.DiscoveryServer;
import java.net.DatagramSocket;
import java.net.InetAddress;

public class ServerMain {
    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("         NIO CHAT SERVER - UNIVERSITY ASSIGNMENT 02           ");
        System.out.println("===============================================================");

        int chatPort = Config.getInt("chat.port", 5000);
        int loginPort = Config.getInt("login.port", 5001);
        int udpPort = Config.getInt("udp.port", 5002);
        int filePort = Config.getInt("file.port", 5003);
        String serverName = Config.getString("server.name", "NIO-Chat-Primary");

        // Detect LAN IP
        String lanIp = "127.0.0.1";
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName("8.8.8.8"), 10002);
            lanIp = socket.getLocalAddress().getHostAddress();
        } catch (Exception ignored) {}

        Log.info("ServerMain", "Detected Machine LAN IP: " + lanIp);
        Log.info("ServerMain", String.format("Services starting on: Chat(NIO)=%d, TLS=%d, UDP=%d, File=%d",
                chatPort, loginPort, udpPort, filePort));

        // 1. Shared in-memory data structures
        TokenStore tokenStore = new TokenStore();
        SessionRegistry sessionRegistry = new SessionRegistry();
        FileRegistry fileRegistry = new FileRegistry();
        UserStore userStore = new UserStore("data/users.txt");

        // 2. Instantiate 4 core server services
        ChatServer chatServer = new ChatServer(chatPort, tokenStore, sessionRegistry);
        SecureLoginServer loginServer = new SecureLoginServer(loginPort, userStore, tokenStore);
        DiscoveryServer discoveryServer = new DiscoveryServer(udpPort, chatPort, loginPort, filePort, serverName, tokenStore, sessionRegistry);
        FileServer fileServer = new FileServer(filePort, tokenStore, fileRegistry, chatServer);

        // 3. Start services in dedicated threads
        Thread chatThread = new Thread(chatServer, "nio-chat-selector");
        Thread loginThread = new Thread(loginServer, "tls-login-acceptor");
        Thread udpThread = new Thread(discoveryServer, "udp-discovery-listener");
        Thread fileThread = new Thread(fileServer, "file-server-acceptor");

        chatThread.start();
        loginThread.start();
        udpThread.start();
        fileThread.start();

        Log.info("ServerMain", "All 4 server services are RUNNING and healthy!");

        // Add Shutdown Hook for graceful termination
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Log.info("ServerMain", "Shutting down all server services...");
            chatServer.stop();
            loginServer.stop();
            discoveryServer.stop();
            fileServer.stop();
        }, "shutdown-hook"));
    }
}
