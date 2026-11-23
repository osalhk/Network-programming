package com.niochat.file;

// Owner: Member 4, File Registry | Lecture topic: Thread-Safe Collections (ConcurrentHashMap, AtomicLong)
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class FileRegistry {
    private final ConcurrentHashMap<String, FileInfo> files = new ConcurrentHashMap<>();
    private final AtomicLong idCounter = new AtomicLong(1000);

    public String generateFileId() {
        return "file_" + idCounter.incrementAndGet();
    }

    public void register(FileInfo fileInfo) {
        files.put(fileInfo.id(), fileInfo);
    }

    public FileInfo get(String fileId) {
        return files.get(fileId);
    }
}
