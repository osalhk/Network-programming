package com.niochat.security;

// Owner: Member 5, User Storage & Password Hashing | Lecture topic: Password Security & Cryptography (PBKDF2)
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class UserStore {
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 65536;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_BYTES = 16;

    private final File userFile;
    private final SecureRandom secureRandom = new SecureRandom();
    // Cache: username -> UserRecord
    private final ConcurrentHashMap<String, UserRecord> userCache = new ConcurrentHashMap<>();

    private static class UserRecord {
        final String username;
        final byte[] salt;
        final byte[] hash;

        UserRecord(String username, byte[] salt, byte[] hash) {
            this.username = username;
            this.salt = salt;
            this.hash = hash;
        }
    }

    public UserStore(String filePath) {
        this.userFile = new File(filePath);
        File parent = userFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        loadUsers();
        seedDefaultUsersIfEmpty();
    }

    private synchronized void loadUsers() {
        if (!userFile.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(userFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(":");
                if (parts.length == 3) {
                    String username = parts[0];
                    byte[] salt = Base64.getDecoder().decode(parts[1]);
                    byte[] hash = Base64.getDecoder().decode(parts[2]);
                    userCache.put(username, new UserRecord(username, salt, hash));
                }
            }
        } catch (IOException e) {
            System.err.println("Warning: failed to read user file: " + e.getMessage());
        }
    }

    private void seedDefaultUsersIfEmpty() {
        if (userCache.isEmpty()) {
            register("alice", "alice123");
            register("bob", "bob123");
            register("carol", "carol123");
        }
    }

    /**
     * Registers a new user.
     * Username: 3 to 16 characters [A-Za-z0-9_]
     * Password: at least 6 characters
     */
    public synchronized boolean register(String username, String password) {
        if (username == null || !username.matches("^[A-Za-z0-9_]{3,16}$")) {
            return false;
        }
        if (password == null || password.length() < 6) {
            return false;
        }
        if (userCache.containsKey(username)) {
            return false;
        }

        byte[] salt = new byte[SALT_BYTES];
        secureRandom.nextBytes(salt);
        byte[] hash = hashPassword(password.toCharArray(), salt);

        UserRecord record = new UserRecord(username, salt, hash);
        userCache.put(username, record);

        // Append to file
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(userFile, StandardCharsets.UTF_8, true))) {
            writer.write(username + ":" + Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hash));
            writer.newLine();
        } catch (IOException e) {
            System.err.println("Failed to persist user: " + e.getMessage());
            return false;
        }
        return true;
    }

    /**
     * Authenticates user with PBKDF2 hash comparison using constant-time comparison.
     */
    public boolean authenticate(String username, String password) {
        if (username == null || password == null) {
            return false;
        }
        UserRecord record = userCache.get(username);
        if (record == null) {
            return false;
        }
        byte[] computedHash = hashPassword(password.toCharArray(), record.salt);
        // MessageDigest.isEqual prevents timing attacks
        return MessageDigest.isEqual(record.hash, computedHash);
    }

    private byte[] hashPassword(char[] password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new RuntimeException("PBKDF2 hashing failed", e);
        }
    }
}
