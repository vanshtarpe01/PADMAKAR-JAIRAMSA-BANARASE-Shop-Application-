-- ============================================================================
-- Bajimandi Dalal Management System - Phase 14: Backup & Restore Schema
-- padmakar jairamsa banarase shop application
-- ============================================================================

-- 1. backup_history: Tracks all backup artifacts, statuses, and verification integrity
CREATE TABLE IF NOT EXISTS `backup_history` (
    `backup_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `filename` VARCHAR(255) NOT NULL,
    `file_path` VARCHAR(500) NOT NULL,
    `file_size` BIGINT NOT NULL DEFAULT 0,
    `backup_type` VARCHAR(50) NOT NULL,          -- 'SCHEDULED', 'MANUAL', 'PRE_RESTORE'
    `status` VARCHAR(50) NOT NULL,               -- 'SUCCESS', 'FAILED', 'VERIFIED', 'INVALID'
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `verification_date` TIMESTAMP NULL,
    `checksum_sha256` VARCHAR(64) NULL,
    `encryption_algo` VARCHAR(50) NOT NULL DEFAULT 'AES-256-GCM',
    `error_details` TEXT NULL,
    `duration_ms` BIGINT NOT NULL DEFAULT 0,
    INDEX `idx_backup_created_at` (`created_at` DESC),
    INDEX `idx_backup_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. mandi_settings: Key-Value store for application and backup configurations
CREATE TABLE IF NOT EXISTS `mandi_settings` (
    `setting_key` VARCHAR(100) NOT NULL PRIMARY KEY,
    `setting_value` TEXT NULL,
    `description` VARCHAR(255) NULL,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Initial default settings for automated backup configuration
INSERT INTO `mandi_settings` (`setting_key`, `setting_value`, `description`)
VALUES
    ('backup.enabled', 'true', 'Whether automatic database backup is enabled'),
    ('backup.schedule_time', '21:00', 'Daily scheduled time for automatic backups (24-hour format HH:mm)'),
    ('backup.retention_daily', '7', 'Number of daily backups to retain'),
    ('backup.retention_weekly', '4', 'Number of weekly backups to retain'),
    ('backup.retention_monthly', '12', 'Number of monthly backups to retain'),
    ('backup.directory', '', 'Custom directory for storing backups')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);

