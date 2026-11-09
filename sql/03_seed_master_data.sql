-- ==============================================================================
-- Bajimandi Management System - Seed Master Data
-- Phase 2: Master Seeds (Admin User, Standard Produce Commodities, Mandi Rates)
-- ==============================================================================

-- 1. Register Schema Migration Version 1
INSERT INTO `schema_version` (`version`, `description`)
VALUES (1, 'Initial Schema V1: Users, Commodities, Farmers, Customers, Mandi Settings')
ON DUPLICATE KEY UPDATE `description` = VALUES(`description`);

-- 2. Seed Default Administrator Account (Default password: admin123)
-- Hash generated using BCrypt work factor 12
INSERT INTO `users` (`username`, `password_hash`, `full_name`, `role`, `contact_number`, `active`)
VALUES (
    'admin',
    '$2a$12$zWyK9vbI/z12/CXQhRZ.m.5rCFr/cJIPj3pIdQKEH0MZs4R8B5dHa',
    'Padmakar Jairamsa Banarase',
    'ADMIN',
    '9876543210',
    TRUE
)
ON DUPLICATE KEY UPDATE `full_name` = VALUES(`full_name`);

-- 3. Seed Default Mandi Business Settings & APMC Commission Rates
INSERT INTO `mandi_settings` (`setting_key`, `setting_value`, `description`)
VALUES
    ('shop.name', 'Padmakar Jairamsa Banarase', 'Shop and firm trading name'),
    ('shop.tagline', 'Mandi Commission Agent & Wholesale Vegetable Merchant', 'Sub-header printed on bills and reports'),
    ('shop.mandi_name', 'Krishi Utpanna Bajar Samiti (APMC Yard)', 'Name of local mandi market yard'),
    ('shop.apmc_license_no', 'APMC/PJB/2026/01', 'Official APMC Commission Agent License Number'),
    ('shop.contact_phone', '9876543210', 'Primary contact phone for bills and sms reminders'),
    ('shop.address', 'Shop No. 12, Main Vegetable Market Yard', 'Shop physical location in market yard'),
    ('rates.commission.percent', '6.00', 'Standard farmer bill commission (Aadath / Dalali) percentage'),
    ('rates.hamali.per_bag', '5.00', 'Standard porterage charge (Hamali) per bag or crate in INR'),
    ('rates.tolai.per_bag', '2.00', 'Standard weighing charge (Tolai) per bag or crate in INR')
ON DUPLICATE KEY UPDATE `setting_value` = VALUES(`setting_value`);

-- 4. Seed Standard Vegetable Commodities
INSERT INTO `commodities` (`name`, `local_name`, `default_unit`, `default_rate`, `active`)
VALUES
    ('Tomato', 'टोमॅटो', 'CRATE', 350.00, TRUE),
    ('Onion', 'कांदा', 'BAG', 1200.00, TRUE),
    ('Potato', 'बटाटा', 'BAG', 950.00, TRUE),
    ('Green Chilli', 'हिरवी मिरची', 'BAG', 800.00, TRUE),
    ('Ginger', 'आले', 'BAG', 2200.00, TRUE),
    ('Garlic', 'लसूण', 'BAG', 4500.00, TRUE),
    ('Cabbage', 'कोबी', 'BAG', 400.00, TRUE),
    ('Cauliflower', 'फ्लॉवर', 'BAG', 500.00, TRUE),
    ('Brinjal', 'वांगे', 'BAG', 600.00, TRUE),
    ('Coriander', 'कोथिंबीर', 'NAG', 15.00, TRUE),
    ('Fenugreek', 'मेथी', 'NAG', 12.00, TRUE),
    ('Bitter Gourd', 'कारले', 'BAG', 750.00, TRUE),
    ('Ridge Gourd', 'दोडके', 'BAG', 700.00, TRUE),
    ('Bottle Gourd', 'दुधी भोपळा', 'BAG', 450.00, TRUE)
ON DUPLICATE KEY UPDATE `local_name` = VALUES(`local_name`);

