package com.niochat.server.nio;

// Owner: Member 1, Client Session State | Lecture topic: Java NIO Buffer Management & State Machine
import com.niochat.common.Protocol;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class ClientSession {
    private final SocketChannel channel;
    // Dynamic buffer to accumulate incomplete incoming lines
    private final ByteBuffer readBuffer = ByteBuffer.allocate(Protocol.MAX_LINE_LENGTH * 2);
    // Queue of outgoing ByteBuffers to write when OP_WRITE is ready
    private final Queue<ByteBuffer> writeQueue = new ArrayDeque<>();
    
    private String username;
    private boolean authenticated = false;
    private final long connectedTime;
    private final Set<String> rooms = new HashSet<>();

    public ClientSession(SocketChannel channel) {
        this.channel = channel;
        this.connectedTime = System.currentTimeMillis();
    }

    public SocketChannel getChannel() {
        return channel;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
        this.authenticated = true;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public long getConnectedTime() {
        return connectedTime;
    }

    public Set<String> getRooms() {
        return rooms;
    }

    public void joinRoom(String room) {
        rooms.add(room);
    }

    public void leaveRoom(String room) {
        rooms.remove(room);
    }

    public boolean isInRoom(String room) {
        return rooms.contains(room);
    }

    public ByteBuffer getReadBuffer() {
        return readBuffer;
    }

    public Queue<ByteBuffer> getWriteQueue() {
        return writeQueue;
    }

    /**
     * Extracts complete lines from readBuffer (delimited by \n).
     * Compacts remaining partial data.
     */
    public List<String> extractLines() throws IOException {
        List<String> lines = new ArrayList<>();
        readBuffer.flip(); // Prepare buffer for reading

        int startPos = readBuffer.position();
        while (readBuffer.hasRemaining()) {
            byte b = readBuffer.get();
            if (b == '\n') {
                int endPos = readBuffer.position() - 1; // Exclude \n
                int length = endPos - startPos;
                if (length > 0 && readBuffer.get(endPos - 1) == '\r') {
                    length--; // Strip trailing \r if CRLF
                }

                if (length > Protocol.MAX_LINE_LENGTH) {
                    throw new IOException("Line exceeded max length of " + Protocol.MAX_LINE_LENGTH);
                }

                byte[] lineBytes = new byte[length];
                int savedPos = readBuffer.position();
                readBuffer.position(startPos);
                readBuffer.get(lineBytes);
                readBuffer.position(savedPos);

                lines.add(new String(lineBytes, StandardCharsets.UTF_8));
                startPos = savedPos;
            }
        }

        readBuffer.position(startPos);
        readBuffer.compact(); // Shift unparsed partial line to beginning
        return lines;
    }

    /**
     * Enqueues a UTF-8 line ending with \n to the write queue.
     */
    public void enqueueWrite(String line) {
        if (!line.endsWith("\n")) {
            line = line + "\n";
        }
        byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
        writeQueue.add(ByteBuffer.wrap(bytes));
    }
}
