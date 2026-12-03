package com.niochat.client.model;

// Owner: Member 2, MVC Model - discovery & login | Lecture topic: Blocking Network Calls off the UI Thread
import com.niochat.common.Config;
import com.niochat.security.SecureLoginClient;
import com.niochat.udp.DiscoveryClient;
import com.niochat.udp.ServerInfo;
import java.util.function.Consumer;
import javafx.application.Platform;

/**
 * Wraps UDP discovery (Member 3) and TLS login (Member 5). Each call runs on its own
 * background thread and reports back on the JavaFX Application Thread via
 * {@link Platform#runLater(Runnable)}, so controllers can update the UI directly.
 */
public class AuthModel {

    /** Broadcasts a discovery datagram; {@code onResult} receives the server or null if none answered. */
    public void discover(Consumer<ServerInfo> onResult) {
        Thread t = new Thread(() -> {
            int udpPort = Config.getInt("udp.port", 5002);
            ServerInfo found = DiscoveryClient.discoverServer(udpPort);
            Platform.runLater(() -> onResult.accept(found));
        }, "discovery-thread");
        t.setDaemon(true);
        t.start();
    }

    /** Logs in (or registers) over TLS. Exactly one of the callbacks is invoked, on the FX thread. */
    public void authenticate(String host, ServerInfo serverInfo, String username, String password,
                             boolean register, Consumer<Session> onSuccess, Consumer<String> onFailure) {
        Thread t = new Thread(() -> {
            try {
                int loginPort = (serverInfo != null) ? serverInfo.getLoginPort() : Config.getInt("login.port", 5001);
                SecureLoginClient loginClient = new SecureLoginClient(host, loginPort);
                String token = register ? loginClient.register(username, password) : loginClient.login(username, password);
                Session session = new Session(host, serverInfo, username, token);
                Platform.runLater(() -> onSuccess.accept(session));
            } catch (Exception ex) {
                String msg = friendlyError(ex, host, username);
                Platform.runLater(() -> onFailure.accept(msg));
            }
        }, "login-worker");
        t.setDaemon(true);
        t.start();
    }

    private static String friendlyError(Exception ex, String host, String username) {
        String msg = ex.getMessage();
        if (ex instanceof java.net.ConnectException) {
            return "Couldn't reach the login service at " + host + ". Is the server running?";
        }
        if (msg != null && msg.contains("username taken")) {
            // Requirements are checked locally first, so this means the name is in use
            return "The username “" + username + "” is already taken. Please choose another one.";
        }
        if (msg != null && msg.contains("invalid username or password")) {
            return "Incorrect username or password. New here? Switch to “Create account”.";
        }
        return (msg == null || msg.isBlank()) ? "Something went wrong." : msg;
    }
}
