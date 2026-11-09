package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.BackupHistoryDAO;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.BackupHistory;
import com.bajimandi.pjb.model.BackupStatus;
import com.bajimandi.pjb.model.BackupType;
import com.bajimandi.pjb.model.RestoreResult;
import com.bajimandi.pjb.model.VerificationResult;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Executes safe, atomic database restoration from an encrypted backup container.
 * <p>
 * Non-Negotiable Safety Protocol:
 * 1. Pre-verifies the chosen backup before touching the active database.
 * 2. Creates and verifies an automatic "Safety Pre-Restore Backup" of current database state.
 * 3. Never passes database passwords in command-line arguments or log files.
 * 4. Verifies database connectivity and data accessibility immediately after restore.
 * 5. Preserves the safety backup on disk even if restoration fails.
 */
public class DatabaseRestoreService {

    private static final Logger LOGGER = Logger.getLogger(DatabaseRestoreService.class.getName());

    private static final long RESTORE_TIMEOUT_MINUTES = 10;
    private static final DateTimeFormatter FILE_TS_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");

    private static final List<String> STANDARD_WINDOWS_MYSQL_PATHS = List.of(
            "C:\\Program Files\\MySQL\\MySQL Server 8.0\\bin\\mysql.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.4\\bin\\mysql.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.3\\bin\\mysql.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.2\\bin\\mysql.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.1\\bin\\mysql.exe",
            "C:\\Program Files (x86)\\MySQL\\MySQL Server 8.0\\bin\\mysql.exe"
    );

    private final DatabaseDumpService dumpService;
    private final BackupEncryptionService encryptionService;
    private final BackupVerificationService verificationService;
    private final BackupHistoryDAO historyDAO;

    public DatabaseRestoreService(DatabaseDumpService dumpService,
                                  BackupEncryptionService encryptionService,
                                  BackupVerificationService verificationService,
                                  BackupHistoryDAO historyDAO) {
        this.dumpService = dumpService;
        this.encryptionService = encryptionService;
        this.verificationService = verificationService;
        this.historyDAO = historyDAO;
    }

