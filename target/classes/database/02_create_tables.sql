-- ==============================================================================
-- Bajimandi Management System - Table Definitions
-- File: 02_create_tables.sql
-- ==============================================================================

USE `bajimandi_db`;

-- 1. app_users
CREATE TABLE IF NOT EXISTS `app_users` (
    `user_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `username` VARCHAR(50) NOT NULL UNIQUE,
    `password_hash` VARCHAR(255) NOT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. shop_settings
CREATE TABLE IF NOT EXISTS `shop_settings` (
    `setting_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `shop_name` VARCHAR(150) NOT NULL,
    `owner_name` VARCHAR(150) NOT NULL,
    `shop_number` VARCHAR(50) NULL,
    `address` TEXT NULL,
    `mobile` VARCHAR(15) NULL,
    `bill_prefix` VARCHAR(20) NOT NULL DEFAULT 'BILL-',
    `language` VARCHAR(10) NOT NULL DEFAULT 'en'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. farmers
CREATE TABLE IF NOT EXISTS `farmers` (
    `farmer_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `farmer_name` VARCHAR(150) NOT NULL,
    `mobile` VARCHAR(15) NULL,
    `village` VARCHAR(100) NOT NULL,
    `address` TEXT NULL,
    `notes` TEXT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. commodities
CREATE TABLE IF NOT EXISTS `commodities` (
    `commodity_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `commodity_name` VARCHAR(100) NOT NULL UNIQUE,
    `marathi_name` VARCHAR(100) NULL,
    `unit` VARCHAR(20) NOT NULL DEFAULT 'KG',
    `description` TEXT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. expense_categories
CREATE TABLE IF NOT EXISTS `expense_categories` (
    `expense_category_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `category_name` VARCHAR(100) NOT NULL UNIQUE,
    `marathi_name` VARCHAR(100) NULL,
    `description` TEXT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. bills
CREATE TABLE IF NOT EXISTS `bills` (
    `bill_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `bill_no` VARCHAR(50) NOT NULL UNIQUE,
    `farmer_id` BIGINT NOT NULL,
    `bill_date` DATE NOT NULL,
    `gross_total` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `expense_total` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `net_payable` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    `notes` TEXT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `finalized_at` TIMESTAMP NULL,
    CONSTRAINT `fk_bills_farmer`
        FOREIGN KEY (`farmer_id`) REFERENCES `farmers` (`farmer_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. bill_items
CREATE TABLE IF NOT EXISTS `bill_items` (
    `bill_item_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `bill_id` BIGINT NOT NULL,
    `commodity_id` BIGINT NOT NULL,
    `bag_count` INT NOT NULL DEFAULT 0,
    `net_weight_kg` DECIMAL(10, 3) NOT NULL DEFAULT 0.000,
    `rate_per_10kg` DECIMAL(12, 2) NOT NULL,
    `rate_unit` VARCHAR(20) NOT NULL DEFAULT 'PER_10_KG',
    `line_total` DECIMAL(12, 2) NOT NULL,
    CONSTRAINT `fk_bill_items_bill`
        FOREIGN KEY (`bill_id`) REFERENCES `bills` (`bill_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_bill_items_commodity`
        FOREIGN KEY (`commodity_id`) REFERENCES `commodities` (`commodity_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. bill_expenses
CREATE TABLE IF NOT EXISTS `bill_expenses` (
    `bill_expense_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `bill_id` BIGINT NOT NULL,
    `expense_category_id` BIGINT NOT NULL,
    `amount` DECIMAL(12, 2) NOT NULL,
    `description` VARCHAR(255) NULL,
    CONSTRAINT `fk_bill_expenses_bill`
        FOREIGN KEY (`bill_id`) REFERENCES `bills` (`bill_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_bill_expenses_category`
        FOREIGN KEY (`expense_category_id`) REFERENCES `expense_categories` (`expense_category_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. payments
CREATE TABLE IF NOT EXISTS `payments` (
    `payment_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `farmer_id` BIGINT NOT NULL,
    `payment_date` DATE NOT NULL,
    `amount` DECIMAL(12, 2) NOT NULL,
    `payment_mode` VARCHAR(20) NOT NULL DEFAULT 'CASH',
    `reference_number` VARCHAR(100) NULL,
    `notes` TEXT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_payments_farmer`
        FOREIGN KEY (`farmer_id`) REFERENCES `farmers` (`farmer_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. payment_allocations
CREATE TABLE IF NOT EXISTS `payment_allocations` (
    `allocation_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `payment_id` BIGINT NOT NULL,
    `bill_id` BIGINT NOT NULL,
    `allocated_amount` DECIMAL(12, 2) NOT NULL,
    CONSTRAINT `fk_alloc_payment`
        FOREIGN KEY (`payment_id`) REFERENCES `payments` (`payment_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_alloc_bill`
        FOREIGN KEY (`bill_id`) REFERENCES `bills` (`bill_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. customers
CREATE TABLE IF NOT EXISTS `customers` (
    `customer_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `customer_name` VARCHAR(150) NOT NULL,
    `mobile` VARCHAR(15) NULL,
    `business_name` VARCHAR(150) NULL,
    `address` TEXT NULL,
    `village` VARCHAR(100) NULL,
    `credit_limit` DECIMAL(12, 2) NULL,
    `opening_balance` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `opening_balance_date` DATE NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. customer_sales
CREATE TABLE IF NOT EXISTS `customer_sales` (
    `sale_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `invoice_no` VARCHAR(50) NOT NULL UNIQUE,
    `customer_id` BIGINT NOT NULL,
    `sale_date` DATE NOT NULL,
    `due_date` DATE NULL,
    `gross_total` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `discount_amount` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `net_total` DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    `notes` TEXT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `finalized_at` TIMESTAMP NULL,
    CONSTRAINT `fk_sales_customer`
        FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. customer_sale_items
CREATE TABLE IF NOT EXISTS `customer_sale_items` (
    `sale_item_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `sale_id` BIGINT NOT NULL,
    `commodity_id` BIGINT NOT NULL,
    `bag_count` INT NOT NULL DEFAULT 0,
    `quantity_kg` DECIMAL(10, 3) NOT NULL DEFAULT 0.000,
    `rate_per_10kg` DECIMAL(12, 2) NOT NULL,
    `rate_unit` VARCHAR(20) NOT NULL DEFAULT 'PER_10_KG',
    `line_total` DECIMAL(12, 2) NOT NULL,
    CONSTRAINT `fk_sale_items_sale`
        FOREIGN KEY (`sale_id`) REFERENCES `customer_sales` (`sale_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_sale_items_commodity`
        FOREIGN KEY (`commodity_id`) REFERENCES `commodities` (`commodity_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 14. customer_receipts
CREATE TABLE IF NOT EXISTS `customer_receipts` (
    `receipt_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `receipt_number` VARCHAR(50) NULL UNIQUE,
    `customer_id` BIGINT NOT NULL,
    `receipt_date` DATE NOT NULL,
    `amount` DECIMAL(12, 2) NOT NULL,
    `payment_mode` VARCHAR(20) NOT NULL DEFAULT 'CASH',
    `reference_number` VARCHAR(100) NULL,
    `notes` TEXT NULL,
    `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    `reversed_at` TIMESTAMP NULL,
    `reversal_reason` TEXT NULL,
    `reversed_by` BIGINT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_receipts_customer`
        FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_receipts_reversed_by`
        FOREIGN KEY (`reversed_by`) REFERENCES `app_users` (`user_id`)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15. customer_payment_allocations
CREATE TABLE IF NOT EXISTS `customer_payment_allocations` (
    `allocation_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `receipt_id` BIGINT NOT NULL,
    `sale_id` BIGINT NOT NULL,
    `allocated_amount` DECIMAL(12, 2) NOT NULL,
    CONSTRAINT `fk_cust_alloc_receipt`
        FOREIGN KEY (`receipt_id`) REFERENCES `customer_receipts` (`receipt_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_cust_alloc_sale`
        FOREIGN KEY (`sale_id`) REFERENCES `customer_sales` (`sale_id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 16. audit_logs
CREATE TABLE IF NOT EXISTS `audit_logs` (
    `audit_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id` BIGINT NULL,
    `action_type` VARCHAR(50) NOT NULL,
    `module_name` VARCHAR(50) NOT NULL,
    `record_id` VARCHAR(50) NOT NULL,
    `old_values` JSON NULL,
    `new_values` JSON NULL,
    `description` TEXT NULL,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_audit_user`
        FOREIGN KEY (`user_id`) REFERENCES `app_users` (`user_id`)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

