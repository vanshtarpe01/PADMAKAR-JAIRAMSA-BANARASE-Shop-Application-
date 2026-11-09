package com.bajimandi.pjb.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Aggregated operational summary metrics for display on the Backup & Restore screen.
 */
public class BackupSummary {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final boolean enabled;
    private final String backupDirectory;
    private final LocalDateTime lastBackupTime;
    private final Long lastBackupSize;
    private final BackupStatus lastBackupStatus;
    private final LocalDateTime nextScheduledTime;
    private final int totalBackupFiles;
    private final long totalStorageBytes;

    public BackupSummary(boolean enabled, String backupDirectory, LocalDateTime lastBackupTime,
                         Long lastBackupSize, BackupStatus lastBackupStatus,
                         LocalDateTime nextScheduledTime, int totalBackupFiles, long totalStorageBytes) {
        this.enabled = enabled;
        this.backupDirectory = backupDirectory;
        this.lastBackupTime = lastBackupTime;
        this.lastBackupSize = lastBackupSize;
        this.lastBackupStatus = lastBackupStatus;
        this.nextScheduledTime = nextScheduledTime;
        this.totalBackupFiles = totalBackupFiles;
        this.totalStorageBytes = totalStorageBytes;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getBackupDirectory() {
        return backupDirectory;
    }

    public LocalDateTime getLastBackupTime() {
        return lastBackupTime;
    }

    public Long getLastBackupSize() {
        return lastBackupSize;
    }

    public BackupStatus getLastBackupStatus() {
        return lastBackupStatus;
    }

    public LocalDateTime getNextScheduledTime() {
        return nextScheduledTime;
    }

    public int getTotalBackupFiles() {
        return totalBackupFiles;
    }

    public long getTotalStorageBytes() {
        return totalStorageBytes;
    }

    public String getFormattedLastBackupTime() {
        return lastBackupTime != null ? lastBackupTime.format(FORMATTER) : "No backups yet (अद्याप बॅकअप नाही)";
    }

    public String getFormattedNextScheduledTime() {
        if (!enabled) {
            return "Disabled (स्वयंचलित बॅकअप बंद)";
        }
        return nextScheduledTime != null ? nextScheduledTime.format(FORMATTER) : "Scheduled at configured time";
    }

    public String getFormattedLastBackupSize() {
        if (lastBackupSize == null || lastBackupSize <= 0) {
            return "-";
        }
        return formatBytes(lastBackupSize);
    }

    public String getFormattedTotalStorage() {
        return formatBytes(totalStorageBytes);
    }

    private String formatBytes(long bytes) {
        if (bytes <= 0) return "0 B";
        double kb = bytes / 1024.0;
        double mb = kb / 1024.0;
        double gb = mb / 1024.0;
        if (gb >= 1.0) {
            return String.format("%.2f GB", gb);
        } else if (mb >= 1.0) {
            return String.format("%.2f MB", mb);
        } else if (kb >= 1.0) {
            return String.format("%.1f KB", kb);
        } else {
            return bytes + " B";
        }
    }
}

