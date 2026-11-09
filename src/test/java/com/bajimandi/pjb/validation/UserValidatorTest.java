package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.User;
import com.bajimandi.pjb.model.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserValidatorTest {

    @Test
    @DisplayName("UserValidator should succeed for valid user data")
    void testValidUser() {
        User user = new User("clerk_ramesh", "hash123", "Ramesh Shinde", UserRole.OPERATOR);
        user.setContactNumber("9876543210");

        ValidationResult result = UserValidator.validate(user, true, "secret123");
        assertTrue(result.isValid(), "Valid user should pass validation");
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    @DisplayName("UserValidator should fail when username or name is blank")
    void testBlankUsernameAndName() {
        User user = new User("", "hash123", "", UserRole.OPERATOR);

        ValidationResult result = UserValidator.validate(user, true, "secret123");
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Username is mandatory"));
        assertTrue(result.getAllErrorsJoined().contains("Full name is mandatory"));
    }

    @Test
    @DisplayName("UserValidator should reject weak password for new user")
    void testWeakPassword() {
        User user = new User("valid_user", "hash123", "Valid User", UserRole.OPERATOR);

        ValidationResult result = UserValidator.validate(user, true, "123");
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Password must be at least 6 characters long"));
    }

    @Test
    @DisplayName("UserValidator should reject invalid phone format")
    void testInvalidPhone() {
        User user = new User("valid_user", "hash123", "Valid User", UserRole.OPERATOR);
        user.setContactNumber("12345"); // Invalid format

        ValidationResult result = UserValidator.validate(user, false, null);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Invalid contact number"));
    }
}

