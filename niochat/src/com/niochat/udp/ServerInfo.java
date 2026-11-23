package com.niochat.udp;

// Owner: Member 3, Server Info Model | Lecture topic: UDP Datagrams & Service Discovery
public class ServerInfo {
    private final String host;
    private final int chatPort;
    private final int loginPort;
    private final int filePort;
    private final String serverName;

    public ServerInfo(String host, int chatPort, int loginPort, int filePort, String serverName) {
        this.host = host;
        this.chatPort = chatPort;
        this.loginPort = loginPort;
        this.filePort = filePort;
        this.serverName = serverName;
    }

    public String getHost() {
        return host;
    }

    public int getChatPort() {
        return chatPort;
    }

    public int getLoginPort() {
        return loginPort;
    }

    public int getFilePort() {
        return filePort;
    }

    public int getUdpPort() {
        return 5002;
    }

    public String getServerName() {
        return serverName;
    }

    @Override
    public String toString() {
        return String.format("%s (%s - Chat:%d, TLS:%d, File:%d)", serverName, host, chatPort, loginPort, filePort);
    }
}
