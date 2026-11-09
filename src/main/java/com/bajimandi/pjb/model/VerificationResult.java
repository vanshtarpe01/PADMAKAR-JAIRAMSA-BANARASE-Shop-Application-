package com.bajimandi.pjb.model;

/**
 * Value object capturing the result of decrypting and structurally inspecting a backup file.
 */
public class VerificationResult {

    private final boolean valid;
    private final String message;
    private final String checksumSha256;
    private final long decryptedSize;
    private final int detectedTables;

    public VerificationResult(boolean valid, String message, String checksumSha256, long decryptedSize, int detectedTables) {
        this.valid = valid;
        this.message = message;
        this.checksumSha256 = checksumSha256;
        this.decryptedSize = decryptedSize;
        this.detectedTables = detectedTables;
    }

    public static VerificationResult success(String message, String checksumSha256, long decryptedSize, int detectedTables) {
        return new VerificationResult(true, message, checksumSha256, decryptedSize, detectedTables);
    }

    public static VerificationResult failure(String errorMessage) {
        return new VerificationResult(false, errorMessage, null, 0L, 0);
    }

    public boolean isValid() {
        return valid;
    }

    public String getMessage() {
        return message;
    }

    public String getChecksumSha256() {
        return checksumSha256;
    }

    public long getDecryptedSize() {
        return decryptedSize;
    }

    public int getDetectedTables() {
        return detectedTables;
    }

    @Override
    public String toString() {
        return "VerificationResult{" +
                "valid=" + valid +
                ", message='" + message + '\'' +
                ", detectedTables=" + detectedTables +
                ", decryptedSize=" + decryptedSize +
                '}';
    }
}

