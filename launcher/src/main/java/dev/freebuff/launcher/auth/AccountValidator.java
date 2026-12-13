package dev.freebuff.launcher.auth;

import java.util.regex.Pattern;

/**
 * Username validation shared by the Account tab and the edit dialog.
 * Minecraft's official rule: 3–16 characters, alphanumeric + underscore.
 */
public final class AccountValidator {

    private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private AccountValidator() {
    }

    /** @return true if {@code username} is a legal Minecraft name. */
    public static boolean isValid(String username) {
        return username != null && VALID.matcher(username).matches();
    }

    /**
     * @return a human-readable reason the name is invalid, or null if valid
     *         (localized by the caller through {@code Lang}).
     */
    public static String problem(String username) {
        if (username == null || username.isBlank()) {
            return "error.empty";
        }
        if (username.length() < 3) {
            return "error.tooShort";
        }
        if (username.length() > 16) {
            return "error.tooLong";
        }
        if (!username.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '_')
                || username.chars().anyMatch(c -> c > 127)) {
            return "error.badChars";
        }
        return null;
    }
}
