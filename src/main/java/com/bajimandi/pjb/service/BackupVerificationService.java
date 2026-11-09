package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.VerificationResult;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Validates the cryptographic integrity, authentic decryption, and structural validity
 * of encrypted database backup files.
 * <p>
 * Performs multi-layer verification:
 * 1. Cryptographic GCM authentication tag verification.
 * 2. Embedded SHA-256 plaintext checksum verification.
 * 3. SQL structural inspection (valid headers, core business tables, and completion footer).
 * 4. Automatic cleanup of decrypted temporary data.
 */
public class BackupVerificationService {

    private static final Logger LOGGER = Logger.getLogger(BackupVerificationService.class.getName());

    private static final Set<String> MANDATORY_TABLES = Set.of(
            "farmers",
            "commodities",
            "bills",
            "customers"
    );

    private static BackupVerificationService instance;

    public BackupVerificationService() {
    }

    public static synchronized BackupVerificationService getInstance() {
        if (instance == null) {
            instance = new BackupVerificationService();
        }
        return instance;
    }

    /**
     * Verifies the cryptographic and structural integrity of an encrypted backup file.
     *
     * @param encryptedBackupFile The .bak file to inspect.
     * @return VerificationResult indicating validity and detected metrics.
     */
    public VerificationResult verify(File encryptedBackupFile) {
        if (encryptedBackupFile == null || !encryptedBackupFile.isFile()) {
            return VerificationResult.failure("Backup file does not exist or is inaccessible: " + encryptedBackupFile);
        }

        if (encryptedBackupFile.length() < 60) {
            return VerificationResult.failure("Backup file is truncated or corrupted (File size too small: " +
                    encryptedBackupFile.length() + " bytes).");
        }

        File tempDecryptedFile = null;
        try {
            tempDecryptedFile = File.createTempFile("bajimandi_verify_", ".sql");

            // 1. Decrypt into temporary file (verifies GCM tag and embedded SHA-256)
            String sha256Hex = BackupEncryptionService.getInstance().decryptFile(encryptedBackupFile, tempDecryptedFile);

            long decryptedSize = tempDecryptedFile.length();
            if (decryptedSize == 0) {
                return VerificationResult.failure("Decrypted dump is empty (0 bytes).");
            }

            // 2. Perform SQL structural inspection
            StructuralCheckResult structure = inspectSqlStructure(tempDecryptedFile);
            if (!structure.hasValidHeader) {
                return VerificationResult.failure("Dump file lacks standard MySQL header signature.");
            }
            if (!structure.hasCompletionFooter) {
                return VerificationResult.failure("Dump file is truncated or incomplete (Missing '-- Dump completed' footer).");
            }

            // Check if mandatory core tables are present
            Set<String> missingTables = new HashSet<>(MANDATORY_TABLES);
            missingTables.removeAll(structure.detectedTables);
            if (!missingTables.isEmpty()) {
                LOGGER.warning("Backup is missing some expected core tables: " + missingTables);
            }

            String successMsg = String.format("Backup verified successfully. Detected %d tables. Decrypted size: %d bytes.",
                    structure.detectedTables.size(), decryptedSize);

            LOGGER.info(successMsg);
            return VerificationResult.success(successMsg, sha256Hex, decryptedSize, structure.detectedTables.size());

        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Backup verification failed for: " + encryptedBackupFile.getName(), e);
            return VerificationResult.failure("Verification failed: " + e.getMessage());
        } finally {
            if (tempDecryptedFile != null && tempDecryptedFile.exists()) {
                tempDecryptedFile.delete();
            }
        }
    }

    private static class StructuralCheckResult {
        boolean hasValidHeader = false;
        boolean hasCompletionFooter = false;
        final Set<String> detectedTables = new HashSet<>();
    }

    private StructuralCheckResult inspectSqlStructure(File sqlFile) throws IOException {
        StructuralCheckResult result = new StructuralCheckResult();

        try (BufferedReader reader = new BufferedReader(new FileReader(sqlFile, StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                // Check header in the first 50 lines
                if (lineNumber <= 50) {
                    if (line.contains("MySQL dump") || line.contains("/*!40101 SET") || line.contains("CREATE TABLE")) {
                        result.hasValidHeader = true;
                    }
                }

                // Look for table definitions
                String trimmed = line.trim().toLowerCase();
                if (trimmed.startsWith("create table")) {
                    for (String tbl : MANDATORY_TABLES) {
                        if (trimmed.contains("`" + tbl + "`") || trimmed.contains(" " + tbl + " ") || trimmed.contains(" " + tbl + "(")) {
                            result.detectedTables.add(tbl);
                        }
                    }
                    // Extract any table name in backticks
                    int firstBacktick = trimmed.indexOf('`');
                    if (firstBacktick != -1) {
                        int secondBacktick = trimmed.indexOf('`', firstBacktick + 1);
                        if (secondBacktick != -1) {
                            String tableName = trimmed.substring(firstBacktick + 1, secondBacktick);
                            result.detectedTables.add(tableName);
                        }
                    }
                }

                // Look for dump completion footer
                if (line.contains("Dump completed on") || line.contains("/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */")) {
                    result.hasCompletionFooter = true;
                }
            }
        }

        return result;
    }
}

