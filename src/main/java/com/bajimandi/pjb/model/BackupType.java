package com.bajimandi.pjb.model;

/**
 * Categorizes how a database backup was initiated.
 */
public enum BackupType {

    SCHEDULED("Scheduled (स्वयंचलित)", "Daily automated scheduled backup"),
    MANUAL("Manual (मॅन्युअल)", "User-initiated immediate backup"),
    PRE_RESTORE("Safety (सुरक्षा)", "Automatic safety backup before database restoration");

    private final String displayName;
    private final String description;

    BackupType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public static BackupType fromString(String value) {
        if (value == null || value.isBlank()) {
            return MANUAL;
        }
        for (BackupType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        return MANUAL;
    }
}

