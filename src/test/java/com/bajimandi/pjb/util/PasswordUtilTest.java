package com.bajimandi.pjb.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PasswordUtil Cryptographic Hashing Tests")
class PasswordUtilTest {

    @Test
    @DisplayName("PasswordUtil should hash plaintext passwords with a valid bcrypt salt prefix")
    void testHashPasswordFormat() {
        String plain = "MandiOperatorPass2026";
        String hashed = PasswordUtil.hashPassword(plain);

        assertNotNull(hashed);
        assertTrue(hashed.startsWith("$2a$") || hashed.startsWith("$2b$") || hashed.startsWith("$2y$"),
                "Hash must start with standard bcrypt identifier");
        assertEquals(60, hashed.length(), "Standard bcrypt hash length is 60 characters");
    }

    @Test
    @DisplayName("PasswordUtil should successfully verify matching passwords using both checkPassword and verifyPassword")
    void testPasswordVerificationSuccess() {
        String plain = "SecretMandiKey@786";
        String hashed = PasswordUtil.hashPassword(plain);

        assertTrue(PasswordUtil.checkPassword(plain, hashed), "Matching password must verify to true via checkPassword");
        assertTrue(PasswordUtil.verifyPassword(plain, hashed), "Matching password must verify to true via verifyPassword");
        assertTrue(PasswordUtil.verifyPassword("admin123", "$2a$12$zWyK9vbI/z12/CXQhRZ.m.5rCFr/cJIPj3pIdQKEH0MZs4R8B5dHa"), "admin123 must match default hash");
    }

    @Test
    @DisplayName("PasswordUtil should reject non-matching passwords")
    void testPasswordVerificationFailure() {
        String plain = "SecretMandiKey@786";
        String wrong = "WrongMandiKey@786";
        String hashed = PasswordUtil.hashPassword(plain);

        assertFalse(PasswordUtil.checkPassword(wrong, hashed), "Non-matching password must verify to false");
        assertFalse(PasswordUtil.verifyPassword(wrong, hashed), "Non-matching password must verify to false via verifyPassword");
    }

    @Test
    @DisplayName("PasswordUtil should throw IllegalArgumentException on null or blank password")
    void testInvalidPasswordInputs() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword("   "));
        assertFalse(PasswordUtil.checkPassword(null, "somehash"));
        assertFalse(PasswordUtil.checkPassword("plain", null));
        assertFalse(PasswordUtil.verifyPassword(null, "somehash"));
        assertFalse(PasswordUtil.verifyPassword("plain", null));
    }

    @Test
    @DisplayName("PasswordUtil should correctly evaluate password complexity policy")
    void testPasswordPolicyValidation() {
        assertFalse(PasswordUtil.isValidPassword(null), "Null password must be invalid");
        assertFalse(PasswordUtil.isValidPassword(""), "Empty password must be invalid");
        assertFalse(PasswordUtil.isValidPassword("   "), "Blank password must be invalid");
        assertFalse(PasswordUtil.isValidPassword("short123"), "Under 10 characters must be invalid");
        assertTrue(PasswordUtil.isValidPassword("1234567890"), "10 characters must be valid");
        assertTrue(PasswordUtil.isValidPassword("SecureMandiPass#2026"), "Long complex password must be valid");
        assertFalse(PasswordUtil.isValidPassword("a".repeat(101)), "Over 100 characters must be invalid");
    }
}
