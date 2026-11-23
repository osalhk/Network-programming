package com.niochat.addressing;

// Owner: Member 3, Host Resolution | Lecture topic: Host Addressing & Reverse DNS Lookups (InetAddress)
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.channels.SocketChannel;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class HostInfo {
    // Dedicated small thread pool to avoid blocking the single NIO selector thread during reverse DNS lookups
    private static final ExecutorService dnsThreadPool = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "dns-lookup-worker");
        t.setDaemon(true);
        return t;
    });

    /**
     * Resolves the hostname asynchronously and executes callback with hostname or IP string.
     */
    public static void resolveHostAsync(SocketChannel channel, Consumer<String> callback) {
        dnsThreadPool.submit(() -> {
            try {
                InetSocketAddress socketAddress = (InetSocketAddress) channel.getRemoteAddress();
                if (socketAddress != null) {
                    InetAddress address = socketAddress.getAddress();
                    // getHostName() triggers a reverse DNS lookup
                    String hostName = address.getHostName();
                    callback.accept(hostName);
                    return;
                }
            } catch (Exception ignored) {}
            callback.accept("unknown");
        });
    }
}
