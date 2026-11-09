package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AppUserDAO;
import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AppUser;
import com.bajimandi.pjb.model.AuditLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AuthenticationService Security & Credential Rules Tests")
class AuthenticationServiceTest {

    private AuthenticationService authService;
    private FakeAppUserDAO fakeUserDAO;
    private FakeAuditLogDAO fakeAuditDAO;

    @BeforeEach
    void setUp() {
        fakeUserDAO = new FakeAppUserDAO();
        fakeAuditDAO = new FakeAuditLogDAO();
        authService = new AuthenticationService(fakeUserDAO, fakeAuditDAO);
        UserSession.getInstance().clearSession();
    }

    @AfterEach
    void tearDown() {
        UserSession.getInstance().clearSession();
    }

    @Test
    @DisplayName("isInitialSetupRequired should return true when no accounts exist")
    void testInitialSetupDetection() {
        assertTrue(authService.isInitialSetupRequired(), "Should require initial setup when table empty");

        authService.registerInitialOwner("padmakar", "SecureMandiPass#2026", "SecureMandiPass#2026");
        assertFalse(authService.isInitialSetupRequired(), "Should not require initial setup after owner creation");
    }

    @Test
    @DisplayName("registerInitialOwner should enforce validation and single-owner restriction")
    void testRegisterOwnerValidation() {
        // 1. Rejects short password (< 10 chars)
        assertThrows(AppException.class, () ->
                authService.registerInitialOwner("padmakar", "short123", "short123"));

        // 2. Rejects mismatched confirm password
        assertThrows(AppException.class, () ->
                authService.registerInitialOwner("padmakar", "SecureMandiPass#2026", "WrongConfirmPass#2026"));

        // 3. Rejects invalid username
        assertThrows(AppException.class, () ->
                authService.registerInitialOwner("pa", "SecureMandiPass#2026", "SecureMandiPass#2026"));

        // 4. Successful registration
        AppUser created = authService.registerInitialOwner("padmakar", "SecureMandiPass#2026", "SecureMandiPass#2026");
        assertNotNull(created);
        assertEquals("padmakar", created.getUsername());
        assertNotNull(created.getPasswordHash());

        // 5. Subsequent registration must be rejected (single-owner rule)
        assertThrows(AppException.class, () ->
                authService.registerInitialOwner("intruder", "AnotherSecurePass#2026", "AnotherSecurePass#2026"));
    }

    @Test
    @DisplayName("login should authenticate valid credentials and reject invalid attempts")
    void testLoginFlow() {
        authService.registerInitialOwner("padmakar", "MandiOwnerPass#789", "MandiOwnerPass#789");

        // 1. Successful login
        AppUser loggedIn = authService.login("padmakar", "MandiOwnerPass#789");
        assertNotNull(loggedIn);
        assertTrue(UserSession.getInstance().isAuthenticated());
        assertEquals("padmakar", UserSession.getInstance().getUsername());

        // 2. Logout clears session
        authService.logout();
        assertFalse(UserSession.getInstance().isAuthenticated());

        // 3. Incorrect password throws generic error
        AppException passEx = assertThrows(AppException.class, () ->
                authService.login("padmakar", "IncorrectPassword123"));
        assertEquals("Invalid username or password.", passEx.getMessage());

        // 4. Non-existent username throws generic error
        AppException userEx = assertThrows(AppException.class, () ->
                authService.login("unknown_user", "MandiOwnerPass#789"));
        assertEquals("Invalid username or password.", userEx.getMessage());
    }

    @Test
    @DisplayName("changePassword should verify current password and enforce new policy")
    void testChangePasswordFlow() {
        AppUser owner = authService.registerInitialOwner("padmakar", "InitialPassword#123", "InitialPassword#123");
        Long userId = owner.getUserId();

        // 1. Wrong current password
        assertThrows(AppException.class, () ->
                authService.changePassword(userId, "WrongCurrentPass#123", "BrandNewPassword#456", "BrandNewPassword#456"));

        // 2. New password identical to current
        assertThrows(AppException.class, () ->
                authService.changePassword(userId, "InitialPassword#123", "InitialPassword#123", "InitialPassword#123"));

        // 3. New password under 10 chars
        assertThrows(AppException.class, () ->
                authService.changePassword(userId, "InitialPassword#123", "short", "short"));

        // 4. Mismatched confirm password
        assertThrows(AppException.class, () ->
                authService.changePassword(userId, "InitialPassword#123", "BrandNewPassword#456", "DifferentConfirm#456"));

        // 5. Successful password change
        assertDoesNotThrow(() ->
                authService.changePassword(userId, "InitialPassword#123", "BrandNewPassword#456", "BrandNewPassword#456"));

        // 6. Old password no longer works
        assertThrows(AppException.class, () ->
                authService.login("padmakar", "InitialPassword#123"));

        // 7. New password works
        AppUser updated = authService.login("padmakar", "BrandNewPassword#456");
        assertNotNull(updated);
        assertTrue(UserSession.getInstance().isAuthenticated());
    }

    @Test
    @DisplayName("Repeated failed logins trigger temporary security lockout after 5 attempts")
    void testAccountLockoutAfterMaxFailedAttempts() {
        authService.registerInitialOwner("lockout_test", "CorrectPassword#123", "CorrectPassword#123");
        authService.resetFailedAttempts("lockout_test");

        // Fail 4 times
        for (int i = 1; i <= 4; i++) {
            final int attemptNum = i;
            assertThrows(AppException.class, () -> authService.login("lockout_test", "WrongPassword#" + attemptNum));
        }

        // 5th failed attempt
        assertThrows(AppException.class, () -> authService.login("lockout_test", "WrongPassword#5"));

        // 6th attempt (even with correct password) must be rejected with lockout message
        AppException lockEx = assertThrows(AppException.class, () ->
                authService.login("lockout_test", "CorrectPassword#123"));
        assertTrue(lockEx.getMessage().contains("Too many failed login attempts") || lockEx.getMessage().contains("locked"));

        // Reset
        authService.resetFailedAttempts("lockout_test");
        assertDoesNotThrow(() -> authService.login("lockout_test", "CorrectPassword#123"));
    }

    // --- Fake DAOs for in-memory testing ---

    private static class FakeAppUserDAO implements AppUserDAO {
        private final Map<Long, AppUser> byId = new HashMap<>();
        private final Map<String, AppUser> byUsername = new HashMap<>();
        private long idSequence = 1L;

        @Override
        public boolean hasAnyUser() {
            return !byId.isEmpty();
        }

        @Override
        public int getUserCount() {
            return byId.size();
        }

        @Override
        public Optional<AppUser> findById(Long userId) {
            return Optional.ofNullable(byId.get(userId));
        }

        @Override
        public Optional<AppUser> findByUsername(String username) {
            return Optional.ofNullable(byUsername.get(username));
        }

        @Override
        public AppUser create(AppUser user) {
            user.setUserId(idSequence++);
            byId.put(user.getUserId(), user);
            byUsername.put(user.getUsername(), user);
            return user;
        }

        @Override
        public boolean updatePassword(Long userId, String newPasswordHash) {
            AppUser user = byId.get(userId);
            if (user != null) {
                user.setPasswordHash(newPasswordHash);
                return true;
            }
            return false;
        }
    }

    private static class FakeAuditLogDAO implements AuditLogDAO {
        @Override
        public void log(AuditLog auditLog) {}

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {}
    }
}

