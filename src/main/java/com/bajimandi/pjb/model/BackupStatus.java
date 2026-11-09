package com.bajimandi.pjb.model;

/**
 * Lifecycle status and cryptographic integrity state of a database backup.
 */
public enum BackupStatus {

    SUCCESS("Success (यशस्वी)", "Backup file created and encrypted successfully"),
    VERIFIED("Verified (सत्यापित)", "Backup decrypted and validated with structural integrity"),
    FAILED("Failed (अयशस्वी)", "Backup process failed or encountered error"),
    INVALID("Corrupted (अवैध)", "Integrity verification failed or checksum mismatch");

    private final String displayName;
    private final String description;

    BackupStatus(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public static BackupStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return FAILED;
        }
        for (BackupStatus status : values()) {
            if (status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        return FAILED;
    }
}

