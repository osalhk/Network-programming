package com.niochat.tools;

// Owner: Member 1, Headless NIO Load Test Client | Lecture topic: Concurrency, Performance & Stress Testing
import com.niochat.common.Config;
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import com.niochat.security.SecureLoginClient;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class LoadTestClient {
    private static final int DEFAULT_CLIENT_COUNT = 50;

    public static void main(String[] args) throws Exception {
        int clientCount = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_CLIENT_COUNT;
        String host = args.length > 1 ? args[1] : "127.0.0.1";
        int chatPort = Config.getInt("chat.port", 5000);
        int loginPort = Config.getInt("login.port", 5001);

        Log.info("LoadTester", String.format("Starting NIO Load Test with %d clients against %s...", clientCount, host));

        // 1. Authenticate / register test clients over TLS to get tokens
        SecureLoginClient loginClient = new SecureLoginClient(host, loginPort);
        List<String> tokens = new ArrayList<>();
        List<String> usernames = new ArrayList<>();

        for (int i = 1; i <= clientCount; i++) {
            String u = "load_user_" + i;
            String p = "pass123456";
            String token;
            try {
                token = loginClient.register(u, p);
            } catch (Exception e) {
                token = loginClient.login(u, p);
            }
            usernames.add(u);
            tokens.add(token);
        }
        Log.info("LoadTester", "Obtained " + tokens.size() + " TLS tokens.");

        // 2. Concurrently open N TCP Sockets, AUTH, and send chat messages
        ExecutorService pool = Executors.newFixedThreadPool(20);
        CountDownLatch latch = new CountDownLatch(clientCount);
        AtomicInteger successCounter = new AtomicInteger(0);

        List<Socket> activeSockets = new ArrayList<>();

        for (int i = 0; i < clientCount; i++) {
            final int index = i;
            pool.submit(() -> {
                String token = tokens.get(index);
                String user = usernames.get(index);
                try {
                    Socket socket = new Socket(host, chatPort);
                    synchronized (activeSockets) {
                        activeSockets.add(socket);
                    }

                    BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                    BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

                    // Send AUTH
                    writer.write(Protocol.CMD_AUTH + Protocol.DELIMITER + token + "\n");
                    writer.flush();

                    // Read OK|AUTH
                    String reply = reader.readLine();
                    if (reply != null && reply.startsWith(Protocol.RESP_OK)) {
                        successCounter.incrementAndGet();

                        // Send test message
                        writer.write(String.format("%s|%s|Hello from %s!\n", Protocol.CMD_MSG, Protocol.DEFAULT_ROOM, user));
                        writer.flush();
                    }
                } catch (Exception e) {
                    Log.error("LoadTester", "Client " + user + " encountered error: " + e.getMessage(), null);
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        Log.info("LoadTester", String.format("RESULTS: %d / %d clients successfully authenticated and sent messages concurrently!",
                successCounter.get(), clientCount));

        // Sleep briefly to let server process messages
        Thread.sleep(1500);

        // Close sockets
        for (Socket s : activeSockets) {
            try { s.close(); } catch (Exception ignored) {}
        }
        pool.shutdownNow();

        Log.info("LoadTester", "Load test finished cleanly.");
    }
}
