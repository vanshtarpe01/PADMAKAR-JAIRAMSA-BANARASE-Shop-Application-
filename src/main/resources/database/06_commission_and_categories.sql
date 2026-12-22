-- ============================================================================
-- Bajimandi Dalal Management System - Phase 15.1: Commission & Varieties Schema
-- ============================================================================

USE `bajimandi_db`;

-- 1. Create commodity_categories table for varieties
CREATE TABLE IF NOT EXISTS `commodity_categories` (
    `category_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `commodity_id` BIGINT NOT NULL,
    `category_name` VARCHAR(100) NOT NULL,
    `marathi_name` VARCHAR(150) NULL,
    `description` TEXT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_comm_cat_commodity`
        FOREIGN KEY (`commodity_id`) REFERENCES `commodities` (`commodity_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `uq_commodity_category_name`
        UNIQUE (`commodity_id`, `category_name`),
    INDEX `idx_comm_cat_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Insert Default Commission Configuration into mandi_settings
INSERT INTO `mandi_settings` (`setting_key`, `setting_value`, `description`)
VALUES
    ('commission.default_percentage', '2.00', 'Default Dalal Commission percentage on farmer gross sales'),
    ('commission.available_percentages', '1, 1.5, 2, 2.5, 3, 4, 5', 'Comma-separated selectable commission percentages in billing')
ON DUPLICATE KEY UPDATE `setting_key` = `mandi_settings`.`setting_key`;

-- 3. Seed Initial Categories/Varieties for Brinjal, Tomato, and Chilli
-- Brinjal (वांगे)
INSERT INTO `commodity_categories` (`commodity_id`, `category_name`, `marathi_name`, `status`)
SELECT c.commodity_id, v.category_name, v.marathi_name, 'ACTIVE'
FROM `commodities` c
CROSS JOIN (
    SELECT 'Gavrani' AS category_name, 'गावराणी' AS marathi_name
    UNION ALL SELECT 'Aghori', 'आघोरी'
    UNION ALL SELECT 'Bhatai - Small', 'भटाई - छोटे'
    UNION ALL SELECT 'Kategiri', 'काटेगिरी'
    UNION ALL SELECT 'Other', 'इतर'
) v
WHERE c.commodity_name = 'Brinjal'
ON DUPLICATE KEY UPDATE `category_name` = `commodity_categories`.`category_name`;

-- Tomato (टोमॅटो)
INSERT INTO `commodity_categories` (`commodity_id`, `category_name`, `marathi_name`, `status`)
SELECT c.commodity_id, v.category_name, v.marathi_name, 'ACTIVE'
FROM `commodities` c
CROSS JOIN (
    SELECT 'Deshi' AS category_name, 'देशी' AS marathi_name
    UNION ALL SELECT 'Hybrid', 'हायब्रीड'
    UNION ALL SELECT 'Large', 'मोठे'
    UNION ALL SELECT 'Small', 'छोटे'
) v
WHERE c.commodity_name = 'Tomato'
ON DUPLICATE KEY UPDATE `category_name` = `commodity_categories`.`category_name`;

-- Green Chilli (हिरवी मिरची)
INSERT INTO `commodity_categories` (`commodity_id`, `category_name`, `marathi_name`, `status`)
SELECT c.commodity_id, v.category_name, v.marathi_name, 'ACTIVE'
FROM `commodities` c
CROSS JOIN (
    SELECT 'Green' AS category_name, 'हिरवी' AS marathi_name
    UNION ALL SELECT 'Red', 'लाल'
    UNION ALL SELECT 'Deshi', 'देशी'
) v
WHERE c.commodity_name = 'Green Chilli'
ON DUPLICATE KEY UPDATE `category_name` = `commodity_categories`.`category_name`;
