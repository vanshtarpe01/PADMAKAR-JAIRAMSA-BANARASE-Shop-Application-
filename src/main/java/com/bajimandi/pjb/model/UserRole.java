package com.bajimandi.pjb.model;

/**
 * Roles for desktop application operators.
 */
public enum UserRole {
    ADMIN("Administrator / Shop Owner"),
    OPERATOR("Billing Clerk / Operator");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static UserRole fromString(String roleStr) {
        if (roleStr == null || roleStr.isBlank()) {
            return OPERATOR;
        }
        try {
            return UserRole.valueOf(roleStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return OPERATOR;
        }
    }
}

