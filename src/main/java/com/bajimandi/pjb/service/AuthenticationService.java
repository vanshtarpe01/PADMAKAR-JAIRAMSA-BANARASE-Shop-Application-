package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AppUserDAO;
import com.bajimandi.pjb.dao.AppUserDAOImpl;
import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AppUser;
import com.bajimandi.pjb.util.PasswordUtil;

import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service encapsulating authentication, first-time setup, and credential management rules.
 * Enforces security policies, prevents credential leakage, and maintains audit trails.
 */
public class AuthenticationService {

    private static final Logger LOGGER = Logger.getLogger(AuthenticationService.class.getName());
    private static final AuthenticationService INSTANCE = new AuthenticationService();

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_DURATION_MS = 15 * 60 * 1000L; // 15-minute security lockout
    private static final java.util.Map<String, FailedAttemptInfo> FAILED_ATTEMPTS = new java.util.concurrent.ConcurrentHashMap<>();

    private static class FailedAttemptInfo {
        int attempts = 0;
        long lastAttemptTime = 0;
    }

    private final AppUserDAO appUserDAO;
    private final AuditLogDAO auditLogDAO;

    public AuthenticationService() {
        this(new AppUserDAOImpl(), new AuditLogDAOImpl());
    }

    public AuthenticationService(AppUserDAO appUserDAO, AuditLogDAO auditLogDAO) {
        this.appUserDAO = appUserDAO;
        this.auditLogDAO = auditLogDAO;
    }

    public static AuthenticationService getInstance() {
        return INSTANCE;
    }

    /**
     * Checks whether the application requires one-time initial owner registration.
     *
     * @return true if no owner accounts exist in `app_users`; false otherwise.
     */
    public boolean isInitialSetupRequired() {
        return !appUserDAO.hasAnyUser();
    }

    /**
     * Registers the single administrative owner account during first-time setup.
     * Public registration is disabled once an account exists.
     *
     * @param username        Proposed owner username.
     * @param password        Plaintext password.
     * @param confirmPassword Password confirmation.
     * @return The persisted AppUser.
     */
    public AppUser registerInitialOwner(String username, String password, String confirmPassword) {
        if (!isInitialSetupRequired()) {
            throw new AppException("Registration is disabled. An owner account already exists in the system.");
        }

        // Validate username
        if (username == null || username.isBlank()) {
            throw new AppException("Username cannot be empty.");
        }
        String cleanUsername = username.trim();
        if (cleanUsername.length() < 3 || cleanUsername.length() > 50) {
            throw new AppException("Username must be between 3 and 50 characters.");
        }
        if (!cleanUsername.matches("^[a-zA-Z0-9_.-]+$")) {
            throw new AppException("Username can only contain letters, numbers, underscores, and hyphens.");
        }

        // Validate password
        if (password == null || password.isBlank()) {
            throw new AppException("Password cannot be empty.");
        }
        if (!PasswordUtil.isValidPassword(password)) {
            throw new AppException("Password must be at least 10 characters long (max 100).");
        }
        if (confirmPassword == null || !password.equals(confirmPassword)) {
            throw new AppException("Password and confirmation password do not match.");
        }

        // Secure hashing
        String passwordHash = PasswordUtil.hashPassword(password);
        AppUser newUser = new AppUser(cleanUsername, passwordHash);

        AppUser created = appUserDAO.create(newUser);

        // Audit log without credentials
        auditLogDAO.logEvent(created.getUserId(), "INITIAL_OWNER_SETUP", "AUTH",
                String.valueOf(created.getUserId()),
                "Initial owner account created for username: " + cleanUsername);

        LOGGER.info("Initial owner setup completed successfully for: " + cleanUsername);
        return created;
    }

    /**
     * Authenticates the owner using username and password.
     *
     * @param username Provided username.
     * @param password Provided candidate plaintext password.
     * @return Authenticated AppUser.
     * @throws AppException with a generic message if authentication fails.
     */
    public AppUser login(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new AppException("Please enter your username.");
        }
        if (password == null || password.isBlank()) {
            throw new AppException("Please enter your password.");
        }

        String cleanUsername = username.trim();
        String lookupKey = cleanUsername.toLowerCase();

        // Check if account is temporarily locked due to repeated brute-force attempts
        FailedAttemptInfo attemptInfo = FAILED_ATTEMPTS.get(lookupKey);
        if (attemptInfo != null && attemptInfo.attempts >= MAX_FAILED_ATTEMPTS) {
            long elapsed = System.currentTimeMillis() - attemptInfo.lastAttemptTime;
            if (elapsed < LOCKOUT_DURATION_MS) {
                long remainingMins = Math.max(1, (LOCKOUT_DURATION_MS - elapsed) / 60000 + 1);
                auditLogDAO.logEvent(null, "LOGIN_LOCKED", "AUTH", cleanUsername,
                        "Login attempt rejected due to temporary lockout. Remaining: " + remainingMins + " mins.");
                throw new AppException("Too many failed login attempts. Account temporarily locked for security. Please try again in " + remainingMins + " minutes.");
            } else {
                // Lockout elapsed; reset counter
                FAILED_ATTEMPTS.remove(lookupKey);
            }
        }

