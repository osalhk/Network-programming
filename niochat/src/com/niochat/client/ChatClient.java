package com.niochat.client;

// Owner: Member 2, TCP Chat Client | Lecture topic: TCP Sockets, Dedicated Reader Thread & Auto-Reconnect
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ChatClient {
    private final String host;
    private final int port;
    private final String token;
    private final ChatListener listener;

    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;
    private Thread readerThread;
    private volatile boolean running = true;
    private volatile boolean reconnecting = false;

    public ChatClient(String host, int port, String token, ChatListener listener) {
        this.host = host;
        this.port = port;
        this.token = token;
        this.listener = listener;
    }

    public synchronized void connect() throws IOException {
        running = true;
        socket = new Socket(host, port);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        // Start dedicated background reader thread to listen for incoming server frames
        readerThread = new Thread(this::readLoop, "tcp-chat-reader");
        readerThread.setDaemon(true);
        readerThread.start();

        // Immediately authenticate with token
        sendAuth(token);
    }

    private void readLoop() {
        try {
            String line;
            while (running && (line = reader.readLine()) != null) {
                handleServerLine(line);
            }
        } catch (IOException e) {
            if (running) {
                Log.error("ChatClient", "Connection dropped: " + e.getMessage(), null);
            }
        } finally {
            closeSocket();
            if (running && !reconnecting) {
                listener.onDisconnected("Disconnected from server");
                triggerAutoReconnect();
            }
        }
    }

    private void handleServerLine(String line) {
        String[] parts = Protocol.split(line, 6);
        String prefix = parts[0].toUpperCase();

        switch (prefix) {
            case Protocol.RESP_OK -> {
                if (parts.length >= 3 && Protocol.CMD_AUTH.equalsIgnoreCase(parts[1])) {
                    listener.onAuthenticated(parts[2]);
                }
            }
            case Protocol.CMD_MSG -> {
                if (parts.length >= 5) {
                    String room = parts[1];
                    String sender = parts[2];
                    long time = Long.parseLong(parts[3]);
                    String text = parts[4];
                    listener.onMessageReceived(room, sender, time, text);
                }
            }
            case Protocol.RESP_SYS -> {
                if (parts.length >= 3) {
                    String room = parts[1];
                    String text = parts[2];
                    listener.onSystemMessage(room, text);
                }
            }
            case Protocol.CMD_ROOMS -> {
                if (parts.length >= 2) {
                    String[] rooms = parts[1].split(",");
                    listener.onRoomListReceived(rooms);
                }
            }
            case Protocol.RESP_FILE -> {
                if (parts.length >= 6) {
                    String room = parts[1];
                    String fileId = parts[2];
                    String sender = parts[3];
                    long size = Long.parseLong(parts[4]);
                    String name = parts[5];
                    listener.onFileAnnounced(room, fileId, sender, size, name);
                }
            }
            case Protocol.RESP_PREVIEW -> {
                if (parts.length >= 4) {
                    String room = parts[1];
                    String url = parts[2];
                    String title = parts[3];
                    listener.onLinkPreviewReceived(room, url, title);
                }
            }
            case Protocol.RESP_ERR -> {
                String errMsg = parts.length > 1 ? parts[1] : "Unknown error";
                listener.onErrorReceived(errMsg);
            }
        }
    }

    public synchronized void sendLine(String line) {
        if (writer != null && socket != null && !socket.isClosed()) {
            try {
                writer.write(line);
                writer.newLine();
                writer.flush();
            } catch (IOException e) {
                Log.error("ChatClient", "Failed to send line: " + e.getMessage(), null);
            }
        }
    }

    public void sendAuth(String token) {
        sendLine(Protocol.CMD_AUTH + Protocol.DELIMITER + token);
    }

    public void joinRoom(String room) {
        sendLine(Protocol.CMD_JOIN + Protocol.DELIMITER + room);
    }

    public void leaveRoom(String room) {
        sendLine(Protocol.CMD_LEAVE + Protocol.DELIMITER + room);
    }

    public void sendMessage(String room, String text) {
        sendLine(Protocol.CMD_MSG + Protocol.DELIMITER + room + Protocol.DELIMITER + text);
    }

    public void requestRooms() {
        sendLine(Protocol.CMD_ROOMS);
    }

    public void disconnect() {
        running = false;
        sendLine(Protocol.CMD_QUIT);
        closeSocket();
    }

    private void closeSocket() {
        try {
            if (writer != null) writer.close();
            if (reader != null) reader.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
    }

    public void triggerAutoReconnect() {
        reconnecting = true;
        Thread reconnectThread = new Thread(() -> {
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    Log.info("ChatClient", "Auto-reconnect attempt " + attempt + " in 2s...");
                    Thread.sleep(2000);
                    connect();
                    Log.info("ChatClient", "Auto-reconnected successfully!");
                    reconnecting = false;
                    return;
                } catch (Exception e) {
                    Log.info("ChatClient", "Reconnect attempt " + attempt + " failed.");
                }
            }
            reconnecting = false;
        }, "chat-reconnect-worker");
        reconnectThread.setDaemon(true);
        reconnectThread.start();
    }
}
