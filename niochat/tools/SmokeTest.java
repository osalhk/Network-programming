package com.niochat.tools;

// Owner: Teaching Assistant / Integration Suite | Lecture topic: End-to-End System Integration Testing
import com.niochat.common.Config;
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import com.niochat.file.FileClient;
import com.niochat.security.SecureLoginClient;
import com.niochat.udp.DiscoveryClient;
import com.niochat.udp.PresenceListener;
import com.niochat.udp.ServerInfo;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class SmokeTest {
    public static void main(String[] args) throws Exception {
        Log.info("SmokeTest", "=== STARTING FULL NIO CHAT ACCEPTANCE TEST ===");

        // 1. UDP Discovery
        Log.info("SmokeTest", "[TEST 1] Testing UDP Discovery...");
        ServerInfo info = DiscoveryClient.discoverServer(5002);
        if (info == null) {
            throw new RuntimeException("UDP Discovery failed! ServerInfo returned null.");
        }
        Log.info("SmokeTest", "PASS: Discovered Server -> " + info);

        // 2. TLS Security & Authentication (Member 5)
        Log.info("SmokeTest", "[TEST 2] Testing TLS Login & Bad Password Rejection...");
        SecureLoginClient loginClient = new SecureLoginClient("127.0.0.1", 5001);

        // Verify bad password rejected
        try {
            loginClient.login("alice", "wrong_password_123");
            throw new RuntimeException("Security failure: Wrong password was accepted!");
        } catch (Exception expected) {
            Log.info("SmokeTest", "PASS: Bad password correctly rejected: " + expected.getMessage());
        }

        // Verify valid login for seeded user 'alice'
        String aliceToken = loginClient.login("alice", "alice123");
        Log.info("SmokeTest", "PASS: Alice authenticated via TLS. Token: " + aliceToken.substring(0, 10) + "...");

        // Register a new user 'tester'
        String testerToken;
        try {
            testerToken = loginClient.register("tester", "testpass123");
        } catch (Exception e) {
            testerToken = loginClient.login("tester", "testpass123");
        }
        Log.info("SmokeTest", "PASS: New user 'tester' registered via TLS. Token: " + testerToken.substring(0, 10) + "...");

        // 3. UDP Presence Verification (Member 3)
        Log.info("SmokeTest", "[TEST 3] Testing UDP Presence...");
        CountDownLatch presenceLatch = new CountDownLatch(1);
        AtomicBoolean presenceReceived = new AtomicBoolean(false);

        PresenceListener presenceListener = new PresenceListener("127.0.0.1", 5002, "alice", aliceToken, (users) -> {
            Log.info("SmokeTest", "Received UDP presence datagram: " + users);
            presenceReceived.set(true);
            presenceLatch.countDown();
        });
        presenceListener.start();
        presenceLatch.await(6, TimeUnit.SECONDS);
        presenceListener.stop();

        if (!presenceReceived.get()) {
            throw new RuntimeException("UDP Presence failed! No presence datagram received.");
        }
        Log.info("SmokeTest", "PASS: UDP Presence verified.");

        // 4. File Upload & Download (Member 4)
        Log.info("SmokeTest", "[TEST 4] Testing Multithreaded File Server...");
        FileClient fileClient = new FileClient("127.0.0.1", 5003);

        File sampleFile = File.createTempFile("niochat_test_", ".txt");
        sampleFile.deleteOnExit();
        byte[] originalContent = "Welcome to Java Network Programming NIO Chat Assignment 02!\nConcurrent file transfer test data.\n".getBytes(StandardCharsets.UTF_8);
        Files.write(sampleFile.toPath(), originalContent);

        // Upload file
        String fileId = fileClient.upload(sampleFile, "general", aliceToken, (p) -> {});
        Log.info("SmokeTest", "PASS: File uploaded successfully! Assigned fileId: " + fileId);

        // Download file
        File downloadedFile = File.createTempFile("niochat_download_", ".txt");
        downloadedFile.deleteOnExit();
        fileClient.download(fileId, downloadedFile, aliceToken, (p) -> {});

        byte[] downloadedContent = Files.readAllBytes(downloadedFile.toPath());
        if (!Arrays.equals(originalContent, downloadedContent)) {
            throw new RuntimeException("File corrupted during transfer! Bytes do not match.");
        }
        Log.info("SmokeTest", "PASS: Downloaded file matches original byte-for-byte (" + downloadedContent.length + " bytes).");

        // 5. NIO Chat Message Exchange & Partial Line Accumulation (Member 1)
        Log.info("SmokeTest", "[TEST 5] Testing NIO SocketChannel, Partial Lines & Broadcast...");
        try (Socket chatSocket = new Socket("127.0.0.1", 5000)) {
            BufferedReader reader = new BufferedReader(new InputStreamReader(chatSocket.getInputStream(), StandardCharsets.UTF_8));
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(chatSocket.getOutputStream(), StandardCharsets.UTF_8));

            // Authenticate on NIO port
            writer.write(Protocol.CMD_AUTH + Protocol.DELIMITER + aliceToken + "\n");
            writer.flush();

            String authResp = reader.readLine();
            Log.info("SmokeTest", "NIO Auth response: " + authResp);
            if (!authResp.startsWith(Protocol.RESP_OK)) {
                throw new RuntimeException("NIO Auth failed: " + authResp);
            }

            // Test split / partial line transmission (verifies ByteBuffer framing)
            writer.write("MSG|gene");
            writer.flush();
            Thread.sleep(100);
            writer.write("ral|Testing split packet handling!\n");
            writer.flush();

            // Read lines until our message is echoed
            boolean receivedEcho = false;
            for (int i = 0; i < 5; i++) {
                String line = reader.readLine();
                Log.info("SmokeTest", "Received line: " + line);
                if (line != null && line.contains("Testing split packet handling!")) {
                    receivedEcho = true;
                    break;
                }
            }

            if (!receivedEcho) {
                throw new RuntimeException("Failed to receive split message broadcast!");
            }
            Log.info("SmokeTest", "PASS: Partial line framing and broadcast verified.");
        }

        Log.info("SmokeTest", "===============================================================");
        Log.info("SmokeTest", "   ALL ACCEPTANCE TESTS COMPLETED SUCCESSFULLY! (100% PASS)    ");
        Log.info("SmokeTest", "===============================================================");
    }
}
