package com.bajimandi.pjb.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Utility for hashing and verifying passwords securely using the bcrypt algorithm.
 * BCrypt includes an automatic salt, configurable work factor, and protection against
 * timing attacks.
 */
public final class PasswordUtil {

    private static final int WORK_FACTOR = 12;
    public static final int MIN_PASSWORD_LENGTH = 10;
    public static final int MAX_PASSWORD_LENGTH = 100;

    private PasswordUtil() {
        // Prevent instantiation
    }

    /**
     * Hashes a plaintext password using bcrypt with a default work factor of 12.
     *
     * @param plainPassword The plain text password to hash.
     * @return The resulting bcrypt hash string (including salt and metadata).
     * @throws IllegalArgumentException if the password is null or blank.
     */
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isBlank()) {
            throw new IllegalArgumentException("Password cannot be null or blank");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(WORK_FACTOR));
    }

    /**
     * Verifies a plain text password against an existing bcrypt hash.
     * Alias for checkPassword.
     *
     * @param plainPassword  The plain text candidate password.
     * @param hashedPassword The stored bcrypt hash.
     * @return true if the password matches the hash; false otherwise.
     */
    public static boolean verifyPassword(String plainPassword, String hashedPassword) {
        return checkPassword(plainPassword, hashedPassword);
    }

    /**
     * Verifies a plain text password against an existing bcrypt hash.
     *
     * @param plainPassword  The plain text candidate password.
     * @param hashedPassword The stored bcrypt hash.
     * @return true if the password matches the hash; false otherwise.
     */
    public static boolean checkPassword(String plainPassword, String hashedPassword) {
        if (plainPassword == null || plainPassword.isBlank()) {
            return false;
        }
        if (hashedPassword == null || hashedPassword.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, hashedPassword);
        } catch (IllegalArgumentException e) {
            // Invalid hash format
            return false;
        }
    }

    /**
     * Validates whether a password satisfies the application's security policy.
     * - Minimum 10 characters
     * - Maximum 100 characters (protect against bcrypt hash DoS)
     * - Not null or whitespace
     *
     * @param password The password to check.
     * @return true if valid; false otherwise.
     */
    public static boolean isValidPassword(String password) {
        if (password == null || password.isBlank()) {
            return false;
        }
        int len = password.length();
        return len >= MIN_PASSWORD_LENGTH && len <= MAX_PASSWORD_LENGTH;
    }
}
