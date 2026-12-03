package com.niochat.client.model;

// Owner: Member 2, MVC Model - one chat event | Lecture topic: Protocol Frames as Domain Objects

/**
 * One entry in a room's timeline, built from a server frame (MSG, SYS, FILE or PREVIEW).
 * Only the fields relevant to the {@link Kind} are filled in.
 */
public record ChatMessage(Kind kind, String room, String sender, long timestamp, String text,
                          String fileId, long fileSize, String fileName,
                          String url, String title) {

    public enum Kind { TEXT, SYSTEM, FILE, LINK_PREVIEW }

    public static ChatMessage text(String room, String sender, long timestamp, String text) {
        return new ChatMessage(Kind.TEXT, room, sender, timestamp, text, null, 0, null, null, null);
    }

    public static ChatMessage system(String room, String text) {
        return new ChatMessage(Kind.SYSTEM, room, null, System.currentTimeMillis(), text, null, 0, null, null, null);
    }

    public static ChatMessage file(String room, String fileId, String sender, long size, String fileName) {
        return new ChatMessage(Kind.FILE, room, sender, System.currentTimeMillis(), null, fileId, size, fileName, null, null);
    }

    public static ChatMessage linkPreview(String room, String url, String title) {
        return new ChatMessage(Kind.LINK_PREVIEW, room, null, System.currentTimeMillis(), null, null, 0, null, url, title);
    }
}
