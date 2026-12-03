package com.niochat.client.model;

// Owner: Member 2, MVC Model - account validation | Lecture topic: Client-Side Validation Mirroring Server Rules
import java.util.regex.Pattern;

/**
 * Username/password requirements. These mirror the checks in
 * {@code com.niochat.security.UserStore} so the user gets a precise message before the
 * TLS request is even sent (the server only answers "username taken or requirements not met").
 */
public final class AccountRules {
    public static final int USERNAME_MIN = 3;
    public static final int USERNAME_MAX = 16;
    public static final int PASSWORD_MIN = 6;
    private static final Pattern USERNAME_CHARS = Pattern.compile("^[A-Za-z0-9_]+$");
    private static final Pattern ROOM_NAME = Pattern.compile("^[A-Za-z0-9_-]{1,20}$");

    private AccountRules() {}

    public static boolean usernameLengthOk(String u) {
        return u != null && u.length() >= USERNAME_MIN && u.length() <= USERNAME_MAX;
    }

    public static boolean usernameCharsOk(String u) {
        return u != null && USERNAME_CHARS.matcher(u).matches();
    }

    public static boolean passwordOk(String p) {
        return p != null && p.length() >= PASSWORD_MIN;
    }

    public static boolean passwordsMatch(String p, String confirm) {
        return p != null && !p.isEmpty() && p.equals(confirm);
    }

    /** Same rule as the NIO chat server's JOIN handler. */
    public static boolean roomNameOk(String room) {
        return room != null && ROOM_NAME.matcher(room).matches();
    }

    /** Friendly message for the first unmet requirement, or null if the account details are valid. */
    public static String registrationProblem(String username, String password, String confirm) {
        if (!usernameLengthOk(username)) {
            return "Your username must be " + USERNAME_MIN + "–" + USERNAME_MAX + " characters long.";
        }
        if (!usernameCharsOk(username)) {
            return "Your username can only contain letters, numbers and _ (no spaces or symbols).";
        }
        if (!passwordOk(password)) {
            return "Your password must be at least " + PASSWORD_MIN + " characters long.";
        }
        if (!passwordsMatch(password, confirm)) {
            return "The two passwords don't match. Please type them again.";
        }
        return null;
    }
}
