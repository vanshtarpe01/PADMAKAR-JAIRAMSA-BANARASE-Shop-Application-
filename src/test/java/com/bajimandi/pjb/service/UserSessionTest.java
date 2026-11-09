package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.ShopSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("UserSession In-Memory Security & Lifecycle Tests")
class UserSessionTest {

    private UserSession session;

    @BeforeEach
    void setUp() {
        session = UserSession.getInstance();
        session.clearSession();
    }

    @AfterEach
    void tearDown() {
        session.clearSession();
    }

    @Test
    @DisplayName("UserSession should be initially unauthenticated")
    void testInitialState() {
        assertFalse(session.isAuthenticated());
        assertNull(session.getUserId());
        assertNull(session.getUsername());
        assertNull(session.getLoginTime());
        assertNull(session.getActiveShopSettings());
    }

    @Test
    @DisplayName("startSession should authenticate user and set runtime context")
    void testStartSession() {
        session.startSession(101L, "padmakar_banarase");

        assertTrue(session.isAuthenticated());
        assertEquals(101L, session.getUserId());
        assertEquals("padmakar_banarase", session.getUsername());
        assertNotNull(session.getLoginTime());
    }

    @Test
    @DisplayName("clearSession should erase all credentials and context upon logout")
    void testClearSession() {
        session.startSession(101L, "padmakar");
        assertTrue(session.isAuthenticated());

        session.clearSession();
        assertFalse(session.isAuthenticated());
        assertNull(session.getUserId());
        assertNull(session.getUsername());
        assertNull(session.getLoginTime());
    }

    @Test
    @DisplayName("startSession should reject null or blank parameters")
    void testStartSessionValidation() {
        assertThrows(IllegalArgumentException.class, () -> session.startSession(null, "user"));
        assertThrows(IllegalArgumentException.class, () -> session.startSession(1L, null));
        assertThrows(IllegalArgumentException.class, () -> session.startSession(1L, "   "));
    }

    @Test
    @DisplayName("UserSession should hold active shop settings")
    void testActiveShopSettings() {
        ShopSettings settings = new ShopSettings();
        settings.setShopName("Padmakar Jairamsa Banarase Shop");
        session.setActiveShopSettings(settings);

        assertEquals("Padmakar Jairamsa Banarase Shop", session.getActiveShopSettings().getShopName());
    }

    @Test
    @DisplayName("Session should expire and clear after inactivity timeout exceeds threshold")
    void testSessionInactivityExpiration() {
        session.startSession(101L, "padmakar");
        session.setInactivityTimeoutMinutes(1);
        assertTrue(session.isAuthenticated());

        // Simulate 2 minutes of inactivity
        session.setLastActivityTime(java.time.LocalDateTime.now().minusMinutes(2));

        // When isAuthenticated is checked, session must expire and clear credentials
        assertFalse(session.isAuthenticated());
        assertNull(session.getUserId());
        assertNull(session.getUsername());
    }
}

