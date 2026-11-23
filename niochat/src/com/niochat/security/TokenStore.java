package com.niochat.security;

// Owner: Member 5, Token Store | Lecture topic: Session Management & Cryptographic Tokens
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class TokenStore {
    private static final int TOKEN_BYTES = 32;
    private static final long DEFAULT_EXPIRY_MS = 12 * 60 * 60 * 1000L; // 12 hours
    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentHashMap<String, TokenInfo> tokenMap = new ConcurrentHashMap<>();

    private static class TokenInfo {
        final String username;
        final long expiresAt;

        TokenInfo(String username, long expiresAt) {
            this.username = username;
            this.expiresAt = expiresAt;
        }
    }

    /**
     * Issues a cryptographically secure Base64-URL token for the given username.
     */
    public String issue(String username) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        long expiresAt = System.currentTimeMillis() + DEFAULT_EXPIRY_MS;
        tokenMap.put(token, new TokenInfo(username, expiresAt));
        return token;
    }

    /**
     * Validates the token. Returns username if valid, null if expired or invalid.
     */
    public String validate(String token) {
        if (token == null) {
            return null;
        }
        TokenInfo info = tokenMap.get(token);
        if (info == null) {
            return null;
        }
        if (System.currentTimeMillis() > info.expiresAt) {
            tokenMap.remove(token);
            return null;
        }
        return info.username;
    }

    /**
     * Revokes a token (e.g. on logout or disconnect).
     */
    public void revoke(String token) {
        if (token != null) {
            tokenMap.remove(token);
        }
    }
}
