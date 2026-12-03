package com.niochat.client.model;

// Owner: Member 2, MVC Model - chat state | Lecture topic: Event-Driven Network Clients & the JavaFX Application Thread
import com.niochat.client.ChatClient;
import com.niochat.client.ChatListener;
import com.niochat.common.Config;
import com.niochat.common.Protocol;
import com.niochat.file.FileClient;
import com.niochat.udp.PresenceListener;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Chat state for one signed-in session: rooms and their messages, online users, file
 * transfers and connection status.
 *
 * <p>Implements {@link ChatListener}: callbacks arrive on the background {@code tcp-chat-reader}
 * thread and are moved to the JavaFX Application Thread with {@link Platform#runLater} before
 * any observable state changes. Views observe this model; controllers call its methods.</p>
 */
public class ChatModel implements ChatListener {

    public enum NoticeLevel { INFO, SUCCESS, ERROR }

    private final Session session;
    private final ChatClient chatClient;
    private final FileClient fileClient;
    private final PresenceListener presenceListener;

    private final ObservableList<Room> rooms = FXCollections.observableArrayList();
    private final Map<String, Room> roomsByName = new HashMap<>();
    private final ObservableList<String> onlineUsers = FXCollections.observableArrayList();
    private final ObservableList<FileTransfer> transfers = FXCollections.observableArrayList();
    private final ObjectProperty<Room> currentRoom = new SimpleObjectProperty<>();
    private final ObjectProperty<ConnectionState> connectionState = new SimpleObjectProperty<>(ConnectionState.CONNECTING);
    private final StringProperty statusMessage = new SimpleStringProperty("");

    private BiConsumer<String, NoticeLevel> noticeHandler = (msg, level) -> {};
    private volatile boolean shuttingDown;

    public ChatModel(Session session) {
        this.session = session;
        var info = session.serverInfo();
        int chatPort = (info != null) ? info.getChatPort() : Config.getInt("chat.port", 5000);
        int filePort = (info != null) ? info.getFilePort() : Config.getInt("file.port", 5003);
        int udpPort = (info != null) ? info.getUdpPort() : Config.getInt("udp.port", 5002);

        this.chatClient = new ChatClient(session.host(), chatPort, session.token(), this);
        this.fileClient = new FileClient(session.host(), filePort);
        // UDP presence (Member 3): updates arrive on the "udp-presence-listener" thread
        this.presenceListener = new PresenceListener(session.host(), udpPort, session.username(), session.token(),
                users -> Platform.runLater(() -> updatePresence(users)));

        // The server auto-joins everyone to the default room after AUTH
        Room general = ensureRoom(Protocol.DEFAULT_ROOM);
        general.setJoined(true);
        currentRoom.set(general);
    }

    // =====================================================================
    // Observable state (read by views / controllers)
    // =====================================================================

    public Session getSession() { return session; }
    public String getUsername() { return session.username(); }
    public ObservableList<Room> getRooms() { return rooms; }
    public ObservableList<String> getOnlineUsers() { return onlineUsers; }
    public ObservableList<FileTransfer> getTransfers() { return transfers; }
    public ReadOnlyObjectProperty<Room> currentRoomProperty() { return currentRoom; }
    public Room getCurrentRoom() { return currentRoom.get(); }
    public ReadOnlyObjectProperty<ConnectionState> connectionStateProperty() { return connectionState; }
    public ReadOnlyStringProperty statusMessageProperty() { return statusMessage; }

    /** Receives short user-facing notices (errors, finished transfers, ...) on the FX thread. */
    public void setOnNotice(BiConsumer<String, NoticeLevel> handler) {
        this.noticeHandler = handler != null ? handler : (m, l) -> {};
    }

    public boolean isOwn(String sender) {
        return session.username().equals(sender);
    }

    // =====================================================================
    // Lifecycle
    // =====================================================================

    /** Opens the TCP chat connection and starts UDP presence heartbeats. */
    public void start() {
        connect();
        presenceListener.start();
    }

    /** (Re)connects to the NIO chat server on a background thread. */
    public void connect() {
        statusMessage.set("Connecting to " + session.host() + "…");
        Thread t = new Thread(() -> {
            try {
                chatClient.connect();
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    connectionState.set(ConnectionState.OFFLINE);
                    statusMessage.set("Couldn't connect to the chat server: " + ex.getMessage());
                });
            }
        }, "chat-connect");
        t.setDaemon(true);
        t.start();
    }

    /** Stops all networking. Safe to call more than once. */
    public void shutdown() {
        if (shuttingDown) return;
        shuttingDown = true;
        try { chatClient.disconnect(); } catch (Exception ignored) {}
        try { presenceListener.stop(); } catch (Exception ignored) {}
    }

    // =====================================================================
    // Rooms
    // =====================================================================

    private Room ensureRoom(String name) {
        Room room = roomsByName.get(name);
        if (room == null) {
            room = new Room(name);
            roomsByName.put(name, room);
            rooms.add(room);
        }
        return room;
    }

    /** Shows a room, joining it on the server first if needed, and clears its unread count. */
    public void selectRoom(String name) {
        Room room = ensureRoom(name);
        if (!room.isJoined()) {
            chatClient.joinRoom(name);
            room.setJoined(true);
        }
        room.setUnread(0);
        currentRoom.set(room);
    }

    /** Joins (or creates) a room, switches to it and refreshes the server's room list. */
    public void joinRoom(String name) {
        selectRoom(name);
        chatClient.requestRooms();
    }

    public void leaveRoom(String name) {
        if (Protocol.DEFAULT_ROOM.equals(name)) return;
        Room room = roomsByName.get(name);
        if (room == null) return;
        chatClient.leaveRoom(name);
        // Switch away first so the view never ends up showing (or auto-joining) a removed room
        if (room == currentRoom.get()) {
            selectRoom(Protocol.DEFAULT_ROOM);
        }
        roomsByName.remove(name);
        rooms.remove(room);
        noticeHandler.accept("You left #" + name, NoticeLevel.INFO);
    }

    // =====================================================================
    // Messages & files
    // =====================================================================

    /** Sends a message to the current room. Returns false if it could not be sent. */
    public boolean sendMessage(String text) {
        String clean = text == null ? "" : text.trim().replace("\n", " ");
        if (clean.isEmpty()) return false;
        if (connectionState.get() != ConnectionState.ONLINE) {
            noticeHandler.accept("You're offline — the message wasn't sent.", NoticeLevel.ERROR);
            return false;
        }
        chatClient.sendMessage(currentRoom.get().getName(), clean);
        return true;
    }

    /** Uploads a file to the current room on a background thread (Member 4's file server). */
    public void upload(File file) {
        if (file.length() > Protocol.MAX_FILE_SIZE) {
            noticeHandler.accept(file.getName() + " is larger than the 50 MB limit.", NoticeLevel.ERROR);
            return;
        }
        String room = currentRoom.get().getName();
        FileTransfer transfer = new FileTransfer("Uploading " + file.getName(), true);
        transfers.add(transfer);
        Thread t = new Thread(() -> {
            try {
                fileClient.upload(file, room, session.token(), pct -> Platform.runLater(() -> transfer.setPercent(pct)));
                Platform.runLater(() -> {
                    transfers.remove(transfer);
                    noticeHandler.accept("Shared " + file.getName() + " in #" + room, NoticeLevel.SUCCESS);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    transfers.remove(transfer);
                    noticeHandler.accept("Upload failed: " + ex.getMessage(), NoticeLevel.ERROR);
                });
            }
        }, "file-upload-thread");
        t.setDaemon(true);
        t.start();
    }

    /** Downloads an announced file into {@code target} on a background thread. */
    public void download(String fileId, String fileName, File target) {
        FileTransfer transfer = new FileTransfer("Downloading " + fileName, false);
        transfers.add(transfer);
        Thread t = new Thread(() -> {
            try {
                fileClient.download(fileId, target, session.token(), pct -> Platform.runLater(() -> transfer.setPercent(pct)));
                Platform.runLater(() -> {
                    transfers.remove(transfer);
                    noticeHandler.accept("Saved to " + target.getAbsolutePath(), NoticeLevel.SUCCESS);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    transfers.remove(transfer);
                    noticeHandler.accept("Download failed: " + ex.getMessage(), NoticeLevel.ERROR);
                });
            }
        }, "file-download-thread");
        t.setDaemon(true);
        t.start();
    }

    private void addToRoom(ChatMessage msg, boolean countsAsUnread) {
        Room room = ensureRoom(msg.room());
        if (msg.kind() == ChatMessage.Kind.TEXT || msg.kind() == ChatMessage.Kind.FILE) {
            room.setJoined(true); // we only receive these for rooms we are in
        }
        room.getMessages().add(msg);
        if (countsAsUnread && room != currentRoom.get() && !isOwn(msg.sender())) {
            room.setUnread(room.getUnread() + 1);
        }
    }

    // =====================================================================
    // Presence
    // =====================================================================

    private static String userPart(String presenceEntry) {
        int at = presenceEntry.indexOf('@');
        return at > 0 ? presenceEntry.substring(0, at) : presenceEntry;
    }

    /** Presence entries look like "user@host"; the signed-in user is listed first. */
    private void updatePresence(List<String> users) {
        List<String> sorted = new ArrayList<>();
        for (String u : users) {
            String t = u.trim();
            if (!t.isEmpty() && !sorted.contains(t)) sorted.add(t);
        }
        sorted.sort((a, b) -> {
            if (isOwn(userPart(a))) return -1;
            if (isOwn(userPart(b))) return 1;
            return a.compareToIgnoreCase(b);
        });
        if (!sorted.equals(onlineUsers)) {
            onlineUsers.setAll(sorted);
        }
    }

    // =====================================================================
    // ChatListener callbacks (called on the tcp-chat-reader thread)
    // =====================================================================

    @Override
    public void onAuthenticated(String username) {
        Platform.runLater(() -> {
            connectionState.set(ConnectionState.ONLINE);
            statusMessage.set("");
            // The server auto-joins the default room; restore any other rooms after a reconnect.
            for (Room room : rooms) {
                if (room.isJoined() && !Protocol.DEFAULT_ROOM.equals(room.getName())) {
                    chatClient.joinRoom(room.getName());
                }
            }
            chatClient.requestRooms();
        });
    }

    @Override
    public void onMessageReceived(String room, String sender, long timestamp, String text) {
        Platform.runLater(() -> addToRoom(ChatMessage.text(room, sender, timestamp, text), true));
    }

    @Override
    public void onSystemMessage(String room, String text) {
        Platform.runLater(() -> addToRoom(ChatMessage.system(room, text), false));
    }

    @Override
    public void onRoomListReceived(String[] serverRooms) {
        Platform.runLater(() -> {
            for (String r : serverRooms) {
                String name = r.trim();
                if (!name.isEmpty()) ensureRoom(name);
            }
        });
    }

    @Override
    public void onFileAnnounced(String room, String fileId, String sender, long sizeBytes, String fileName) {
        Platform.runLater(() -> addToRoom(ChatMessage.file(room, fileId, sender, sizeBytes, fileName), true));
    }

    @Override
    public void onLinkPreviewReceived(String room, String url, String title) {
        Platform.runLater(() -> addToRoom(ChatMessage.linkPreview(room, url, title), false));
    }

    @Override
    public void onErrorReceived(String errorMessage) {
        Platform.runLater(() -> {
            noticeHandler.accept("Server: " + errorMessage, NoticeLevel.ERROR);
            if (errorMessage != null && errorMessage.startsWith("not in room ")) {
                Room room = roomsByName.get(errorMessage.substring("not in room ".length()).trim());
                if (room != null) room.setJoined(false);
            }
        });
    }

    @Override
    public void onDisconnected(String reason) {
        if (shuttingDown) return;
        Platform.runLater(() -> {
            connectionState.set(ConnectionState.RECONNECTING);
            statusMessage.set("Connection lost — trying to reconnect automatically…");
        });
    }
}
