package com.bajimandi.pjb.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseHealthCheckerTest {

    @Test
    @DisplayName("DatabaseHealthChecker should enforce all 16 required core tables in specification")
    void testRequiredTablesList() {
        Set<String> required = DatabaseHealthChecker.REQUIRED_TABLES;

        assertEquals(16, required.size(), "Specification requires exactly 16 core tables");

        // Application & Master
        assertTrue(required.contains("app_users"));
        assertTrue(required.contains("shop_settings"));
        assertTrue(required.contains("farmers"));
        assertTrue(required.contains("commodities"));
        assertTrue(required.contains("expense_categories"));

        // Farmer Billing & Payments
        assertTrue(required.contains("bills"));
        assertTrue(required.contains("bill_items"));
        assertTrue(required.contains("bill_expenses"));
        assertTrue(required.contains("payments"));
        assertTrue(required.contains("payment_allocations"));

        // Customer & Udhari
        assertTrue(required.contains("customers"));
        assertTrue(required.contains("customer_sales"));
        assertTrue(required.contains("customer_sale_items"));
        assertTrue(required.contains("customer_receipts"));
        assertTrue(required.contains("customer_payment_allocations"));

        // Audit
        assertTrue(required.contains("audit_logs"));
    }

    @Test
    @DisplayName("DatabaseHealthChecker checkHealth should safely handle offline mode without unhandled exceptions")
    void testCheckHealthOfflineSafe() {
        DatabaseHealthChecker checker = new DatabaseHealthChecker();
        DatabaseHealthChecker.HealthCheckReport report = checker.checkHealth();

        assertNotNull(report, "Health report should not be null");
        assertNotNull(report.getDiagnostics(), "Diagnostics should not be null");
        assertNotNull(report.getDatabaseName(), "Database name should match config");
        assertEquals("bajimandi_db", report.getDatabaseName());
    }
}

