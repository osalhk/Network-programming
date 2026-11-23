package com.niochat.common;

// Owner: Member 1, Wire Protocol Definitions | Lecture topic: Network Protocols & Framing
public class Protocol {
    public static final int MAX_LINE_LENGTH = 8192;
    public static final String DELIMITER = "|";
    public static final String REGEX_DELIMITER = "\\|";

    // Standard Room
    public static final String DEFAULT_ROOM = "general";

    // Login Service (Port 5001)
    public static final String CMD_LOGIN = "LOGIN";
    public static final String CMD_REGISTER = "REGISTER";
    public static final String RESP_OK = "OK";
    public static final String RESP_ERR = "ERR";

    // Chat Service (Port 5000)
    public static final String CMD_AUTH = "AUTH";
    public static final String CMD_JOIN = "JOIN";
    public static final String CMD_LEAVE = "LEAVE";
    public static final String CMD_MSG = "MSG";
    public static final String CMD_ROOMS = "ROOMS";
    public static final String CMD_PING = "PING";
    public static final String CMD_PONG = "PONG";
    public static final String CMD_QUIT = "QUIT";

    public static final String RESP_SYS = "SYS";
    public static final String RESP_FILE = "FILE";
    public static final String RESP_PREVIEW = "PREVIEW";

    // UDP Service (Port 5002)
    public static final String UDP_DISCOVER = "NIOCHAT_DISCOVER";
    public static final String UDP_HERE = "NIOCHAT_HERE";
    public static final String UDP_PRESENCE_SUB = "PRESENCE_SUB";
    public static final String UDP_PRESENCE = "PRESENCE";

    // File Service (Port 5003)
    public static final String CMD_UPLOAD = "UPLOAD";
    public static final String CMD_DOWNLOAD = "DOWNLOAD";

    public static final long MAX_FILE_SIZE = 50L * 1024 * 1024; // 50 MB
    public static final int BUFFER_SIZE = 8192; // 8 KB

    /**
     * Splits a protocol message line by the delimiter '|'.
     * @param line full input line (without trailing newline)
     * @param limit maximum number of tokens to extract
     * @return array of split tokens
     */
    public static String[] split(String line, int limit) {
        if (line == null) {
            return new String[0];
        }
        return line.split(REGEX_DELIMITER, limit);
    }

    /**
     * Sanitizes file names to prevent directory traversal attacks.
     */
    public static String sanitizeFileName(String fileName) {
        if (fileName == null) {
            return "unnamed_file";
        }
        // Remove path elements
        String clean = fileName.replace('\\', '/');
        int lastSlash = clean.lastIndexOf('/');
        if (lastSlash >= 0) {
            clean = clean.substring(lastSlash + 1);
        }
        clean = clean.replace("..", "_").trim();
        return clean.isEmpty() ? "unnamed_file" : clean;
    }
}
