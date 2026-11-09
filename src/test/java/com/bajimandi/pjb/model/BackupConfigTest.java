package com.bajimandi.pjb.model;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class BackupConfigTest {

    @Test
    void testDefaultValues() {
        BackupConfig config = new BackupConfig();
        assertTrue(config.isEnabled());
        assertEquals(LocalTime.of(21, 0), config.getScheduleTime());
        assertEquals("21:00", config.getFormattedScheduleTime());
        assertEquals(7, config.getRetentionDaily());
        assertEquals(4, config.getRetentionWeekly());
        assertEquals(12, config.getRetentionMonthly());
        assertNotNull(config.getBackupDirectory());
        assertTrue(config.getBackupDirectory().contains("Bajimandi_Backups"));
    }

    @Test
    void testScheduleTimeFromString() {
        BackupConfig config = new BackupConfig();
        config.setScheduleTimeFromString("14:30");
        assertEquals(LocalTime.of(14, 30), config.getScheduleTime());
        assertEquals("14:30", config.getFormattedScheduleTime());

        // Fallback on invalid format
        config.setScheduleTimeFromString("invalid");
        assertEquals(LocalTime.of(21, 0), config.getScheduleTime());
    }

    @Test
    void testRetentionLowerBounds() {
        BackupConfig config = new BackupConfig();
        config.setRetentionDaily(0);
        config.setRetentionWeekly(-5);
        config.setRetentionMonthly(0);

        assertEquals(1, config.getRetentionDaily());
        assertEquals(1, config.getRetentionWeekly());
        assertEquals(1, config.getRetentionMonthly());
    }
}