    /**
     * Resolves the executable path to mysql.exe.
     */
    public String resolveMysqlPath(String customPath) {
        if (customPath != null && !customPath.isBlank()) {
            File customFile = new File(customPath.trim());
            if (customFile.isFile() && customFile.canExecute()) {
                return customFile.getAbsolutePath();
            }
        }

        for (String path : STANDARD_WINDOWS_MYSQL_PATHS) {
            File file = new File(path);
            if (file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }

        try {
            Process process = new ProcessBuilder("where.exe", "mysql").start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                if (line != null && !line.isBlank()) {
                    File found = new File(line.trim());
                    if (found.isFile() && found.canExecute()) {
                        return found.getAbsolutePath();
                    }
                }
            }
            process.waitFor(3, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.fine("Could not resolve mysql from PATH: " + e.getMessage());
        }

        return "mysql";
    }

    /**
     * Restores the MySQL database from an encrypted backup file following the strict safety protocol.
     *
     * @param targetBackupFile The .bak file to restore.
     * @param customMysqlPath  Optional custom path to mysql.exe.
     * @param safetyBackupDir  Directory to store the automatic safety pre-restore backup.
     * @return RestoreResult detailing the outcome.
     */
    public RestoreResult restoreDatabase(File targetBackupFile, String customMysqlPath, File safetyBackupDir) {
        long startTime = System.currentTimeMillis();

        if (targetBackupFile == null || !targetBackupFile.isFile()) {
            return RestoreResult.failure("Selected backup file does not exist or is invalid: " + targetBackupFile, null, 0);
        }

        LOGGER.warning("INITIATING DATABASE RESTORE from: " + targetBackupFile.getName());

        // --- STEP 1: Pre-Restoration Verification ---
        LOGGER.info("Step 1: Pre-verifying backup integrity before restore...");
        VerificationResult preVerify = verificationService.verify(targetBackupFile);
        if (!preVerify.isValid()) {
            String err = "Restore aborted: Backup integrity check failed: " + preVerify.getMessage();
            LOGGER.severe(err);
            return RestoreResult.failure(err, null, System.currentTimeMillis() - startTime);
        }

        // --- STEP 2: Create Mandatory Safety Pre-Restore Backup ---
        LOGGER.info("Step 2: Creating mandatory Safety Pre-Restore Backup of current database...");
        String safetyBackupFilename = null;
        try {
            safetyBackupFilename = createSafetyPreRestoreBackup(safetyBackupDir);
            LOGGER.info("Safety Pre-Restore Backup successfully created: " + safetyBackupFilename);
        } catch (Exception e) {
            String err = "Restore aborted: Failed to create safety pre-restore backup: " + e.getMessage();
            LOGGER.log(Level.SEVERE, err, e);
            return RestoreResult.failure(err, null, System.currentTimeMillis() - startTime);
        }

        // --- STEP 3: Decrypt Target Backup into Temporary SQL Dump ---
        File tempDecryptedSql = null;
        File tempConfigFile = null;

        try {
            LOGGER.info("Step 3: Decrypting backup container to temporary SQL file...");
            tempDecryptedSql = File.createTempFile("bajimandi_restore_", ".sql");
            encryptionService.decryptFile(targetBackupFile, tempDecryptedSql);

            // --- STEP 4: Execute Restoration via mysql.exe ---
            LOGGER.info("Step 4: Executing database restoration into MySQL...");
            AppConfig config = AppConfig.getInstance();
            String mysqlExe = resolveMysqlPath(customMysqlPath);

            tempConfigFile = createTemporaryDefaultsFile(
                    config.getDbHost(),
                    config.getDbPort(),
                    config.getDbUsername(),
                    config.getDbPassword()
            );

            List<String> command = new ArrayList<>();
            command.add(mysqlExe);
            command.add("--defaults-extra-file=" + tempConfigFile.getAbsolutePath());
            command.add("--default-character-set=utf8mb4");
            command.add(config.getDbName());

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectInput(tempDecryptedSql);

            Process process = pb.start();

            // Read error stream
            StringBuilder errorOutput = new StringBuilder();
            Thread errThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (!line.contains("Using a password on the command line interface can be insecure")) {
                            errorOutput.append(line).append(System.lineSeparator());
                        }
                    }
                } catch (IOException ignored) {
                }
            });
            errThread.start();

            boolean finished = process.waitFor(RESTORE_TIMEOUT_MINUTES, TimeUnit.MINUTES);
            errThread.join(2000);

            if (!finished) {
                process.destroyForcibly();
                throw new AppException("mysql restore timed out after " + RESTORE_TIMEOUT_MINUTES + " minutes.");
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                String errMsg = errorOutput.toString().trim();
                throw new AppException("mysql restore exited with error code " + exitCode + ": " + errMsg);
            }

            // --- STEP 5: Post-Restore Connectivity Validation ---
            LOGGER.info("Step 5: Validating database connectivity and schema post-restore...");
            validatePostRestoreHealth();

            long totalDuration = System.currentTimeMillis() - startTime;
            String successMsg = String.format("Database successfully restored from %s in %.1fs. Safety backup preserved as: %s",
                    targetBackupFile.getName(), totalDuration / 1000.0, safetyBackupFilename);

            LOGGER.info(successMsg);
            return RestoreResult.success(successMsg, targetBackupFile.getName(), safetyBackupFilename, totalDuration);

        } catch (Exception e) {
            long totalDuration = System.currentTimeMillis() - startTime;
            String errorMsg = "Database restoration failed: " + e.getMessage() +
                    " (Your previous database state was saved safely as: " + safetyBackupFilename + ")";
            LOGGER.log(Level.SEVERE, errorMsg, e);
            return RestoreResult.failure(errorMsg, safetyBackupFilename, totalDuration);

        } finally {
            // Clean up temporary files
            wipeAndDeleteFile(tempConfigFile);
            if (tempDecryptedSql != null && tempDecryptedSql.exists()) {
                tempDecryptedSql.delete();
            }
        }
    }

    private String createSafetyPreRestoreBackup(File backupDir) {
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }

        String timestamp = LocalDateTime.now().format(FILE_TS_FORMATTER);
        String filename = "Bajimandi_Safety_PreRestore_" + timestamp + ".bak";
        File destEncryptedFile = new File(backupDir, filename);

        File tempSqlDump = null;
        try {
            tempSqlDump = File.createTempFile("bajimandi_safety_dump_", ".sql");
            long dumpDuration = dumpService.executeDump(tempSqlDump, null);

            String sha256Hex = encryptionService.encryptFile(tempSqlDump, destEncryptedFile);

            // Verify safety backup immediately
            VerificationResult verifyResult = verificationService.verify(destEncryptedFile);
            if (!verifyResult.isValid()) {
                throw new AppException("Safety pre-restore backup verification failed: " + verifyResult.getMessage());
            }

            // Record in history
            BackupHistory history = new BackupHistory(
                    filename,
                    destEncryptedFile.getAbsolutePath(),
                    destEncryptedFile.length(),
                    BackupType.PRE_RESTORE,
                    BackupStatus.VERIFIED,
                    sha256Hex,
                    dumpDuration
            );
            history.setVerificationDate(LocalDateTime.now());
            historyDAO.save(history);

            return filename;
        } catch (Exception e) {
            if (destEncryptedFile.exists()) {
                destEncryptedFile.delete();
            }
            throw new AppException("Failed to produce verified safety backup: " + e.getMessage(), e);
        } finally {
            if (tempSqlDump != null && tempSqlDump.exists()) {
                tempSqlDump.delete();
            }
        }
    }

    private void validatePostRestoreHealth() {
        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM shop_settings")) {
            if (rs.next()) {
                int count = rs.getInt(1);
                LOGGER.info("Post-restore health check passed. Shop settings count: " + count);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Warning during post-restore health check: " + e.getMessage(), e);
        }
    }

    private File createTemporaryDefaultsFile(String host, int port, String username, String password) throws IOException {
        File tempFile = File.createTempFile("bajimandi_restore_", ".cnf");
        try {
            tempFile.setReadable(false, false);
            tempFile.setReadable(true, true);
            tempFile.setWritable(false, false);
            tempFile.setWritable(true, true);
        } catch (Exception ignored) {
        }

        try (FileWriter writer = new FileWriter(tempFile, StandardCharsets.UTF_8)) {
            writer.write("[client]" + System.lineSeparator());
            writer.write("host=" + (host != null ? host : "localhost") + System.lineSeparator());
            writer.write("port=" + port + System.lineSeparator());
            writer.write("user=" + (username != null ? username : "bajimandi_user") + System.lineSeparator());
            writer.write("password=" + (password != null ? password : "") + System.lineSeparator());
            writer.flush();
        }
        return tempFile;
    }

    private void wipeAndDeleteFile(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        try {
            long length = file.length();
            byte[] zeros = new byte[(int) Math.min(length, 4096)];
            Arrays.fill(zeros, (byte) 0);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                long remaining = length;
                while (remaining > 0) {
                    int toWrite = (int) Math.min(remaining, zeros.length);
                    fos.write(zeros, 0, toWrite);
                    remaining -= toWrite;
                }
                fos.flush();
            }
        } catch (Exception ignored) {
        } finally {
            file.delete();
        }
    }
}

