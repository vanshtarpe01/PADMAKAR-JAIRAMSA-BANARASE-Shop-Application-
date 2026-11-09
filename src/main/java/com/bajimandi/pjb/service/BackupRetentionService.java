package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.BackupHistoryDAO;
import com.bajimandi.pjb.model.BackupConfig;
import com.bajimandi.pjb.model.BackupHistory;
import com.bajimandi.pjb.model.BackupStatus;
import com.bajimandi.pjb.model.BackupType;

import java.io.File;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Manages backup lifecycle and disk retention policy using the Grandfather-Father-Son (GFS) strategy.
 * <p>
 * Invariant Safety Rules:
 * 1. NEVER delete the latest verified backup under any circumstances.
 * 2. NEVER delete an unverified or corrupted backup automatically (requires admin inspection).
 * 3. NEVER delete an existing backup before verifying that a newer, valid backup exists.
 * 4. Retains 7 daily, 4 weekly, and 12 monthly backups by default.
 * 5. Retains at least the last 5 safety pre-restore backups.
 */
public class BackupRetentionService {

    private static final Logger LOGGER = Logger.getLogger(BackupRetentionService.class.getName());

    private final BackupHistoryDAO backupHistoryDAO;

    public BackupRetentionService(BackupHistoryDAO backupHistoryDAO) {
        this.backupHistoryDAO = backupHistoryDAO;
    }

    /**
     * Executes the retention policy over all recorded and on-disk backups.
     *
     * @param config Active backup configuration.
     * @return List of filenames that were safely pruned.
     */
    public List<String> applyRetentionPolicy(BackupConfig config) {
        if (config == null) {
            LOGGER.warning("Null BackupConfig provided to retention policy. Skipping retention execution.");
            return List.of();
        }

        List<BackupHistory> allBackups = backupHistoryDAO.findAll();
        if (allBackups.isEmpty()) {
            return List.of();
        }

        // 1. Find the latest verified backup across the entire system.
        // It is strictly immutable and protected against deletion.
        Optional<BackupHistory> latestVerifiedOpt = allBackups.stream()
                .filter(b -> b.getStatus() == BackupStatus.VERIFIED)
                .findFirst();

        Long protectedLatestVerifiedId = latestVerifiedOpt.map(BackupHistory::getBackupId).orElse(null);

        // 2. Filter backups that are candidates for retention analysis.
        // Rule: Only consider verified or successful backups that have a newer verified backup available.
        List<BackupHistory> eligibleBackups = new ArrayList<>();
        boolean encounteredNewerVerified = false;

        for (BackupHistory b : allBackups) {
            if (b.getBackupId().equals(protectedLatestVerifiedId)) {
                // This is the latest verified backup; protect it and mark that subsequent (older) backups have a newer verified backup.
                encounteredNewerVerified = true;
                continue;
            }

            // Only backups older than the latest verified backup are eligible for pruning
            if (encounteredNewerVerified) {
                // Never delete failed or unverified backups automatically
                if (b.getStatus() == BackupStatus.VERIFIED || b.getStatus() == BackupStatus.SUCCESS) {
                    eligibleBackups.add(b);
                }
            }
        }

        int dailyRetention = config.getRetentionDaily();
        int weeklyRetention = config.getRetentionWeekly();
        int monthlyRetention = config.getRetentionMonthly();

        LocalDate today = LocalDate.now();

        // Sets to keep
        Set<Long> keepBackupIds = new HashSet<>();
        if (protectedLatestVerifiedId != null) {
            keepBackupIds.add(protectedLatestVerifiedId);
        }

        // Group backups by type
        List<BackupHistory> scheduledAndManual = eligibleBackups.stream()
                .filter(b -> b.getBackupType() != BackupType.PRE_RESTORE)
                .collect(Collectors.toList());

        List<BackupHistory> preRestoreBackups = eligibleBackups.stream()
                .filter(b -> b.getBackupType() == BackupType.PRE_RESTORE)
                .collect(Collectors.toList());

        // Rule for PRE_RESTORE: Keep at least the latest 5 pre-restore backups
        int keptPreRestore = 0;
        for (BackupHistory pr : preRestoreBackups) {
            if (keptPreRestore < 5) {
                keepBackupIds.add(pr.getBackupId());
                keptPreRestore++;
            }
        }

        // GFS Retention for Scheduled and Manual Backups:
        // 1. Daily Backups: Keep the latest backup for each of the last `dailyRetention` days
        Map<LocalDate, BackupHistory> dailyMap = new HashMap<>();
        for (BackupHistory b : scheduledAndManual) {
            if (b.getCreatedAt() != null) {
                LocalDate bDate = b.getCreatedAt().toLocalDate();
                long daysAgo = ChronoUnit.DAYS.between(bDate, today);
                if (daysAgo >= 0 && daysAgo < dailyRetention) {
                    dailyMap.putIfAbsent(bDate, b);
                }
            }
        }
        dailyMap.values().forEach(b -> keepBackupIds.add(b.getBackupId()));

        // 2. Weekly Backups: Keep 1 backup per week for the last `weeklyRetention` weeks
        Map<String, BackupHistory> weeklyMap = new HashMap<>();
        for (BackupHistory b : scheduledAndManual) {
            if (b.getCreatedAt() != null) {
                LocalDate bDate = b.getCreatedAt().toLocalDate();
                long weeksAgo = ChronoUnit.WEEKS.between(bDate, today);
                if (weeksAgo >= 0 && weeksAgo < weeklyRetention) {
                    String weekKey = bDate.getYear() + "-W" + (bDate.getDayOfYear() / 7);
                    weeklyMap.putIfAbsent(weekKey, b);
                }
            }
        }
        weeklyMap.values().forEach(b -> keepBackupIds.add(b.getBackupId()));

        // 3. Monthly Backups: Keep 1 backup per month for the last `monthlyRetention` months
        Map<String, BackupHistory> monthlyMap = new HashMap<>();
        for (BackupHistory b : scheduledAndManual) {
            if (b.getCreatedAt() != null) {
                LocalDate bDate = b.getCreatedAt().toLocalDate();
                long monthsAgo = ChronoUnit.MONTHS.between(bDate, today);
                if (monthsAgo >= 0 && monthsAgo < monthlyRetention) {
                    String monthKey = bDate.getYear() + "-" + bDate.getMonthValue();
                    monthlyMap.putIfAbsent(monthKey, b);
                }
            }
        }
        monthlyMap.values().forEach(b -> keepBackupIds.add(b.getBackupId()));

        // Determine backups to prune
        List<String> prunedFilenames = new ArrayList<>();
        for (BackupHistory b : eligibleBackups) {
            if (!keepBackupIds.contains(b.getBackupId())) {
                LOGGER.info("Pruning expired backup under GFS retention: " + b.getFilename());
                try {
                    // Delete physical file
                    if (b.getFilePath() != null) {
                        File file = new File(b.getFilePath());
                        if (file.exists()) {
                            file.delete();
                        }
                    }
                    // Delete history record
                    backupHistoryDAO.deleteById(b.getBackupId());
                    prunedFilenames.add(b.getFilename());
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Failed to prune backup: " + b.getFilename(), e);
                }
            }
        }

        LOGGER.info("Backup retention applied. Pruned " + prunedFilenames.size() + " expired backups.");
        return prunedFilenames;
    }
}

