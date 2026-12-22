package com.bajimandi.pjb.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class BackupSchedulerTest {

    @Test
    void testCalculateInitialDelayForFutureTime() {
        LocalTime now = LocalTime.now();
        LocalTime future = now.isBefore(LocalTime.of(23, 50)) ? now.plusMinutes(5) : LocalTime.of(23, 59, 59);

        long delaySeconds = BackupScheduler.calculateInitialDelaySeconds(future);
        assertTrue(delaySeconds > 0 && delaySeconds <= 3600);

        LocalDateTime nextRun = BackupScheduler.calculateNextRunDateTime(future);
        assertTrue(nextRun.isAfter(LocalDateTime.now()));
    }

    @Test
    void testCalculateInitialDelayForPastTimeSchedulesTomorrow() {
        LocalTime now = LocalTime.now();
        // Avoid LocalTime midnight wrap-around when tests run between 00:00 and 00:59
        LocalTime past = now.getHour() >= 1 ? now.minusHours(1) : LocalTime.MIDNIGHT;

        long delaySeconds = BackupScheduler.calculateInitialDelaySeconds(past);
        // Delay should be between ~23 hours and 24 hours (greater than 20 hours = 72000 seconds)
        assertTrue(delaySeconds > 72000 && delaySeconds <= 86400);

        LocalDateTime nextRun = BackupScheduler.calculateNextRunDateTime(past);
        assertEquals(LocalDateTime.now().plusDays(1).getDayOfYear(), nextRun.getDayOfYear());
    }

    @Test
    void testSchedulerLockAcquireAndRelease() {
        BackupScheduler scheduler = new BackupScheduler();
        assertFalse(scheduler.isRunning());

        assertTrue(scheduler.tryAcquireLock());
        assertTrue(scheduler.isRunning());

        // Second acquire must fail
        assertFalse(scheduler.tryAcquireLock());

        scheduler.releaseLock();
        assertFalse(scheduler.isRunning());

        scheduler.shutdown();
    }
}

