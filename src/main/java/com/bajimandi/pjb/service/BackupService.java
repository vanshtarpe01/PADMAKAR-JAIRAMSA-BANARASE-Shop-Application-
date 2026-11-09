package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.BackupHistoryDAO;
import com.bajimandi.pjb.dao.BackupHistoryDAOImpl;
import com.bajimandi.pjb.dao.MandiSettingDao;
import com.bajimandi.pjb.dao.MandiSettingDaoImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.*;

import java.io.File;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Master facade coordinating all database backup, encryption, verification,
 * retention, scheduling, and safe restoration workflows.
 */
public class BackupService {

    private static final Logger LOGGER = Logger.getLogger(BackupService.class.getName());

    private static final DateTimeFormatter FILE_TS_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");

    private static BackupService instance;

    private final DatabaseDumpService dumpService;
    private final BackupEncryptionService encryptionService;
    private final BackupVerificationService verificationService;
    private final BackupRetentionService retentionService;
    private final DatabaseRestoreService restoreService;
    private final BackupScheduler scheduler;
    private final BackupHistoryDAO historyDAO;
    private final MandiSettingDao settingDAO;
    private final AuditLogDAO auditLogDAO;

    public BackupService() {
        this.dumpService = DatabaseDumpService.getInstance();
        this.encryptionService = BackupEncryptionService.getInstance();
        this.verificationService = BackupVerificationService.getInstance();
        this.historyDAO = new BackupHistoryDAOImpl();
        this.settingDAO = new MandiSettingDaoImpl();
        this.auditLogDAO = new AuditLogDAOImpl();
        this.retentionService = new BackupRetentionService(this.historyDAO);
        this.restoreService = new DatabaseRestoreService(this.dumpService, this.encryptionService, this.verificationService, this.historyDAO);
        this.scheduler = new BackupScheduler();
    }

    public BackupService(DatabaseDumpService dumpService,
                         BackupEncryptionService encryptionService,
                         BackupVerificationService verificationService,
                         BackupRetentionService retentionService,
                         DatabaseRestoreService restoreService,
                         BackupScheduler scheduler,
                         BackupHistoryDAO historyDAO,
                         MandiSettingDao settingDAO) {
        this.dumpService = dumpService;
        this.encryptionService = encryptionService;
        this.verificationService = verificationService;
        this.retentionService = retentionService;
        this.restoreService = restoreService;
        this.scheduler = scheduler;
        this.historyDAO = historyDAO;
        this.settingDAO = settingDAO;
        this.auditLogDAO = new AuditLogDAOImpl();
    }

    public static synchronized BackupService getInstance() {
        if (instance == null) {
            instance = new BackupService();
        }
        return instance;
    }

    /**
     * Initializes the automatic backup scheduler based on persisted settings.
     * Safe to invoke on application boot.
     */
    public synchronized void initializeScheduler() {
        try {
            BackupConfig config = getConfig();
            scheduler.schedule(config);
            LOGGER.info("BackupScheduler initialized successfully on application startup.");
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to initialize BackupScheduler on startup: " + e.getMessage(), e);
        }
    }

    /**
     * Gracefully stops the background scheduler.
     */
    public synchronized void shutdownScheduler() {
        if (scheduler != null) {
            scheduler.shutdown();
        }
    }

