package com.niochat.file;

// Owner: Member 4, Multithreaded File Server | Lecture topic: Thread Pools (ExecutorService, ThreadFactory)
import com.niochat.common.Log;
import com.niochat.security.TokenStore;
import com.niochat.server.nio.ChatServer;
import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

public class FileServer implements Runnable {
    private final int port;
    private final TokenStore tokenStore;
    private final FileRegistry fileRegistry;
    private final ChatServer chatServer;
    private final String uploadDir = "uploads";

    private ServerSocket serverSocket;
    private volatile boolean running = true;
    private ExecutorService threadPool;

    public FileServer(int port, TokenStore tokenStore, FileRegistry fileRegistry, ChatServer chatServer) {
        this.port = port;
        this.tokenStore = tokenStore;
        this.fileRegistry = fileRegistry;
        this.chatServer = chatServer;

        File dir = new File(uploadDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    @Override
    public void run() {
        // Fixed thread pool of 4 workers with named threads to demonstrate multithreading during demo
        AtomicInteger threadCounter = new AtomicInteger(1);
        ThreadFactory namedFactory = r -> new Thread(r, "file-worker-" + threadCounter.getAndIncrement());
        threadPool = Executors.newFixedThreadPool(4, namedFactory);

        try {
            serverSocket = new ServerSocket(port);
            Log.info("FileServer", "FileServer listening on port " + port + " (4 worker threads)");

            while (running && !serverSocket.isClosed()) {
                try {
                    Socket socket = serverSocket.accept();
                    threadPool.submit(new FileTransferTask(socket, tokenStore, fileRegistry, chatServer, uploadDir));
                } catch (IOException e) {
                    if (!running || serverSocket.isClosed()) {
                        break;
                    }
                    Log.error("FileServer", "File accept error: " + e.getMessage(), null);
                }
            }
        } catch (IOException e) {
            Log.error("FileServer", "Could not start FileServer: " + e.getMessage(), e);
        } finally {
            stop();
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {}
        }
        if (threadPool != null) {
            threadPool.shutdownNow();
        }
    }
}
