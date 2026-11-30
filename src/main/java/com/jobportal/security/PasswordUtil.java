package com.jobportal.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

/**
 * Secure password hashing and verification utility using PBKDF2WithHmacSHA256
 * with per-user cryptographically random salts and constant-time comparison.
 */
public final class PasswordUtil {
    public static final String ALGORITHM_ID = "pbkdf2_sha256";
    public static final String JCA_ALGORITHM = "PBKDF2WithHmacSHA256";
    public static final int DEFAULT_ITERATIONS = 65536;
    public static final int SALT_BYTES = 16;
    public static final int KEY_BITS = 256;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PasswordUtil() {}

    /**
     * Validates password strength before registration or password updates.
     * Returns null when valid, or a descriptive validation message otherwise.
     */
    public static String validateStrength(String password) {
        if (password == null || password.isBlank()) {
            return "Password is required.";
        }
        if (password.length() < 8) {
            return "Password must be at least 8 characters long.";
        }
        if (password.length() > 128) {
            return "Password must not exceed 128 characters.";
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : password.toCharArray()) {
            if (Character.isLetter(c)) hasLetter = true;
            if (Character.isDigit(c)) hasDigit = true;
        }
        if (!hasLetter || !hasDigit) {
            return "Password must include at least one letter and one number.";
        }
        return null;
    }

    /**
     * Hashes a raw password using PBKDF2WithHmacSHA256 with a unique 16-byte random salt.
     * Format: pbkdf2_sha256$<iterations>$<base64_salt>$<base64_hash>
     */
    public static String hashPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be null or empty.");
        }
        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        byte[] derived = pbkdf2(rawPassword.toCharArray(), salt, DEFAULT_ITERATIONS, KEY_BITS);
        return ALGORITHM_ID + "$" + DEFAULT_ITERATIONS + "$"
            + Base64.getEncoder().encodeToString(salt) + "$"
            + Base64.getEncoder().encodeToString(derived);
    }

    /**
     * Verifies a candidate password against a stored PBKDF2 hash, legacy unsalted SHA-256 hex,
     * or legacy plaintext record using constant-time comparison.
     */
    public static boolean verifyPassword(String rawPassword, String storedValue) {
        if (rawPassword == null || storedValue == null || storedValue.isEmpty()) {
            return false;
        }
        if (storedValue.startsWith(ALGORITHM_ID + "$")) {
            return verifyPbkdf2(rawPassword, storedValue);
        }
        if (isLegacyUnsaltedSha256(storedValue)) {
            String hex = sha256Hex(rawPassword);
            return MessageDigest.isEqual(
                hex.getBytes(StandardCharsets.UTF_8),
                storedValue.toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        }
        // Legacy plaintext fallback for safe one-time migration without locking out existing accounts
        return MessageDigest.isEqual(
            rawPassword.getBytes(StandardCharsets.UTF_8),
            storedValue.getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Returns true if the stored password is not in the current PBKDF2 format or uses fewer iterations.
     */
    public static boolean needsRehash(String storedValue) {
        if (storedValue == null || !storedValue.startsWith(ALGORITHM_ID + "$")) {
            return true;
        }
        String[] parts = storedValue.split("\\$");
        if (parts.length != 4) {
            return true;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            return iterations < DEFAULT_ITERATIONS;
        } catch (NumberFormatException e) {
            return true;
        }
    }

    private static boolean verifyPbkdf2(String rawPassword, String storedValue) {
        String[] parts = storedValue.split("\\$");
        if (parts.length != 4) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[3]);
            byte[] actualHash = pbkdf2(rawPassword.toCharArray(), salt, iterations, expectedHash.length * 8);
            return MessageDigest.isEqual(actualHash, expectedHash);
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyBits) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyBits);
            SecretKeyFactory skf = SecretKeyFactory.getInstance(JCA_ALGORITHM);
            return skf.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 hashing unavailable", e);
        }
    }

    /**
     * Package-private helper used strictly by tests to simulate legacy unsalted SHA-256 hashes for migration tests.
     */
    public static String legacyUnsaltedSha256ForMigrationTest(String rawPassword) {
        return sha256Hex(rawPassword);
    }

    private static boolean isLegacyUnsaltedSha256(String value) {
        if (value.length() != 64) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) return false;
        }
        return true;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
