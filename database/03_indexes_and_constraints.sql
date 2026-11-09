-- ==============================================================================
-- Bajimandi Management System - Indexes & Constraints
-- File: 03_indexes_and_constraints.sql
-- Phase 2: Performance Indexes, Check Constraints, and Uniqueness Rules
-- ==============================================================================

USE `bajimandi_db`;

-- ------------------------------------------------------------------------------
-- 1. Check Constraints for Financial & Status Integrity
-- ------------------------------------------------------------------------------

-- Master Table Constraints
ALTER TABLE `farmers`
    ADD CONSTRAINT `chk_farmers_status`
        CHECK (`status` IN ('ACTIVE', 'INACTIVE'));

ALTER TABLE `commodities`
    ADD CONSTRAINT `chk_commodities_status`
        CHECK (`status` IN ('ACTIVE', 'INACTIVE'));

ALTER TABLE `expense_categories`
    ADD CONSTRAINT `chk_expense_categories_status`
        CHECK (`status` IN ('ACTIVE', 'INACTIVE'));

-- Farmer Billing Constraints
ALTER TABLE `bills`
    ADD CONSTRAINT `chk_bills_status`
        CHECK (`status` IN ('DRAFT', 'FINALIZED', 'CANCELLED')),
    ADD CONSTRAINT `chk_bills_gross_total`
        CHECK (`gross_total` >= 0.00),
    ADD CONSTRAINT `chk_bills_expense_total`
        CHECK (`expense_total` >= 0.00),
    ADD CONSTRAINT `chk_bills_net_payable`
        CHECK (`net_payable` >= 0.00);

ALTER TABLE `bill_items`
    ADD CONSTRAINT `chk_bill_items_bag_count`
        CHECK (`bag_count` >= 0),
    ADD CONSTRAINT `chk_bill_items_net_weight`
        CHECK (`net_weight_kg` > 0.000),
    ADD CONSTRAINT `chk_bill_items_rate`
        CHECK (`rate_per_10kg` >= 0.00),
    ADD CONSTRAINT `chk_bill_items_line_total`
        CHECK (`line_total` >= 0.00);

ALTER TABLE `bill_expenses`
    ADD CONSTRAINT `chk_bill_expenses_amount`
        CHECK (`amount` >= 0.00);

ALTER TABLE `payments`
    ADD CONSTRAINT `chk_payments_amount`
        CHECK (`amount` > 0.00),
    ADD CONSTRAINT `chk_payments_mode`
        CHECK (`payment_mode` IN ('CASH', 'UPI', 'BANK'));

ALTER TABLE `payment_allocations`
    ADD CONSTRAINT `chk_payment_alloc_amount`
        CHECK (`allocated_amount` > 0.00),
    ADD CONSTRAINT `uq_payment_bill_allocation`
        UNIQUE (`payment_id`, `bill_id`);

-- Customer & Udhari Constraints
ALTER TABLE `customers`
    ADD CONSTRAINT `chk_customers_status`
        CHECK (`status` IN ('ACTIVE', 'INACTIVE')),
    ADD CONSTRAINT `chk_customers_credit_limit`
        CHECK (`credit_limit` IS NULL OR `credit_limit` >= 0.00),
    ADD CONSTRAINT `chk_customers_opening_balance`
        CHECK (`opening_balance` >= 0.00);

ALTER TABLE `customer_sales`
    ADD CONSTRAINT `chk_sales_status`
        CHECK (`status` IN ('DRAFT', 'FINALIZED', 'CANCELLED')),
    ADD CONSTRAINT `chk_sales_gross_total`
        CHECK (`gross_total` >= 0.00),
    ADD CONSTRAINT `chk_sales_discount`
        CHECK (`discount_amount` >= 0.00),
    ADD CONSTRAINT `chk_sales_net_total`
        CHECK (`net_total` >= 0.00);

ALTER TABLE `customer_sale_items`
    ADD CONSTRAINT `chk_sale_items_qty`
        CHECK (`quantity_kg` > 0.000),
    ADD CONSTRAINT `chk_sale_items_rate`
        CHECK (`rate_per_10kg` >= 0.00),
    ADD CONSTRAINT `chk_sale_items_line_total`
        CHECK (`line_total` >= 0.00);

ALTER TABLE `customer_receipts`
    ADD CONSTRAINT `chk_receipts_amount`
        CHECK (`amount` > 0.00),
    ADD CONSTRAINT `chk_receipts_mode`
        CHECK (`payment_mode` IN ('CASH', 'UPI', 'BANK'));

ALTER TABLE `customer_payment_allocations`
    ADD CONSTRAINT `chk_cust_alloc_amount`
        CHECK (`allocated_amount` > 0.00),
    ADD CONSTRAINT `uq_receipt_sale_allocation`
        UNIQUE (`receipt_id`, `sale_id`);

-- ------------------------------------------------------------------------------
-- 2. Query Performance Indexes
-- ------------------------------------------------------------------------------

-- Farmer & Bill Indexes
CREATE INDEX `idx_farmers_name` ON `farmers` (`farmer_name`);
CREATE INDEX `idx_farmers_mobile` ON `farmers` (`mobile`);
CREATE INDEX `idx_farmers_village` ON `farmers` (`village`);
CREATE INDEX `idx_farmers_status` ON `farmers` (`status`);

CREATE INDEX `idx_bills_farmer_date` ON `bills` (`farmer_id`, `bill_date`);
CREATE INDEX `idx_bills_date` ON `bills` (`bill_date`);
CREATE INDEX `idx_bills_status` ON `bills` (`status`);

CREATE INDEX `idx_bill_items_commodity` ON `bill_items` (`commodity_id`);
CREATE INDEX `idx_bill_expenses_cat` ON `bill_expenses` (`expense_category_id`);

CREATE INDEX `idx_payments_farmer_date` ON `payments` (`farmer_id`, `payment_date`);
CREATE INDEX `idx_payments_date` ON `payments` (`payment_date`);

CREATE INDEX `idx_alloc_bill` ON `payment_allocations` (`bill_id`);

-- Customer & Sales Indexes
CREATE INDEX `idx_customers_name` ON `customers` (`customer_name`);
CREATE INDEX `idx_customers_mobile` ON `customers` (`mobile`);
CREATE INDEX `idx_customers_business` ON `customers` (`business_name`);
CREATE INDEX `idx_customers_village` ON `customers` (`village`);
CREATE INDEX `idx_customers_status` ON `customers` (`status`);

CREATE INDEX `idx_sales_customer_date` ON `customer_sales` (`customer_id`, `sale_date`);
CREATE INDEX `idx_sales_date` ON `customer_sales` (`sale_date`);
CREATE INDEX `idx_sales_status` ON `customer_sales` (`status`);

CREATE INDEX `idx_sale_items_commodity` ON `customer_sale_items` (`commodity_id`);

CREATE INDEX `idx_receipts_customer_date` ON `customer_receipts` (`customer_id`, `receipt_date`);
CREATE INDEX `idx_receipts_date` ON `customer_receipts` (`receipt_date`);

CREATE INDEX `idx_cust_alloc_sale` ON `customer_payment_allocations` (`sale_id`);

-- Audit Log Indexes
CREATE INDEX `idx_audit_module_rec` ON `audit_logs` (`module_name`, `record_id`);
CREATE INDEX `idx_audit_created` ON `audit_logs` (`created_at`);
CREATE INDEX `idx_audit_user` ON `audit_logs` (`user_id`);

