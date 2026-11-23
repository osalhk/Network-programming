package com.niochat.security;

// Owner: Member 5, Secure Login Server | Lecture topic: Secure Sockets (SSLServerSocket, TLS Handshake)
import com.niochat.common.Config;
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;

public class SecureLoginServer implements Runnable {
    private final int port;
    private final UserStore userStore;
    private final TokenStore tokenStore;
    private final ExecutorService threadPool = Executors.newCachedThreadPool();
    private volatile boolean running = true;
    private SSLServerSocket serverSocket;

    public SecureLoginServer(int port, UserStore userStore, TokenStore tokenStore) {
        this.port = port;
        this.userStore = userStore;
        this.tokenStore = tokenStore;
    }

    private SSLServerSocket createSSLServerSocket() throws Exception {
        String keystorePath = Config.getString("security.keystore", "certs/server.p12");
        char[] password = Config.getString("security.keystore.password", "changeit").toCharArray();

        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream(keystorePath)) {
            keyStore.load(fis, password);
        }

        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, password);

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(kmf.getKeyManagers(), null, null);

        SSLServerSocketFactory ssf = sslContext.getServerSocketFactory();
        SSLServerSocket ss = (SSLServerSocket) ssf.createServerSocket(port);
        // Explicitly enable TLS 1.3 and TLS 1.2
        ss.setEnabledProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
        return ss;
    }

    @Override
    public void run() {
        try {
            serverSocket = createSSLServerSocket();
            Log.info("SecureLoginServer", "TLS Login Server listening on port " + port);

            while (running && !serverSocket.isClosed()) {
                try {
                    SSLSocket clientSocket = (SSLSocket) serverSocket.accept();
                    threadPool.submit(() -> handleClient(clientSocket));
                } catch (Exception e) {
                    if (!running || serverSocket.isClosed()) {
                        break;
                    }
                    Log.error("SecureLoginServer", "Accept error: " + e.getMessage(), null);
                }
            }
        } catch (Exception e) {
            Log.error("SecureLoginServer", "Failed to start TLS server: " + e.getMessage(), e);
        } finally {
            stop();
        }
    }

    private void handleClient(SSLSocket socket) {
        try (socket) {
            socket.setSoTimeout(10000); // 10s read timeout
            socket.startHandshake();

            // Log negotiated protocol and cipher suite
            String protocol = socket.getSession().getProtocol();
            String cipher = socket.getSession().getCipherSuite();
            Log.info("SecureLoginServer", String.format("TLS handshake complete from %s [Protocol: %s, Cipher: %s]",
                    socket.getRemoteSocketAddress(), protocol, cipher));

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            String line = reader.readLine();
            if (line == null) {
                return;
            }

            if (line.length() > Protocol.MAX_LINE_LENGTH) {
                writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "line too long");
                return;
            }

            String[] parts = Protocol.split(line, 3);
            String cmd = parts[0];

            if (Protocol.CMD_LOGIN.equalsIgnoreCase(cmd) && parts.length == 3) {
                String username = parts[1];
                String password = parts[2];
                if (userStore.authenticate(username, password)) {
                    String token = tokenStore.issue(username);
                    Log.info("SecureLoginServer", "User authenticated: " + username);
                    writer.println(Protocol.RESP_OK + Protocol.DELIMITER + token);
                } else {
                    Log.info("SecureLoginServer", "Authentication failed for: " + username);
                    writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "invalid username or password");
                }
            } else if (Protocol.CMD_REGISTER.equalsIgnoreCase(cmd) && parts.length == 3) {
                String username = parts[1];
                String password = parts[2];
                if (userStore.register(username, password)) {
                    String token = tokenStore.issue(username);
                    Log.info("SecureLoginServer", "User registered: " + username);
                    writer.println(Protocol.RESP_OK + Protocol.DELIMITER + token);
                } else {
                    Log.info("SecureLoginServer", "Registration failed for: " + username);
                    writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "username taken or requirements not met");
                }
            } else {
                writer.println(Protocol.RESP_ERR + Protocol.DELIMITER + "unknown or malformed command");
            }
        } catch (Exception e) {
            Log.error("SecureLoginServer", "Client handling error: " + e.getMessage(), null);
        }
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (Exception ignored) {}
        }
        threadPool.shutdownNow();
    }
}
