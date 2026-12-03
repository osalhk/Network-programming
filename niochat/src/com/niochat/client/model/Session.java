package com.niochat.client.model;

// Owner: Member 2, MVC Model - authenticated session | Lecture topic: Token-Based Session State
import com.niochat.udp.ServerInfo;

/**
 * Result of a successful TLS login: where to connect and which token to present.
 * {@code serverInfo} is null when the host was typed manually instead of discovered via UDP.
 */
public record Session(String host, ServerInfo serverInfo, String username, String token) {
}
