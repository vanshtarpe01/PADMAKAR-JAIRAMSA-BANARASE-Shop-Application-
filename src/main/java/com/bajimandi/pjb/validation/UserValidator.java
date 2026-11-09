package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Validates User registration and profile update inputs.
 */
public final class UserValidator {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,30}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");

    private UserValidator() {
        // Prevent instantiation
    }

    public static ValidationResult validate(User user, boolean isNewUser, String rawPassword) {
        List<String> errors = new ArrayList<>();

        if (user == null) {
            return ValidationResult.failure("User object cannot be null.");
        }

        // Username validation
        if (user.getUsername() == null || user.getUsername().isBlank()) {
            errors.add("Username is mandatory.");
        } else if (!USERNAME_PATTERN.matcher(user.getUsername().trim()).matches()) {
            errors.add("Username must be between 3 and 30 alphanumeric characters (letters, numbers, underscore only).");
        }

        // Full Name validation
        if (user.getFullName() == null || user.getFullName().isBlank()) {
            errors.add("Full name is mandatory.");
        } else if (user.getFullName().trim().length() > 100) {
            errors.add("Full name cannot exceed 100 characters.");
        }

        // Password validation (only for new users or when changing password)
        if (isNewUser) {
            if (rawPassword == null || rawPassword.isBlank()) {
                errors.add("Password is required for new user account.");
            } else if (rawPassword.length() < 6) {
                errors.add("Password must be at least 6 characters long.");
            }
        }

        // Contact Number validation (optional)
        if (user.getContactNumber() != null && !user.getContactNumber().isBlank()) {
            String cleanPhone = user.getContactNumber().trim();
            if (!PHONE_PATTERN.matcher(cleanPhone).matches()) {
                errors.add("Invalid contact number. Must be a valid 10-digit Indian mobile number.");
            }
        }

        if (user.getRole() == null) {
            errors.add("User role must be specified.");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}

