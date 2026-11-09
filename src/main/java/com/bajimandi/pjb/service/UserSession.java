package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.ShopSettings;

import java.time.LocalDateTime;

/**
 * In-memory thread-safe session manager for the authenticated shop owner.
 * Stores runtime context such as user ID, username, and active shop settings.
 *
 * SECURITY REQUIREMENT:
 * Never stores plaintext passwords, password hashes, or sensitive credentials in memory.
 */
public class UserSession {

    private static final UserSession INSTANCE = new UserSession();

    private Long userId;
    private String username;
    private LocalDateTime loginTime;
    private LocalDateTime lastActivityTime;
    private long inactivityTimeoutMinutes = 30; // 30-minute standard inactivity lock
    private ShopSettings activeShopSettings;

    private UserSession() {
        // Private constructor for singleton
    }

    public static UserSession getInstance() {
        return INSTANCE;
    }

    /**
     * Initializes an authenticated user session upon successful login.
     *
     * @param userId   Authenticated user ID.
     * @param username Authenticated username.
     */
    public synchronized void startSession(Long userId, String username) {
        if (userId == null || username == null || username.isBlank()) {
            throw new IllegalArgumentException("User ID and username are required to establish session");
        }
        this.userId = userId;
        this.username = username;
        this.loginTime = LocalDateTime.now();
        this.lastActivityTime = LocalDateTime.now();
    }

    /**
     * Updates the last activity timestamp to prevent premature inactivity expiration.
     */
    public synchronized void touchActivity() {
        if (this.userId != null) {
            this.lastActivityTime = LocalDateTime.now();
        }
    }

    /**
     * Checks if the active session has exceeded the inactivity lock timeout.
     */
    public synchronized boolean isSessionExpired() {
        if (this.userId == null || this.lastActivityTime == null) {
            return true;
        }
        long minutesInactive = java.time.Duration.between(this.lastActivityTime, LocalDateTime.now()).toMinutes();
        return minutesInactive >= inactivityTimeoutMinutes;
    }

    public synchronized void setInactivityTimeoutMinutes(long minutes) {
        this.inactivityTimeoutMinutes = Math.max(1, minutes);
    }

    public synchronized void setLastActivityTime(LocalDateTime time) {
        this.lastActivityTime = time;
    }

    /**
     * Clears all session data upon logout or expiration.
     */
    public synchronized void clearSession() {
        this.userId = null;
        this.username = null;
        this.loginTime = null;
        this.lastActivityTime = null;
        this.activeShopSettings = null;
    }

    /**
     * Checks whether an authenticated session is currently active and not expired.
     *
     * @return true if logged in and active; false otherwise.
     */
    public synchronized boolean isAuthenticated() {
        if (this.userId == null || this.username == null) {
            return false;
        }
        if (isSessionExpired()) {
            clearSession();
            return false;
        }
        touchActivity();
        return true;
    }

    public synchronized Long getUserId() {
        return userId;
    }

    public synchronized String getUsername() {
        return username;
    }

    public synchronized LocalDateTime getLoginTime() {
        return loginTime;
    }

    public synchronized ShopSettings getActiveShopSettings() {
        return activeShopSettings;
    }

    public synchronized void setActiveShopSettings(ShopSettings activeShopSettings) {
        this.activeShopSettings = activeShopSettings;
    }
}

