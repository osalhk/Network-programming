package com.niochat.addressing;

// Owner: Member 3, Link Preview Service | Lecture topic: URLs, HTTP Connections & SSRF Addressing Security
import com.niochat.common.Config;
import com.niochat.common.Log;
import com.niochat.common.Protocol;
import com.niochat.server.nio.ChatServer;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LinkPreviewService {
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE_PATTERN = Pattern.compile("<title>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    // Small 2-thread pool dedicated to URL fetching so the NIO thread is never blocked
    private static final ExecutorService previewPool = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "link-preview-worker");
        t.setDaemon(true);
        return t;
    });

    /**
     * Submits a link preview task if a URL is found in the message text.
     */
    public static void submit(String room, String messageText, ChatServer chatServer) {
        Matcher matcher = URL_PATTERN.matcher(messageText);
        if (matcher.find()) {
            String urlStr = matcher.group();
            previewPool.submit(() -> fetchAndBroadcastPreview(room, urlStr, chatServer));
        }
    }

    private static void fetchAndBroadcastPreview(String room, String urlStr, ChatServer chatServer) {
        try {
            URI uri = URI.create(urlStr);
            URL url = uri.toURL();

            // Addressing & Security Check: SSRF Guard (Member 3)
            boolean allowPrivate = Config.getBoolean("linkpreview.allowPrivate", false);
            InetAddress address = InetAddress.getByName(url.getHost());

            if (!allowPrivate) {
                if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()) {
                    Log.info("LinkPreview", "SSRF protection blocked private address: " + address);
                    return;
                }
            }

            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(3000); // 3s connect timeout
            conn.setReadTimeout(3000);    // 3s read timeout
            conn.setRequestProperty("User-Agent", "NIO-Chat-Preview-Bot/1.0");
            conn.setInstanceFollowRedirects(true);

            int responseCode = conn.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                return;
            }

            String contentType = conn.getContentType();
            if (contentType != null && !contentType.toLowerCase().contains("text/html")) {
                return; // Only parse HTML for title tags
            }

            // Read at most 64 KB to extract title
            StringBuilder html = new StringBuilder();
            try (InputStream in = conn.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                char[] buffer = new char[4096];
                int totalChars = 0;
                int read;
                while ((read = reader.read(buffer)) != -1 && totalChars < 65536) {
                    html.append(buffer, 0, read);
                    totalChars += read;
                    if (html.indexOf("</title>") != -1 || html.indexOf("</TITLE>") != -1) {
                        break;
                    }
                }
            }

            Matcher titleMatcher = TITLE_PATTERN.matcher(html);
            if (titleMatcher.find()) {
                String rawTitle = titleMatcher.group(1).trim();
                // Clean up title: replace pipes and newlines to preserve protocol framing
                String cleanTitle = rawTitle.replace("\r", " ").replace("\n", " ").replace("|", "-").replaceAll("\\s+", " ");
                if (cleanTitle.length() > 100) {
                    cleanTitle = cleanTitle.substring(0, 97) + "...";
                }

                if (!cleanTitle.isEmpty()) {
                    String previewMsg = String.format("%s|%s|%s|%s",
                            Protocol.RESP_PREVIEW, room, urlStr, cleanTitle);
                    // Safe thread hand-off to NIO thread
                    chatServer.broadcastToRoom(room, previewMsg);
                }
            }
        } catch (Exception e) {
            // Non-critical; ignore network or parsing failures
            Log.info("LinkPreview", "Could not fetch preview for " + urlStr + ": " + e.getMessage());
        }
    }
}
