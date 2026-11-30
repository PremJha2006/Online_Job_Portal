package com.jobportal.security;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe session and password-reset token manager using cryptographically random tokens.
 */
public class SessionManager {
    private static final long SESSION_TTL_SECONDS = 8 * 3600L; // 8 hours
    private static final long RESET_TTL_SECONDS = 900L; // 15 minutes

    private final SecureRandom random = new SecureRandom();
    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();
    private final Map<String, ResetTokenInfo> resetTokens = new ConcurrentHashMap<>();

    public static class SessionInfo {
        private final String token;
        private final String userId;
        private final Instant expiresAt;

        public SessionInfo(String token, String userId, Instant expiresAt) {
            this.token = token;
            this.userId = userId;
            this.expiresAt = expiresAt;
        }

        public String getToken() { return token; }
        public String getUserId() { return userId; }
        public Instant getExpiresAt() { return expiresAt; }
        public boolean isExpired() { return Instant.now().isAfter(expiresAt); }
    }

    public static class ResetTokenInfo {
        private final String userId;
        private final Instant expiresAt;

        public ResetTokenInfo(String userId, Instant expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }

        public String getUserId() { return userId; }
        public boolean isExpired() { return Instant.now().isAfter(expiresAt); }
    }

    public String createSession(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId cannot be empty");
        }
        String token = generateToken(32);
        sessions.put(token, new SessionInfo(token, userId, Instant.now().plusSeconds(SESSION_TTL_SECONDS)));
        return token;
    }

    public String getUserIdForToken(String token) {
        if (token == null || token.isBlank()) return null;
        SessionInfo info = sessions.get(token.trim());
        if (info == null) return null;
        if (info.isExpired()) {
            sessions.remove(token.trim());
            return null;
        }
        return info.getUserId();
    }

    public void invalidateSession(String token) {
        if (token != null) {
            sessions.remove(token.trim());
        }
    }

    public void invalidateUserSessions(String userId) {
        if (userId == null) return;
        sessions.entrySet().removeIf(entry -> userId.equals(entry.getValue().getUserId()));
    }

    public String createPasswordResetToken(String userId) {
        String token = generateToken(24);
        resetTokens.put(token, new ResetTokenInfo(userId, Instant.now().plusSeconds(RESET_TTL_SECONDS)));
        return token;
    }

    public String consumePasswordResetToken(String token) {
        if (token == null || token.isBlank()) return null;
        ResetTokenInfo info = resetTokens.remove(token.trim());
        if (info == null || info.isExpired()) {
            return null;
        }
        return info.getUserId();
    }

    public int cleanupExpiredTokens() {
        int before = sessions.size() + resetTokens.size();
        sessions.entrySet().removeIf(e -> e.getValue().isExpired());
        resetTokens.entrySet().removeIf(e -> e.getValue().isExpired());
        int after = sessions.size() + resetTokens.size();
        return Math.max(0, before - after);
    }

    public int getActiveSessionCount() {
        cleanupExpiredTokens();
        return sessions.size();
    }

    private String generateToken(int numBytes) {
        byte[] bytes = new byte[numBytes];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