    /**
     * Executes an end-to-end database backup:
     * 1. Creates consistent SQL dump with mysqldump.
     * 2. Encrypts dump using AES-256-GCM authenticated cipher.
     * 3. Immediately verifies cryptographic and structural integrity.
     * 4. Persists record in backup_history.
     * 5. Safely applies GFS retention policy.
     *
     * @param type How the backup was initiated (MANUAL, SCHEDULED, PRE_RESTORE).
     * @return Persisted BackupHistory record.
     */
    public BackupHistory performBackup(BackupType type) {
        if (!scheduler.tryAcquireLock()) {
            throw new AppException("A database backup operation is already running. Please wait for it to complete.");
        }

        long startTime = System.currentTimeMillis();
        BackupConfig config = getConfig();
        File backupDir = config.getBackupDirectoryFile();

        String timestamp = LocalDateTime.now().format(FILE_TS_FORMATTER);
        String prefix = (type == BackupType.PRE_RESTORE) ? "Bajimandi_Safety_PreRestore_" : "Bajimandi_Backup_";
        String filename = prefix + timestamp + ".bak";
        File encryptedFile = new File(backupDir, filename);

        File tempSqlDump = null;
        BackupHistory history = new BackupHistory();
        history.setFilename(filename);
        history.setFilePath(encryptedFile.getAbsolutePath());
        history.setBackupType(type);
        history.setCreatedAt(LocalDateTime.now());
        history.setEncryptionAlgo("AES-256-GCM");

        try {
            LOGGER.info("Starting " + type.getDisplayName() + " database backup: " + filename);

            // 1. Execute mysqldump
            tempSqlDump = File.createTempFile("bajimandi_dump_", ".sql");
            dumpService.executeDump(tempSqlDump, config.getCustomMysqlDumpPath());

            // 2. Encrypt into .bak container
            String sha256Hex = encryptionService.encryptFile(tempSqlDump, encryptedFile);
            history.setFileSize(encryptedFile.length());
            history.setChecksumSha256(sha256Hex);
            history.setStatus(BackupStatus.SUCCESS);

            // 3. Immediately verify the newly created backup
            VerificationResult verifyResult = verificationService.verify(encryptedFile);
            if (verifyResult.isValid()) {
                history.setStatus(BackupStatus.VERIFIED);
                history.setVerificationDate(LocalDateTime.now());
            } else {
                history.setStatus(BackupStatus.INVALID);
                history.setErrorDetails("Immediate verification failed: " + verifyResult.getMessage());
                LOGGER.severe("Immediate verification of newly created backup failed: " + verifyResult.getMessage());
            }

            long totalDuration = System.currentTimeMillis() - startTime;
            history.setDurationMs(totalDuration);

            // 4. Save history record
            history = historyDAO.save(history);

            // Audit log
            try {
                Long currentUserId = UserSession.getInstance().getUserId();
                auditLogDAO.logEvent(currentUserId, "BACKUP_CREATED", "BACKUP", filename,
                        "Created " + type.name() + " backup (" + history.getStatus() + "): " + filename + ", size: " + history.getFormattedFileSize());
            } catch (Exception ignored) {
            }

            // 5. Apply GFS retention policy
            try {
                retentionService.applyRetentionPolicy(config);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Retention pruning encountered an issue: " + e.getMessage(), e);
            }

            LOGGER.info("Backup completed successfully in " + totalDuration + " ms: " + filename + " (" + history.getStatus() + ")");
            return history;

        } catch (Exception e) {
            long totalDuration = System.currentTimeMillis() - startTime;
            history.setStatus(BackupStatus.FAILED);
            history.setErrorDetails(e.getMessage());
            history.setDurationMs(totalDuration);
            try {
                historyDAO.save(history);
            } catch (Exception ignored) {
            }

            if (encryptedFile.exists()) {
                encryptedFile.delete();
            }

            LOGGER.log(Level.SEVERE, "Database backup failed: " + e.getMessage(), e);
            throw new AppException("Database backup failed: " + e.getMessage(), e);

        } finally {
            scheduler.releaseLock();
            if (tempSqlDump != null && tempSqlDump.exists()) {
                tempSqlDump.delete();
            }
        }
    }

