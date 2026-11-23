package com.niochat.file;

// Owner: Member 4, File Metadata Record | Lecture topic: Thread-Safe State & File Management
public record FileInfo(
        String id,
        String name,
        long size,
        String uploader,
        String room,
        String path
) {}
