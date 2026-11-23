package com.niochat.server.nio;

// Owner: Member 1, NIO Selector Loop | Lecture topic: Java NIO Architecture (Selector, Channels, Non-blocking I/O)
import com.niochat.addressing.HostInfo;
import com.niochat.addressing.LinkPreviewService;
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import com.niochat.security.TokenStore;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

public class ChatServer implements Runnable {
    private final int port;
    private final TokenStore tokenStore;
    private final SessionRegistry sessionRegistry;
    // Task queue for thread hand-offs (file server or preview service waking selector)
    private final ConcurrentLinkedQueue<Runnable> taskQueue = new ConcurrentLinkedQueue<>();
    private Selector selector;
    private ServerSocketChannel serverChannel;
    private volatile boolean running = true;

    public ChatServer(int port, TokenStore tokenStore, SessionRegistry sessionRegistry) {
        this.port = port;
        this.tokenStore = tokenStore;
        this.sessionRegistry = sessionRegistry;
    }

    /**
     * Submit an action from another thread to be safely executed on the single NIO thread.
     * Crucial: calls selector.wakeup() so the blocked select() returns immediately.
     */
    public void submit(Runnable action) {
        taskQueue.add(action);
        if (selector != null) {
            selector.wakeup();
        }
    }

    public void broadcastToRoom(String room, String messageLine) {
        submit(() -> {
            Set<ClientSession> members = sessionRegistry.getRoomMembers(room);
            for (ClientSession session : members) {
                session.enqueueWrite(messageLine);
                enableWriteInterest(session);
            }
        });
    }

    @Override
    public void run() {
        try {
            selector = Selector.open();
            serverChannel = ServerSocketChannel.open();
            serverChannel.bind(new InetSocketAddress(port));
            serverChannel.configureBlocking(false); // Enable Non-blocking mode
            serverChannel.register(selector, SelectionKey.OP_ACCEPT);

            Log.info("NIO-ChatServer", "ChatServer listening on non-blocking port " + port);

            while (running) {
                // Block up to 1000ms, or wake up when taskQueue has items or I/O is ready
                int readyChannels = selector.select(1000);

                // Drain inter-thread tasks submitted via submit()
                drainTaskQueue();

                // Process I/O events
                if (readyChannels > 0) {
                    Set<SelectionKey> selectedKeys = selector.selectedKeys();
                    Iterator<SelectionKey> keyIterator = selectedKeys.iterator();

                    while (keyIterator.hasNext()) {
                        SelectionKey key = keyIterator.next();
                        keyIterator.remove(); // Important: must remove key to avoid reprocessing

                        if (!key.isValid()) {
                            continue;
                        }

                        try {
                            if (key.isAcceptable()) {
                                handleAccept(key);
                            } else if (key.isReadable()) {
                                handleRead(key);
                            } else if (key.isWritable()) {
                                handleWrite(key);
                            }
                        } catch (IOException e) {
                            // Client abruptly disconnected or errored; close only that key
                            closeClientKey(key, "I/O error: " + e.getMessage());
                        }
                    }
                }

                // Check authentication timeouts (10 seconds to send AUTH)
                checkAuthTimeouts();
            }
        } catch (IOException e) {
            Log.error("NIO-ChatServer", "Fatal Selector error: " + e.getMessage(), e);
        } finally {
            cleanup();
        }
    }

    private void drainTaskQueue() {
        Runnable task;
        while ((task = taskQueue.poll()) != null) {
            try {
                task.run();
            } catch (Exception e) {
                Log.error("NIO-ChatServer", "Error executing selector hand-off task: " + e.getMessage(), e);
            }
        }
    }

    private void handleAccept(SelectionKey key) throws IOException {
        ServerSocketChannel ssc = (ServerSocketChannel) key.channel();
        SocketChannel clientChannel = ssc.accept();
        if (clientChannel != null) {
            clientChannel.configureBlocking(false); // Non-blocking client channel
            ClientSession session = new ClientSession(clientChannel);
            // Register client for OP_READ and attach session state
            clientChannel.register(selector, SelectionKey.OP_READ, session);

            Log.info("NIO-ChatServer", String.format("Accepted %s (total online: %d)",
                    clientChannel.getRemoteAddress(), sessionRegistry.onlineUsersSnapshot().size()));
        }
    }