    /**
     * Verifies the cryptographic integrity and structure of an existing backup record.
     */
    public VerificationResult verifyBackup(Long backupId) {
        if (backupId == null) {
            return VerificationResult.failure("Invalid backup ID.");
        }

        Optional<BackupHistory> historyOpt = historyDAO.findById(backupId);
        if (historyOpt.isEmpty()) {
            return VerificationResult.failure("Backup record not found with ID: " + backupId);
        }

        BackupHistory history = historyOpt.get();
        File file = new File(history.getFilePath());
        if (!file.isFile()) {
            history.setStatus(BackupStatus.INVALID);
            history.setErrorDetails("Backup file missing on disk: " + history.getFilePath());
            historyDAO.update(history);
            return VerificationResult.failure("Backup file not found on disk at: " + history.getFilePath());
        }

        VerificationResult result = verificationService.verify(file);
        if (result.isValid()) {
            history.setStatus(BackupStatus.VERIFIED);
            history.setVerificationDate(LocalDateTime.now());
            history.setErrorDetails(null);
            history.setChecksumSha256(result.getChecksumSha256());
        } else {
            history.setStatus(BackupStatus.INVALID);
            history.setErrorDetails(result.getMessage());
        }

        historyDAO.update(history);
        return result;
    }

    /**
     * Verifies an arbitrary backup file on disk without requiring prior history record.
     */
    public VerificationResult verifyBackupFile(File file) {
        return verificationService.verify(file);
    }

    /**
     * Restores the database from a registered backup ID.
     */
    public RestoreResult restoreBackup(Long backupId) {
        if (backupId == null) {
            return RestoreResult.failure("Invalid backup ID for restoration.", null, 0);
        }

        Optional<BackupHistory> historyOpt = historyDAO.findById(backupId);
        if (historyOpt.isEmpty()) {
            return RestoreResult.failure("Backup record not found with ID: " + backupId, null, 0);
        }

        BackupHistory history = historyOpt.get();
        File file = new File(history.getFilePath());
        if (!file.isFile()) {
            return RestoreResult.failure("Backup file does not exist on disk: " + history.getFilePath(), null, 0);
        }

        return restoreBackupFile(file);
    }

    /**
     * Restores the database from a backup file.
     */
    public RestoreResult restoreBackupFile(File backupFile) {
        if (!scheduler.tryAcquireLock()) {
            return RestoreResult.failure("Another database operation is currently in progress. Please wait.", null, 0);
        }

        try {
            BackupConfig config = getConfig();
            File backupDir = config.getBackupDirectoryFile();
            RestoreResult result = restoreService.restoreDatabase(backupFile, config.getCustomMysqlPath(), backupDir);
            try {
                Long currentUserId = UserSession.getInstance().getUserId();
                if (result.isSuccessful()) {
                    auditLogDAO.logEvent(currentUserId, "DATABASE_RESTORED", "RESTORE", backupFile.getName(),
                            "Database restored from: " + backupFile.getName() + ", safety backup: " + result.getSafetyBackupFilename());
                } else {
                    auditLogDAO.logEvent(currentUserId, "DATABASE_RESTORE_FAILED", "RESTORE", backupFile.getName(),
                            "Database restore failed: " + result.getErrorMessage());
                }
            } catch (Exception ignored) {
            }
            return result;
        } finally {
            scheduler.releaseLock();
        }
    }

    /**
     * Loads current backup configuration from persistent database settings.
     */
    public BackupConfig getConfig() {
        BackupConfig config = new BackupConfig();

        settingDAO.getSettingValue("backup.enabled")
                .ifPresent(v -> config.setEnabled(Boolean.parseBoolean(v.trim())));

        settingDAO.getSettingValue("backup.directory")
                .filter(v -> !v.isBlank())
                .ifPresent(config::setBackupDirectory);

        settingDAO.getSettingValue("backup.schedule_time")
                .filter(v -> !v.isBlank())
                .ifPresent(config::setScheduleTimeFromString);

        settingDAO.getSettingValue("backup.retention_daily")
                .ifPresent(v -> {
                    try {
                        config.setRetentionDaily(Integer.parseInt(v.trim()));
                    } catch (Exception ignored) {
                    }
                });

        settingDAO.getSettingValue("backup.retention_weekly")
                .ifPresent(v -> {
                    try {
                        config.setRetentionWeekly(Integer.parseInt(v.trim()));
                    } catch (Exception ignored) {
                    }
                });

        settingDAO.getSettingValue("backup.retention_monthly")
                .ifPresent(v -> {
                    try {
                        config.setRetentionMonthly(Integer.parseInt(v.trim()));
                    } catch (Exception ignored) {
                    }
                });

        settingDAO.getSettingValue("backup.mysqldump_path")
                .ifPresent(config::setCustomMysqlDumpPath);

        settingDAO.getSettingValue("backup.mysql_path")
                .ifPresent(config::setCustomMysqlPath);

        return config;
    }

