-- ==============================================================================
-- Bajimandi Management System - Initial Master Data
-- File: 04_initial_master_data.sql
-- Phase 2: System Users, Shop Profile, Expense Categories, and Standard Produce
-- NOTE: No dummy farmer or customer financial transactional records are inserted.
-- ==============================================================================

USE `bajimandi_db`;

-- ------------------------------------------------------------------------------
-- 1. Initial Administrator User (Default Password: admin123)
-- Password hashed using BCrypt (Work Factor 12)
-- ------------------------------------------------------------------------------
INSERT INTO `app_users` (`username`, `password_hash`, `created_at`, `updated_at`)
VALUES (
    'admin',
    '$2a$12$zWyK9vbI/z12/CXQhRZ.m.5rCFr/cJIPj3pIdQKEH0MZs4R8B5dHa',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON DUPLICATE KEY UPDATE `password_hash` = VALUES(`password_hash`);

-- ------------------------------------------------------------------------------
-- 2. Initial Shop Settings (Single Record)
-- ------------------------------------------------------------------------------
INSERT INTO `shop_settings` (
    `setting_id`, `shop_name`, `owner_name`, `shop_number`, `address`, `mobile`, `bill_prefix`, `language`
) VALUES (
    1,
    'Padmakar Jairamsa Banarase',
    'Padmakar Jairamsa Banarase',
    'Shop No. 12',
    'Main Vegetable Market Yard, APMC Yard',
    '9876543210',
    'PJB-',
    'en'
)
ON DUPLICATE KEY UPDATE
    `shop_name` = VALUES(`shop_name`),
    `owner_name` = VALUES(`owner_name`);

-- ------------------------------------------------------------------------------
-- 3. Common Mandi Expense Categories (Deductions on Farmer Bills)
-- ------------------------------------------------------------------------------
INSERT INTO `expense_categories` (`category_name`, `marathi_name`, `status`)
VALUES
    ('Hamali', 'हमाली (मजुरी)', 'ACTIVE'),
    ('Vehicle Rent', 'गाडी भाडे', 'ACTIVE'),
    ('Mapai', 'मापाई / तोलाई', 'ACTIVE'),
    ('Vehicle Slip', 'गाडी पावती', 'ACTIVE'),
    ('Adhat Charges', 'आडत / दलाली', 'ACTIVE'),
    ('Other Expenses', 'इतर खर्च', 'ACTIVE')
ON DUPLICATE KEY UPDATE `marathi_name` = VALUES(`marathi_name`);

-- ------------------------------------------------------------------------------
-- 4. Initial Example Commodities (Produce Catalog)
-- ------------------------------------------------------------------------------
INSERT INTO `commodities` (`commodity_name`, `marathi_name`, `unit`, `status`)
VALUES
    ('Tomato', 'टोमॅटो', 'CRATE', 'ACTIVE'),
    ('Onion', 'कांदा', 'BAG', 'ACTIVE'),
    ('Potato', 'बटाटा', 'BAG', 'ACTIVE'),
    ('Green Chilli', 'हिरवी मिरची', 'BAG', 'ACTIVE'),
    ('Ginger', 'आले', 'BAG', 'ACTIVE'),
    ('Garlic', 'लसूण', 'BAG', 'ACTIVE'),
    ('Cabbage', 'कोबी', 'BAG', 'ACTIVE'),
    ('Cauliflower', 'फ्लॉवर', 'BAG', 'ACTIVE'),
    ('Brinjal', 'वांगे', 'BAG', 'ACTIVE'),
    ('Coriander', 'कोथिंबीर', 'NAG', 'ACTIVE'),
    ('Fenugreek', 'मेथी', 'NAG', 'ACTIVE')
ON DUPLICATE KEY UPDATE `marathi_name` = VALUES(`marathi_name`);

