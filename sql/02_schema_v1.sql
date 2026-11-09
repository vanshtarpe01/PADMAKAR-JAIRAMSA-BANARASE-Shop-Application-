-- ==============================================================================
-- Bajimandi Management System - Schema Migration V1
-- Phase 2: Master Data Entities and Schema Versioning
-- Target Database: bajimandi_db (MySQL 8.x)
-- ==============================================================================

-- 1. Schema Version Tracking Table
CREATE TABLE IF NOT EXISTS `schema_version` (
    `version` INT NOT NULL PRIMARY KEY,
    `description` VARCHAR(255) NOT NULL,
    `applied_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. System Users Table (Admin & Shop Operators)
CREATE TABLE IF NOT EXISTS `users` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(50) NOT NULL UNIQUE,
    `password_hash` VARCHAR(255) NOT NULL,
    `full_name` VARCHAR(100) NOT NULL,
    `role` VARCHAR(20) NOT NULL DEFAULT 'OPERATOR', -- 'ADMIN', 'OPERATOR'
    `contact_number` VARCHAR(15) NULL,
    `active` BOOLEAN NOT NULL DEFAULT TRUE,
    `last_login_at` TIMESTAMP NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_users_username` (`username`),
    INDEX `idx_users_role` (`role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Commodities / Produce Master Table (Vegetables, Fruits, Produce)
CREATE TABLE IF NOT EXISTS `commodities` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `name` VARCHAR(100) NOT NULL UNIQUE,
    `local_name` VARCHAR(100) NULL, -- Local language Marathi name (e.g. कांदा, टोमॅटो)
    `default_unit` VARCHAR(20) NOT NULL DEFAULT 'BAG', -- 'BAG', 'CRATE', 'QUINTAL', 'KG', 'NAG'
    `default_rate` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `active` BOOLEAN NOT NULL DEFAULT TRUE,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_commodities_name` (`name`),
    INDEX `idx_commodities_active` (`active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Farmers Master Table (Shetkari / Produce Suppliers)
CREATE TABLE IF NOT EXISTS `farmers` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `farmer_code` VARCHAR(20) NOT NULL UNIQUE, -- e.g. F0001, F0002
    `name` VARCHAR(150) NOT NULL,
    `father_name` VARCHAR(150) NULL,
    `village` VARCHAR(100) NOT NULL,
    `mobile_number` VARCHAR(15) NULL,
    `alternate_number` VARCHAR(15) NULL,
    `opening_balance` DECIMAL(12, 2) NOT NULL DEFAULT 0.00, -- Positive: Dalal owes Farmer, Negative: Farmer owes Dalal
    `current_balance` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `bank_name` VARCHAR(100) NULL,
    `account_number` VARCHAR(50) NULL,
    `ifsc_code` VARCHAR(20) NULL,
    `notes` TEXT NULL,
    `active` BOOLEAN NOT NULL DEFAULT TRUE,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_farmers_code` (`farmer_code`),
    INDEX `idx_farmers_name` (`name`),
    INDEX `idx_farmers_village` (`village`),
    INDEX `idx_farmers_mobile` (`mobile_number`),
    INDEX `idx_farmers_active` (`active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Customers / Buyers Master Table (Kharedidar / Wholesale Buyers)
CREATE TABLE IF NOT EXISTS `customers` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `customer_code` VARCHAR(20) NOT NULL UNIQUE, -- e.g. C0001, C0002
    `name` VARCHAR(150) NOT NULL,
    `shop_name` VARCHAR(150) NULL,
    `market_location` VARCHAR(150) NULL,
    `mobile_number` VARCHAR(15) NULL,
    `credit_limit` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `opening_balance` DECIMAL(12, 2) NOT NULL DEFAULT 0.00, -- Positive: Customer owes Dalal (Udhari)
    `current_balance` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `notes` TEXT NULL,
    `active` BOOLEAN NOT NULL DEFAULT TRUE,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_customers_code` (`customer_code`),
    INDEX `idx_customers_name` (`name`),
    INDEX `idx_customers_shop` (`shop_name`),
    INDEX `idx_customers_mobile` (`mobile_number`),
    INDEX `idx_customers_active` (`active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Mandi Settings Table (Rates, APMC License, Shop Branding)
CREATE TABLE IF NOT EXISTS `mandi_settings` (
    `setting_key` VARCHAR(100) NOT NULL PRIMARY KEY,
    `setting_value` TEXT NOT NULL,
    `description` VARCHAR(255) NULL,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

