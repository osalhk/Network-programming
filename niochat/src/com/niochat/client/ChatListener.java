package com.niochat.client;

// Owner: Member 2, Chat Event Listener Interface | Lecture topic: Event-Driven Client Architecture
public interface ChatListener {
    void onAuthenticated(String username);
    void onMessageReceived(String room, String sender, long timestamp, String text);
    void onSystemMessage(String room, String text);
    void onRoomListReceived(String[] rooms);
    void onFileAnnounced(String room, String fileId, String sender, long sizeBytes, String fileName);
    void onLinkPreviewReceived(String room, String url, String title);
    void onErrorReceived(String errorMessage);
    void onDisconnected(String reason);
}
