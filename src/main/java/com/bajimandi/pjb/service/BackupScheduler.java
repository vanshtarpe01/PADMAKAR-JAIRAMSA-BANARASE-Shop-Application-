package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.BackupConfig;
import com.bajimandi.pjb.model.BackupType;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Background daemon scheduler executing daily automatic backups at the configured time.
 * <p>
 * Reliability & Concurrency Safeguards:
 * - Runs as a daemon thread pool so it never inhibits JVM shutdown.
 * - Enforces single-execution atomic lock to prevent overlapping concurrent backup runs.
 * - Catches all unexpected exceptions so future schedules remain active.
 */
public class BackupScheduler {

    private static final Logger LOGGER = Logger.getLogger(BackupScheduler.class.getName());

    private final ScheduledExecutorService executorService;
    private final AtomicBoolean isBackupRunning = new AtomicBoolean(false);
    private ScheduledFuture<?> currentTask;

    public BackupScheduler() {
        this.executorService = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "Bajimandi-Backup-Daemon");
                t.setDaemon(true);
                return t;
            }
        });
    }

    /**
     * Initializes or restarts the schedule based on current configuration.
     *
     * @param config The active BackupConfig.
     */
    public synchronized void schedule(BackupConfig config) {
        // Cancel existing task if scheduled
        cancelScheduledTask();

        if (config == null || !config.isEnabled()) {
            LOGGER.info("Automatic backup scheduler is disabled in settings.");
            return;
        }

        LocalTime targetTime = config.getScheduleTime();
        long initialDelaySeconds = calculateInitialDelaySeconds(targetTime);

        LOGGER.info(String.format("Scheduling daily automatic backup at %s (First run in %d minutes).",
                targetTime, initialDelaySeconds / 60));

        currentTask = executorService.scheduleAtFixedRate(() -> {
            executeScheduledBackup();
        }, initialDelaySeconds, TimeUnit.DAYS.toSeconds(1), TimeUnit.SECONDS);
    }

    private void executeScheduledBackup() {
        if (!isBackupRunning.compareAndSet(false, true)) {
            LOGGER.warning("Scheduled backup skipped: Another backup operation is already running.");
            return;
        }

        try {
            LOGGER.info("Triggering scheduled automatic database backup...");
            BackupService.getInstance().performBackup(BackupType.SCHEDULED);
            LOGGER.info("Scheduled automatic database backup completed successfully.");
        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "Unexpected error during scheduled automatic backup", t);
        } finally {
            isBackupRunning.set(false);
        }
    }

    /**
     * Attempts to acquire the exclusive backup lock for manual or external operations.
     */
    public boolean tryAcquireLock() {
        return isBackupRunning.compareAndSet(false, true);
    }

    /**
     * Releases the exclusive backup lock.
     */
    public void releaseLock() {
        isBackupRunning.set(false);
    }

    public boolean isRunning() {
        return isBackupRunning.get();
    }

    public synchronized void cancelScheduledTask() {
        if (currentTask != null && !currentTask.isDone()) {
            currentTask.cancel(false);
            currentTask = null;
            LOGGER.fine("Cancelled existing backup schedule task.");
        }
    }

    public synchronized void shutdown() {
        cancelScheduledTask();
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(3, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
        LOGGER.info("BackupScheduler shutdown complete.");
    }

    /**
     * Calculates the seconds between now and the next occurrence of targetTime.
     */
    public static long calculateInitialDelaySeconds(LocalTime targetTime) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextRun = now.with(targetTime);

        // If today's target time has already passed, schedule for tomorrow
        if (now.compareTo(nextRun) >= 0) {
            nextRun = nextRun.plusDays(1);
        }

        return Math.max(1L, Duration.between(now, nextRun).toSeconds());
    }

    /**
     * Calculates the next scheduled run datetime.
     */
    public static LocalDateTime calculateNextRunDateTime(LocalTime targetTime) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextRun = now.with(targetTime);
        if (now.compareTo(nextRun) >= 0) {
            nextRun = nextRun.plusDays(1);
        }
        return nextRun;
    }
}

