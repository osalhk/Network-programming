package com.niochat.common;

// Owner: Member 1, Common Logging | Lecture topic: TCP Sockets & System Observability
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Log {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    public static void info(String component, String message) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String thread = Thread.currentThread().getName();
        System.out.printf("[%s] [%s] [%s] %s%n", timestamp, thread, component, message);
    }

    public static void error(String component, String message, Throwable t) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String thread = Thread.currentThread().getName();
        System.err.printf("[%s] [%s] [%s] ERROR: %s%n", timestamp, thread, component, message);
        if (t != null) {
            t.printStackTrace(System.err);
        }
    }
}
