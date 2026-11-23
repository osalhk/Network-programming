package com.niochat.file;

// Owner: Member 4, File Transfer Task | Lecture topic: Streaming TCP I/O, Buffer Copying & Framing
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import com.niochat.security.TokenStore;
import com.niochat.server.nio.ChatServer;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class FileTransferTask implements Runnable {
    private final Socket socket;
    private final TokenStore tokenStore;
    private final FileRegistry fileRegistry;
    private final ChatServer chatServer;
    private final String uploadDir;

    public FileTransferTask(Socket socket, TokenStore tokenStore, FileRegistry fileRegistry,
                            ChatServer chatServer, String uploadDir) {
        this.socket = socket;
        this.tokenStore = tokenStore;
        this.fileRegistry = fileRegistry;
        this.chatServer = chatServer;
        this.uploadDir = uploadDir;
    }

    @Override
    public void run() {
        long startTime = System.currentTimeMillis();
        String threadName = Thread.currentThread().getName();

        try (socket) {
            socket.setSoTimeout(30000); // 30s read timeout

            InputStream rawIn = socket.getInputStream();
            OutputStream rawOut = socket.getOutputStream();

            String controlLine = readAsciiLine(rawIn);
            if (controlLine == null) {
                return;
            }

            String[] parts = Protocol.split(controlLine, 5);
            String command = parts[0].toUpperCase();

            if (Protocol.CMD_UPLOAD.equals(command) && parts.length == 5) {
                handleUpload(parts, rawIn, rawOut, startTime, threadName);
            } else if (Protocol.CMD_DOWNLOAD.equals(command) && parts.length == 3) {
                handleDownload(parts, rawOut, startTime, threadName);
            } else {
                PrintWriter writer = new PrintWriter(rawOut, true, StandardCharsets.UTF_8);
                writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "malformed file request");
            }
        } catch (Exception e) {
            Log.error("FileWorker", "Transfer error in " + threadName + ": " + e.getMessage(), null);
        }
    }

    private void handleUpload(String[] parts, InputStream in, OutputStream out, long startTime, String worker) throws Exception {
        // UPLOAD|token|room|fileName|sizeBytes
        String token = parts[1];
        String room = parts[2];
        String rawFileName = parts[3];
        long size = Long.parseLong(parts[4]);

        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        String username = tokenStore.validate(token);
        if (username == null) {
            writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "invalid token");
            return;
        }

        if (size > Protocol.MAX_FILE_SIZE || size <= 0) {
            writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "file size exceeds 50MB limit or invalid");
            return;
        }

        String safeFileName = Protocol.sanitizeFileName(rawFileName);
        String fileId = fileRegistry.generateFileId();
        File targetFile = new File(uploadDir, fileId + "_" + safeFileName);

        // Read exactly `size` bytes from stream using 8KB buffer
        byte[] buffer = new byte[Protocol.BUFFER_SIZE];
        long remaining = size;
        try (FileOutputStream fos = new FileOutputStream(targetFile);
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {
            while (remaining > 0) {
                int toRead = (int) Math.min(buffer.length, remaining);
                int read = in.read(buffer, 0, toRead);
                if (read == -1) {
                    throw new Exception("Premature end of file stream (expected " + size + " bytes)");
                }
                bos.write(buffer, 0, read);
                remaining -= read;
            }
            bos.flush();
        }

        // Register file
        FileInfo fileInfo = new FileInfo(fileId, safeFileName, size, username, room, targetFile.getAbsolutePath());
        fileRegistry.register(fileInfo);

        // Reply to client
        writer.println(Protocol.RESP_OK + Protocol.DELIMITER + fileId);

        long elapsed = System.currentTimeMillis() - startTime;
        Log.info("FileServer", String.format("[%s] Uploaded %s (%d bytes) by %s in %d ms",
                worker, safeFileName, size, username, elapsed));

        // Thread hand-off: announce file to room members via ChatServer
        String fileBroadcast = String.format("%s|%s|%s|%s|%d|%s",
                Protocol.RESP_FILE, room, fileId, username, size, safeFileName);
        chatServer.submit(() -> chatServer.broadcastToRoom(room, fileBroadcast));
    }

    private void handleDownload(String[] parts, OutputStream out, long startTime, String worker) throws Exception {
        // DOWNLOAD|token|fileId
        String token = parts[1];
        String fileId = parts[2];

        PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8);

        String username = tokenStore.validate(token);
        if (username == null) {
            writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "invalid token");
            return;
        }

        FileInfo fileInfo = fileRegistry.get(fileId);
        if (fileInfo == null) {
            writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "file not found");
            return;
        }

        File file = new File(fileInfo.path());
        if (!file.exists()) {
            writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "file missing on server");
            return;
        }

        // Send header line: OK|fileName|sizeBytes\n
        String header = String.format("%s|%s|%d\n", Protocol.RESP_OK, fileInfo.name(), file.length());
        out.write(header.getBytes(StandardCharsets.UTF_8));
        out.flush();

        // Stream raw bytes with 8KB buffer
        byte[] buffer = new byte[Protocol.BUFFER_SIZE];
        try (FileInputStream fis = new FileInputStream(file);
             BufferedInputStream bis = new BufferedInputStream(fis)) {
            int read;
            while ((read = bis.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        }

        long elapsed = System.currentTimeMillis() - startTime;
        Log.info("FileServer", String.format("[%s] Downloaded %s (%d bytes) by %s in %d ms",
                worker, fileInfo.name(), file.length(), username, elapsed));
    }

    private String readAsciiLine(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                sb.append((char) b);
            }
        }
        return sb.length() == 0 && b == -1 ? null : sb.toString();
    }
}
