-- ==============================================================================
-- Bajimandi Management System - Database Creation Script
-- File: 01_create_database.sql
-- ==============================================================================

CREATE DATABASE IF NOT EXISTS `bajimandi_db`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'bajimandi_user'@'localhost'
    IDENTIFIED BY 'bajimandi_secure_pass123';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP, CREATE VIEW, SHOW VIEW
    ON `bajimandi_db`.*
    TO 'bajimandi_user'@'localhost';

FLUSH PRIVILEGES;

USE `bajimandi_db`;

