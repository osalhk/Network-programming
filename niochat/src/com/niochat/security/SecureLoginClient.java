package com.niochat.security;

// Owner: Member 5, Secure Login Client | Lecture topic: TLS Sockets (SSLSocket, TrustStore)
import com.niochat.common.Config;
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

public class SecureLoginClient {
    private final String host;
    private final int port;
    private final SSLSocketFactory socketFactory;

    public SecureLoginClient(String host, int port) throws Exception {
        this.host = host;
        this.port = port;
        this.socketFactory = createSSLSocketFactory();
    }

    private SSLSocketFactory createSSLSocketFactory() throws Exception {
        String truststorePath = Config.getString("security.truststore", "certs/client-truststore.p12");
        char[] password = Config.getString("security.truststore.password", "changeit").toCharArray();

        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream(truststorePath)) {
            trustStore.load(fis, password);
        }

        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trustStore);

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, tmf.getTrustManagers(), null);
        return sslContext.getSocketFactory();
    }

    /**
     * Attempts login over TLS.
     * @return session token on success
     * @throws Exception on error or invalid credentials
     */
    public String login(String username, String password) throws Exception {
        return sendAuthRequest(Protocol.CMD_LOGIN + Protocol.DELIMITER + username + Protocol.DELIMITER + password);
    }

    /**
     * Attempts registration over TLS.
     * @return session token on success
     * @throws Exception on error or validation failure
     */
    public String register(String username, String password) throws Exception {
        return sendAuthRequest(Protocol.CMD_REGISTER + Protocol.DELIMITER + username + Protocol.DELIMITER + password);
    }

    private String sendAuthRequest(String requestLine) throws Exception {
        try (SSLSocket socket = (SSLSocket) socketFactory.createSocket(host, port)) {
            socket.setSoTimeout(10000);
            socket.startHandshake();

            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            writer.println(requestLine);
            String response = reader.readLine();

            if (response == null) {
                throw new Exception("Server closed connection without responding.");
            }

            String[] parts = Protocol.split(response, 2);
            if (Protocol.RESP_OK.equalsIgnoreCase(parts[0]) && parts.length > 1) {
                return parts[1]; // The session token
            } else if (Protocol.RESP_ERR.equalsIgnoreCase(parts[0]) && parts.length > 1) {
                throw new Exception("Authentication rejected: " + parts[1]);
            } else {
                throw new Exception("Unexpected server response: " + response);
            }
        }
    }
}