    private void handleRead(SelectionKey key) throws IOException {
        SocketChannel channel = (SocketChannel) key.channel();
        ClientSession session = (ClientSession) key.attachment();

        ByteBuffer buffer = session.getReadBuffer();
        int bytesRead = channel.read(buffer);

        if (bytesRead == -1) {
            // Client closed connection cleanly
            closeClientKey(key, "Client disconnected");
            return;
        }

        // Extract complete \n-terminated lines
        List<String> lines = session.extractLines();
        for (String line : lines) {
            processCommand(session, line);
        }
    }

    private void handleWrite(SelectionKey key) throws IOException {
        SocketChannel channel = (SocketChannel) key.channel();
        ClientSession session = (ClientSession) key.attachment();
        Queue<ByteBuffer> queue = session.getWriteQueue();

        while (!queue.isEmpty()) {
            ByteBuffer buf = queue.peek();
            channel.write(buf);
            if (buf.hasRemaining()) {
                // Channel buffer full; cannot write all bytes right now. Keep OP_WRITE active.
                return;
            }
            queue.poll(); // Finished this buffer
        }

        // Write queue is empty: clear OP_WRITE so selector does not spin busy
        key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE);
    }

    private void enableWriteInterest(ClientSession session) {
        try {
            SelectionKey key = session.getChannel().keyFor(selector);
            if (key != null && key.isValid()) {
                // Try immediate write to save selector wakeups
                SocketChannel channel = session.getChannel();
                Queue<ByteBuffer> queue = session.getWriteQueue();
                while (!queue.isEmpty()) {
                    ByteBuffer buf = queue.peek();
                    channel.write(buf);
                    if (buf.hasRemaining()) {
                        break;
                    }
                    queue.poll();
                }

                if (!queue.isEmpty()) {
                    key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
                }
            }
        } catch (IOException e) {
            closeSession(session, "Write error: " + e.getMessage());
        }
    }

    private void processCommand(ClientSession session, String line) {
        if (!session.isAuthenticated()) {
            // First message MUST be AUTH|token
            String[] parts = Protocol.split(line, 2);
            if (Protocol.CMD_AUTH.equalsIgnoreCase(parts[0]) && parts.length == 2) {
                String token = parts[1];
                String username = tokenStore.validate(token);
                if (username != null) {
                    // Check if user already logged in; if so, kick old session
                    ClientSession oldSession = sessionRegistry.getSession(username);
                    if (oldSession != null && oldSession != session) {
                        oldSession.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "logged in elsewhere");
                        enableWriteInterest(oldSession);
                        closeSession(oldSession, "Replaced by new login");
                    }

                    session.setUsername(username);
                    String remoteAddr = "unknown";
                    try {
                        remoteAddr = ((InetSocketAddress) session.getChannel().getRemoteAddress()).getHostString();
                    } catch (Exception ignored) {}

                    sessionRegistry.registerUser(username, session, username + "@" + remoteAddr);
                    session.enqueueWrite(Protocol.RESP_OK + Protocol.DELIMITER + Protocol.CMD_AUTH + Protocol.DELIMITER + username);
                    enableWriteInterest(session);

                    // Auto-join default room
                    joinRoomInternal(session, Protocol.DEFAULT_ROOM);

                    // Resolve reverse DNS hostname asynchronously on Member 3's pool
                    HostInfo.resolveHostAsync(session.getChannel(), (hostStr) -> {
                        sessionRegistry.updateUserHost(username, username + "@" + hostStr);
                    });

                    Log.info("NIO-ChatServer", "Authenticated user: " + username);
                } else {
                    session.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "invalid or expired token");
                    enableWriteInterest(session);
                    closeSession(session, "AUTH failure");
                }
            } else {
                session.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "AUTH required");
                enableWriteInterest(session);
                closeSession(session, "Missing AUTH");
            }
            return;
        }

        // Authenticated commands
        String[] parts = Protocol.split(line, 3);
        String cmd = parts[0].toUpperCase();

        switch (cmd) {
            case Protocol.CMD_JOIN -> {
                if (parts.length >= 2) {
                    String room = parts[1].trim();
                    if (room.matches("^[A-Za-z0-9_-]{1,20}$")) {
                        joinRoomInternal(session, room);
                    } else {
                        session.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "invalid room name");
                        enableWriteInterest(session);
                    }
                }
            }
            case Protocol.CMD_LEAVE -> {
                if (parts.length >= 2) {
                    String room = parts[1].trim();
                    leaveRoomInternal(session, room);
                }
            }
            case Protocol.CMD_MSG -> {
                if (parts.length == 3) {
                    String room = parts[1];
                    String text = parts[2];
                    if (!session.isInRoom(room)) {
                        session.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "not in room " + room);
                        enableWriteInterest(session);
                        return;
                    }
                    long now = System.currentTimeMillis();
                    String broadcastMsg = String.format("%s|%s|%s|%d|%s",
                            Protocol.CMD_MSG, room, session.getUsername(), now, text);
                    broadcastToRoom(room, broadcastMsg);

                    // Link Preview check (Member 3)
                    if (text.contains("http://") || text.contains("https://")) {
                        LinkPreviewService.submit(room, text, this);
                    }
                }
            }
            case Protocol.CMD_ROOMS -> {
                List<String> rooms = sessionRegistry.getAllRooms();
                session.enqueueWrite(Protocol.CMD_ROOMS + Protocol.DELIMITER + String.join(",", rooms));
                enableWriteInterest(session);
            }
            case Protocol.CMD_PING -> {
                session.enqueueWrite(Protocol.CMD_PONG);
                enableWriteInterest(session);
            }
            case Protocol.CMD_QUIT -> {
                closeSession(session, "Client quit");
            }
            default -> {
                session.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "unknown command: " + cmd);
                enableWriteInterest(session);
            }
        }
    }

    private void joinRoomInternal(ClientSession session, String room) {
        sessionRegistry.addToRoom(room, session);
        String sysMsg = String.format("%s|%s|%s has joined %s", Protocol.RESP_SYS, room, session.getUsername(), room);
        broadcastToRoom(room, sysMsg);
    }

    private void leaveRoomInternal(ClientSession session, String room) {
        if (session.isInRoom(room)) {
            sessionRegistry.removeFromRoom(room, session);
            String sysMsg = String.format("%s|%s|%s has left %s", Protocol.RESP_SYS, room, session.getUsername(), room);
            broadcastToRoom(room, sysMsg);
        }
    }

    private void checkAuthTimeouts() {
        long now = System.currentTimeMillis();
        for (SelectionKey key : selector.keys()) {
            if (key.isValid() && key.attachment() instanceof ClientSession session) {
                if (!session.isAuthenticated() && (now - session.getConnectedTime() > 10000)) {
                    session.enqueueWrite(Protocol.RESP_ERR + Protocol.DELIMITER + "AUTH timeout");
                    enableWriteInterest(session);
                    closeClientKey(key, "AUTH timeout exceeded (10s)");
                }
            }
        }
    }

    private void closeSession(ClientSession session, String reason) {
        try {
            SelectionKey key = session.getChannel().keyFor(selector);
            if (key != null) {
                closeClientKey(key, reason);
            } else {
                session.getChannel().close();
            }
        } catch (IOException ignored) {}
    }

    private void closeClientKey(SelectionKey key, String reason) {
        try {
            key.cancel();
            SocketChannel channel = (SocketChannel) key.channel();
            ClientSession session = (ClientSession) key.attachment();
            if (session != null && session.getUsername() != null) {
                sessionRegistry.removeUser(session.getUsername());
                for (String room : session.getRooms()) {
                    String sysMsg = String.format("%s|%s|%s has disconnected", Protocol.RESP_SYS, room, session.getUsername());
                    broadcastToRoom(room, sysMsg);
                }
                Log.info("NIO-ChatServer", "User " + session.getUsername() + " left (" + reason + ")");
            }
            channel.close();
        } catch (IOException ignored) {}
    }

    private void cleanup() {
        try {
            if (serverChannel != null) serverChannel.close();
            if (selector != null) selector.close();
        } catch (IOException ignored) {}
    }

    public void stop() {
        running = false;
        if (selector != null) selector.wakeup();
    }
}
