package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AppUser Domain Model Tests")
class AppUserTest {

    @Test
    @DisplayName("AppUser toString should NEVER reveal password hash")
    void testPasswordHashRedaction() {
        String secretHash = "$2a$12$e8J4H...supersecretpasswordhash";
        AppUser user = new AppUser(1L, "padmakar", secretHash, LocalDateTime.now(), LocalDateTime.now());

        String str = user.toString();
        assertFalse(str.contains(secretHash), "toString must not expose password hash");
        assertTrue(str.contains("padmakar"));
    }

    @Test
    @DisplayName("AppUser getters and setters should function correctly")
    void testGettersAndSetters() {
        AppUser user = new AppUser();
        user.setUserId(5L);
        user.setUsername("owner_admin");
        user.setPasswordHash("hashed_string");
        LocalDateTime now = LocalDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        assertEquals(5L, user.getUserId());
        assertEquals("owner_admin", user.getUsername());
        assertEquals("hashed_string", user.getPasswordHash());
        assertEquals(now, user.getCreatedAt());
        assertEquals(now, user.getUpdatedAt());
    }

    @Test
    @DisplayName("AppUser equals and hashCode should match by id or username")
    void testEquality() {
        AppUser u1 = new AppUser(1L, "owner", "hash1", null, null);
        AppUser u2 = new AppUser(1L, "owner", "hash2", null, null);
        AppUser u3 = new AppUser(2L, "other", "hash3", null, null);

        assertEquals(u1, u2);
        assertNotEquals(u1, u3);
        assertEquals(u1.hashCode(), u2.hashCode());
    }
}

