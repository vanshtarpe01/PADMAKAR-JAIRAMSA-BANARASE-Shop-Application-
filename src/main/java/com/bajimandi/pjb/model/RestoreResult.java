package com.bajimandi.pjb.model;

/**
 * Value object capturing the result of a database restoration operation.
 */
public class RestoreResult {

    private final boolean successful;
    private final String message;
    private final String restoredFromFilename;
    private final String safetyBackupFilename;
    private final long durationMs;
    private final String errorMessage;

    public RestoreResult(boolean successful, String message, String restoredFromFilename,
                         String safetyBackupFilename, long durationMs, String errorMessage) {
        this.successful = successful;
        this.message = message;
        this.restoredFromFilename = restoredFromFilename;
        this.safetyBackupFilename = safetyBackupFilename;
        this.durationMs = durationMs;
        this.errorMessage = errorMessage;
    }

    public static RestoreResult success(String message, String restoredFromFilename, String safetyBackupFilename, long durationMs) {
        return new RestoreResult(true, message, restoredFromFilename, safetyBackupFilename, durationMs, null);
    }

    public static RestoreResult failure(String errorMessage, String safetyBackupFilename, long durationMs) {
        return new RestoreResult(false, "Database restore failed.", null, safetyBackupFilename, durationMs, errorMessage);
    }

    public boolean isSuccessful() {
        return successful;
    }

    public String getMessage() {
        return message;
    }

    public String getRestoredFromFilename() {
        return restoredFromFilename;
    }

    public String getSafetyBackupFilename() {
        return safetyBackupFilename;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    @Override
    public String toString() {
        return "RestoreResult{" +
                "successful=" + successful +
                ", message='" + message + '\'' +
                ", restoredFromFilename='" + restoredFromFilename + '\'' +
                ", safetyBackupFilename='" + safetyBackupFilename + '\'' +
                ", durationMs=" + durationMs +
                '}';
    }
}