        Optional<AppUser> userOpt = appUserDAO.findByUsername(cleanUsername);

        if (userOpt.isEmpty()) {
            recordFailedAttempt(lookupKey, cleanUsername);
            LOGGER.warning("Authentication failure: Username not found");
            throw new AppException("Invalid username or password.");
        }

        AppUser user = userOpt.get();

        if (!PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
            recordFailedAttempt(lookupKey, cleanUsername);
            LOGGER.warning("Authentication failure: Password mismatch for user ID " + user.getUserId());
            throw new AppException("Invalid username or password.");
        }

        // Reset failed attempt counter upon successful login
        FAILED_ATTEMPTS.remove(lookupKey);

        // Initialize in-memory session (never stores password or hash)
        UserSession.getInstance().startSession(user.getUserId(), user.getUsername());

        // Audit log
        auditLogDAO.logEvent(user.getUserId(), "LOGIN_SUCCESS", "AUTH",
                String.valueOf(user.getUserId()),
                "Successful owner login: " + user.getUsername());

        LOGGER.info("User successfully logged in: " + user.getUsername());
        return user;
    }

    /**
     * Logs out the currently authenticated user and clears the in-memory session.
     */
    public void logout() {
        UserSession session = UserSession.getInstance();
        if (session.isAuthenticated()) {
            Long userId = session.getUserId();
            String username = session.getUsername();

            auditLogDAO.logEvent(userId, "LOGOUT", "AUTH",
                    String.valueOf(userId),
                    "User logged out: " + username);

            session.clearSession();
            LOGGER.info("Owner session cleared for: " + username);
        }
    }

    /**
     * Changes the password for the specified user after verifying the current password.
     *
     * @param userId          Target user ID.
     * @param currentPassword Current plaintext password for verification.
     * @param newPassword     New plaintext password.
     * @param confirmPassword Confirmation of new password.
     */
    public void changePassword(Long userId, String currentPassword, String newPassword, String confirmPassword) {
        if (userId == null) {
            throw new AppException("User session required to change password.");
        }
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new AppException("Current password is required.");
        }
        if (newPassword == null || newPassword.isBlank()) {
            throw new AppException("New password is required.");
        }

        Optional<AppUser> userOpt = appUserDAO.findById(userId);
        if (userOpt.isEmpty()) {
            throw new AppException("User account not found.");
        }

        AppUser user = userOpt.get();

        // 1. Verify current password
        if (!PasswordUtil.verifyPassword(currentPassword, user.getPasswordHash())) {
            throw new AppException("Current password does not match.");
        }

        // 2. Validate new password
        if (!PasswordUtil.isValidPassword(newPassword)) {
            throw new AppException("New password must be at least 10 characters long.");
        }
        if (currentPassword.equals(newPassword)) {
            throw new AppException("New password cannot be identical to the current password.");
        }
        if (confirmPassword == null || !newPassword.equals(confirmPassword)) {
            throw new AppException("New password and confirm password do not match.");
        }

        // 3. Hash and persist
        String newHash = PasswordUtil.hashPassword(newPassword);
        boolean updated = appUserDAO.updatePassword(userId, newHash);
        if (!updated) {
            throw new AppException("Failed to update password in database.");
        }

        // 4. Audit event (never logging passwords or hashes)
        auditLogDAO.logEvent(userId, "PASSWORD_CHANGE", "AUTH",
                String.valueOf(userId),
                "Owner password changed successfully");

        LOGGER.info("Password successfully updated for user ID: " + userId);
    }

    private void recordFailedAttempt(String lookupKey, String displayUsername) {
        FailedAttemptInfo info = FAILED_ATTEMPTS.computeIfAbsent(lookupKey, k -> new FailedAttemptInfo());
        info.attempts++;
        info.lastAttemptTime = System.currentTimeMillis();

        auditLogDAO.logEvent(null, "LOGIN_FAILED", "AUTH", displayUsername,
                "Failed login attempt (" + info.attempts + "/" + MAX_FAILED_ATTEMPTS + ")");

        if (info.attempts >= MAX_FAILED_ATTEMPTS) {
            auditLogDAO.logEvent(null, "ACCOUNT_LOCKED", "AUTH", displayUsername,
                    "Account locked due to " + MAX_FAILED_ATTEMPTS + " consecutive failed attempts.");
        }
    }

    /**
     * Resets failed login attempts for a user (used by admin or unit tests).
     */
    public void resetFailedAttempts(String username) {
        if (username != null) {
            FAILED_ATTEMPTS.remove(username.trim().toLowerCase());
        }
    }
}

