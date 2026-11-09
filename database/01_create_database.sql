-- ==============================================================================
-- Bajimandi Management System - Database Creation Script
-- File: 01_create_database.sql
-- Phase 2: Database Initialization & Dedicated Application User Setup
-- Run as: MySQL root / administrator
-- ==============================================================================

-- 1. Create the application database with UTF8MB4 character set
CREATE DATABASE IF NOT EXISTS `bajimandi_db`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- 2. Create the dedicated non-root application user
-- SECURITY RULE: Do not use the MySQL root account for application runtime!
CREATE USER IF NOT EXISTS 'bajimandi_user'@'localhost'
    IDENTIFIED BY 'bajimandi_secure_pass123';

-- 3. Grant schema privileges on bajimandi_db
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP, CREATE VIEW, SHOW VIEW
    ON `bajimandi_db`.*
    TO 'bajimandi_user'@'localhost';

-- 4. Apply privilege changes
FLUSH PRIVILEGES;

-- 5. Switch to bajimandi_db for subsequent execution
USE `bajimandi_db`;

-- 6. Verification
SELECT 'Database bajimandi_db and user bajimandi_user initialized successfully.' AS `Status`;

