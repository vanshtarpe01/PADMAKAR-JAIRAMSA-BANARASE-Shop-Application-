package com.bajimandi.pjb.model;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Configuration preferences for automated database backups, scheduler, retention, and paths.
 */
public class BackupConfig {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private boolean enabled = true;
    private String backupDirectory;
    private LocalTime scheduleTime = LocalTime.of(21, 0); // Default 9:00 PM (21:00)
    private int retentionDaily = 7;
    private int retentionWeekly = 4;
    private int retentionMonthly = 12;
    private String customMysqlDumpPath = "";
    private String customMysqlPath = "";

    public BackupConfig() {
        this.backupDirectory = resolveDefaultBackupDirectory();
    }

    public static String resolveDefaultBackupDirectory() {
        String userHome = System.getProperty("user.home", ".");
        Path defaultPath = Paths.get(userHome, "Bajimandi_Backups");
        return defaultPath.toAbsolutePath().toString();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBackupDirectory() {
        if (backupDirectory == null || backupDirectory.isBlank()) {
            return resolveDefaultBackupDirectory();
        }
        return backupDirectory;
    }

    public void setBackupDirectory(String backupDirectory) {
        this.backupDirectory = backupDirectory;
    }

    public File getBackupDirectoryFile() {
        File dir = new File(getBackupDirectory());
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public LocalTime getScheduleTime() {
        return scheduleTime != null ? scheduleTime : LocalTime.of(21, 0);
    }

    public void setScheduleTime(LocalTime scheduleTime) {
        this.scheduleTime = scheduleTime != null ? scheduleTime : LocalTime.of(21, 0);
    }

    public String getFormattedScheduleTime() {
        return getScheduleTime().format(TIME_FORMATTER);
    }

    public void setScheduleTimeFromString(String timeStr) {
        if (timeStr == null || timeStr.isBlank()) {
            this.scheduleTime = LocalTime.of(21, 0);
            return;
        }
        try {
            this.scheduleTime = LocalTime.parse(timeStr.trim(), TIME_FORMATTER);
        } catch (Exception e) {
            this.scheduleTime = LocalTime.of(21, 0);
        }
    }

    public int getRetentionDaily() {
        return retentionDaily > 0 ? retentionDaily : 7;
    }

    public void setRetentionDaily(int retentionDaily) {
        this.retentionDaily = Math.max(1, retentionDaily);
    }

    public int getRetentionWeekly() {
        return retentionWeekly > 0 ? retentionWeekly : 4;
    }

    public void setRetentionWeekly(int retentionWeekly) {
        this.retentionWeekly = Math.max(1, retentionWeekly);
    }

    public int getRetentionMonthly() {
        return retentionMonthly > 0 ? retentionMonthly : 12;
    }

    public void setRetentionMonthly(int retentionMonthly) {
        this.retentionMonthly = Math.max(1, retentionMonthly);
    }

    public String getCustomMysqlDumpPath() {
        return customMysqlDumpPath;
    }

    public void setCustomMysqlDumpPath(String customMysqlDumpPath) {
        this.customMysqlDumpPath = customMysqlDumpPath != null ? customMysqlDumpPath.trim() : "";
    }

    public String getCustomMysqlPath() {
        return customMysqlPath;
    }

    public void setCustomMysqlPath(String customMysqlPath) {
        this.customMysqlPath = customMysqlPath != null ? customMysqlPath.trim() : "";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BackupConfig that)) return false;
        return enabled == that.enabled &&
                retentionDaily == that.retentionDaily &&
                retentionWeekly == that.retentionWeekly &&
                retentionMonthly == that.retentionMonthly &&
                Objects.equals(backupDirectory, that.backupDirectory) &&
                Objects.equals(scheduleTime, that.scheduleTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enabled, backupDirectory, scheduleTime, retentionDaily, retentionWeekly, retentionMonthly);
    }

    @Override
    public String toString() {
        return "BackupConfig{" +
                "enabled=" + enabled +
                ", backupDirectory='" + backupDirectory + '\'' +
                ", scheduleTime=" + scheduleTime +
                ", retentionDaily=" + retentionDaily +
                ", retentionWeekly=" + retentionWeekly +
                ", retentionMonthly=" + retentionMonthly +
                '}';
    }
}

