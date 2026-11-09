-- ==============================================================================
-- Bajimandi Management System - Database Initialization Script
-- Phase 1: Database Setup and Dedicated Application User Creation
-- Execute this script as root / administrator in MySQL Workbench or MySQL Shell.
-- ==============================================================================

-- 1. Create the application database if it doesn't already exist
CREATE DATABASE IF NOT EXISTS `bajimandi_db`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- 2. Create the dedicated non-root application user
-- IMPORTANT: Never use the root account for day-to-day desktop application operations.
CREATE USER IF NOT EXISTS 'bajimandi_user'@'localhost'
    IDENTIFIED BY 'bajimandi_secure_pass123';

-- 3. Grant required privileges on the application database only
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP
    ON `bajimandi_db`.*
    TO 'bajimandi_user'@'localhost';

-- 4. Apply privilege changes
FLUSH PRIVILEGES;

-- 5. Verification query
SELECT User, Host FROM mysql.user WHERE User = 'bajimandi_user';