    /**
     * Persists updated configuration and reschedules background scheduler.
     */
    public void saveConfig(BackupConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("BackupConfig cannot be null");
        }

        settingDAO.saveOrUpdate("backup.enabled", String.valueOf(config.isEnabled()), "Whether automatic database backup is enabled");
        settingDAO.saveOrUpdate("backup.directory", config.getBackupDirectory(), "Custom directory for storing backups");
        settingDAO.saveOrUpdate("backup.schedule_time", config.getFormattedScheduleTime(), "Daily scheduled time for automatic backups");
        settingDAO.saveOrUpdate("backup.retention_daily", String.valueOf(config.getRetentionDaily()), "Number of daily backups to retain");
        settingDAO.saveOrUpdate("backup.retention_weekly", String.valueOf(config.getRetentionWeekly()), "Number of weekly backups to retain");
        settingDAO.saveOrUpdate("backup.retention_monthly", String.valueOf(config.getRetentionMonthly()), "Number of monthly backups to retain");

        if (config.getCustomMysqlDumpPath() != null) {
            settingDAO.saveOrUpdate("backup.mysqldump_path", config.getCustomMysqlDumpPath(), "Custom mysqldump path");
        }
        if (config.getCustomMysqlPath() != null) {
            settingDAO.saveOrUpdate("backup.mysql_path", config.getCustomMysqlPath(), "Custom mysql client path");
        }

        // Reschedule automatic backup daemon with updated configuration
        scheduler.schedule(config);
        LOGGER.info("Saved updated backup settings and rescheduled automatic backup.");

        try {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "BACKUP_SETTINGS_UPDATED", "BACKUP", "CONFIG",
                    "Backup settings updated: enabled=" + config.isEnabled() + ", schedule=" + config.getFormattedScheduleTime());
        } catch (Exception ignored) {
        }
    }

    /**
     * Fetches all recorded backups chronologically newest first.
     */
    public List<BackupHistory> getHistory() {
        return historyDAO.findAll();
    }

    /**
     * Computes dashboard summary metrics for display on the Backup & Restore screen.
     */
    public BackupSummary getSummary() {
        BackupConfig config = getConfig();

        Optional<BackupHistory> latestOpt = historyDAO.findLatestSuccessful();
        LocalDateTime lastBackupTime = latestOpt.map(BackupHistory::getCreatedAt).orElse(null);
        Long lastBackupSize = latestOpt.map(BackupHistory::getFileSize).orElse(0L);
        BackupStatus lastBackupStatus = latestOpt.map(BackupHistory::getStatus).orElse(null);

        LocalDateTime nextScheduled = null;
        if (config.isEnabled()) {
            nextScheduled = BackupScheduler.calculateNextRunDateTime(config.getScheduleTime());
        }

        int totalFiles = historyDAO.countTotal();
        long totalStorage = historyDAO.getTotalStorageBytes();

        return new BackupSummary(
                config.isEnabled(),
                config.getBackupDirectory(),
                lastBackupTime,
                lastBackupSize,
                lastBackupStatus,
                nextScheduled,
                totalFiles,
                totalStorage
        );
    }
}

