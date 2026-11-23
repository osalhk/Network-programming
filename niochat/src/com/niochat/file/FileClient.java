package com.niochat.file;

// Owner: Member 4, File Client | Lecture topic: Client-side TCP File Streaming & Progress Tracking
import com.niochat.common.Protocol;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class FileClient {
    private final String host;
    private final int port;

    public FileClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    /**
     * Uploads a file to the server.
     * @param file local file to upload
     * @param room target room
     * @param token authenticated session token
     * @param progressCallback percentage 0-100 progress reporter
     * @return generated fileId on success
     */
    public String upload(File file, String room, String token, Consumer<Integer> progressCallback) throws Exception {
        if (!file.exists() || !file.isFile()) {
            throw new Exception("File not found: " + file.getAbsolutePath());
        }
        long size = file.length();
        if (size > Protocol.MAX_FILE_SIZE) {
            throw new Exception("File exceeds maximum allowed size of 50MB");
        }

        try (Socket socket = new Socket(host, port)) {
            socket.setSoTimeout(30000);

            OutputStream out = socket.getOutputStream();
            InputStream in = socket.getInputStream();

            // Send control line: UPLOAD|token|room|fileName|sizeBytes\n
            String controlLine = String.format("%s|%s|%s|%s|%d\n",
                    Protocol.CMD_UPLOAD, token, room, file.getName(), size);
            out.write(controlLine.getBytes(StandardCharsets.UTF_8));
            out.flush();

            // Stream raw bytes
            byte[] buffer = new byte[Protocol.BUFFER_SIZE];
            long totalSent = 0;
            try (FileInputStream fis = new FileInputStream(file);
                 BufferedInputStream bis = new BufferedInputStream(fis)) {
                int read;
                while ((read = bis.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    totalSent += read;
                    if (progressCallback != null && size > 0) {
                        int percent = (int) ((totalSent * 100) / size);
                        progressCallback.accept(percent);
                    }
                }
                out.flush();
            }

            // Read response using custom line reader to avoid buffer issues
            String response = readLine(in);
            if (response == null) {
                throw new Exception("Server closed connection without response");
            }

            String[] parts = Protocol.split(response, 2);
            if (Protocol.RESP_OK.equalsIgnoreCase(parts[0]) && parts.length > 1) {
                return parts[1]; // fileId
            } else {
                throw new Exception("Upload failed: " + response);
            }
        }
    }

    /**
     * Downloads a file from the server.
     * @param fileId unique file ID
     * @param destination destination local file
     * @param token authenticated session token
     * @param progressCallback percentage 0-100 progress reporter
     */
    public void download(String fileId, File destination, String token, Consumer<Integer> progressCallback) throws Exception {
        try (Socket socket = new Socket(host, port)) {
            socket.setSoTimeout(30000);

            OutputStream out = socket.getOutputStream();
            InputStream in = socket.getInputStream();

            // Send control line: DOWNLOAD|token|fileId\n
            String controlLine = String.format("%s|%s|%s\n", Protocol.CMD_DOWNLOAD, token, fileId);
            out.write(controlLine.getBytes(StandardCharsets.UTF_8));
            out.flush();

            // Read response line: OK|fileName|sizeBytes\n
            // Custom line reader that does not buffer past newline so raw bytes are not lost
            String header = readLine(in);
            String[] parts = Protocol.split(header, 3);
            if (!Protocol.RESP_OK.equalsIgnoreCase(parts[0]) || parts.length < 3) {
                throw new Exception("Download failed: " + header);
            }

            long size = Long.parseLong(parts[2]);
            long totalRead = 0;
            byte[] buffer = new byte[Protocol.BUFFER_SIZE];

            try (FileOutputStream fos = new FileOutputStream(destination);
                 BufferedOutputStream bos = new BufferedOutputStream(fos)) {
                while (totalRead < size) {
                    int toRead = (int) Math.min(buffer.length, size - totalRead);
                    int read = in.read(buffer, 0, toRead);
                    if (read == -1) {
                        throw new Exception("Premature end of file stream during download");
                    }
                    bos.write(buffer, 0, read);
                    totalRead += read;
                    if (progressCallback != null && size > 0) {
                        int percent = (int) ((totalRead * 100) / size);
                        progressCallback.accept(percent);
                    }
                }
                bos.flush();
            }
        }
    }

    private String readLine(InputStream in) throws Exception {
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
        return sb.toString();
    }
}
