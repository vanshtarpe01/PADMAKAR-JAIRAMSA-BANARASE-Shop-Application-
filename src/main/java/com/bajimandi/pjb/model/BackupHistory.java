package com.bajimandi.pjb.model;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Domain entity representing an encrypted database backup record stored in `backup_history`.
 */
public class BackupHistory {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private Long backupId;
    private String filename;
    private String filePath;
    private Long fileSize = 0L;
    private BackupType backupType = BackupType.MANUAL;
    private BackupStatus status = BackupStatus.SUCCESS;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime verificationDate;
    private String checksumSha256;
    private String encryptionAlgo = "AES-256-GCM";
    private String errorDetails;
    private Long durationMs = 0L;

    public BackupHistory() {
    }

    public BackupHistory(String filename, String filePath, Long fileSize, BackupType backupType,
                         BackupStatus status, String checksumSha256, Long durationMs) {
        this.filename = filename;
        this.filePath = filePath;
        this.fileSize = fileSize != null ? fileSize : 0L;
        this.backupType = backupType != null ? backupType : BackupType.MANUAL;
        this.status = status != null ? status : BackupStatus.SUCCESS;
        this.checksumSha256 = checksumSha256;
        this.durationMs = durationMs != null ? durationMs : 0L;
        this.createdAt = LocalDateTime.now();
        this.encryptionAlgo = "AES-256-GCM";
    }

    public Long getBackupId() {
        return backupId;
    }

    public void setBackupId(Long backupId) {
        this.backupId = backupId;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize != null ? fileSize : 0L;
    }

    public BackupType getBackupType() {
        return backupType;
    }

    public void setBackupType(BackupType backupType) {
        this.backupType = backupType;
    }

    public BackupStatus getStatus() {
        return status;
    }

    public void setStatus(BackupStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getVerificationDate() {
        return verificationDate;
    }

    public void setVerificationDate(LocalDateTime verificationDate) {
        this.verificationDate = verificationDate;
    }

    public String getChecksumSha256() {
        return checksumSha256;
    }

    public void setChecksumSha256(String checksumSha256) {
        this.checksumSha256 = checksumSha256;
    }

    public String getEncryptionAlgo() {
        return encryptionAlgo;
    }

    public void setEncryptionAlgo(String encryptionAlgo) {
        this.encryptionAlgo = encryptionAlgo;
    }

    public String getErrorDetails() {
        return errorDetails;
    }

    public void setErrorDetails(String errorDetails) {
        this.errorDetails = errorDetails;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs != null ? durationMs : 0L;
    }

    /**
     * Checks if the backup file currently exists on the local filesystem.
     */
    public boolean fileExists() {
        if (filePath == null || filePath.isBlank()) {
            return false;
        }
        return new File(filePath).isFile();
    }

    /**
     * Human readable file size (e.g. 1.25 MB, 450 KB).
     */
    public String getFormattedFileSize() {
        if (fileSize == null || fileSize <= 0) {
            return "0 B";
        }
        final double b = fileSize;
        final double kb = b / 1024.0;
        final double mb = kb / 1024.0;
        final double gb = mb / 1024.0;

        if (gb >= 1.0) {
            return String.format("%.2f GB", gb);
        } else if (mb >= 1.0) {
            return String.format("%.2f MB", mb);
        } else if (kb >= 1.0) {
            return String.format("%.1f KB", kb);
        } else {
            return fileSize + " B";
        }
    }

    public String getFormattedCreatedAt() {
        return createdAt != null ? createdAt.format(FORMATTER) : "-";
    }

    public String getFormattedVerificationDate() {
        return verificationDate != null ? verificationDate.format(FORMATTER) : "Not verified";
    }

    public String getFormattedDuration() {
        if (durationMs == null || durationMs <= 0) {
            return "< 1s";
        }
        return String.format("%.1fs", durationMs / 1000.0);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BackupHistory that)) return false;
        return Objects.equals(backupId, that.backupId) && Objects.equals(filename, that.filename);
    }

    @Override
    public int hashCode() {
        return Objects.hash(backupId, filename);
    }

    @Override
    public String toString() {
        return "BackupHistory{" +
                "backupId=" + backupId +
                ", filename='" + filename + '\'' +
                ", fileSize=" + fileSize +
                ", backupType=" + backupType +
                ", status=" + status +
                ", createdAt=" + createdAt +
                '}';
    }
}

