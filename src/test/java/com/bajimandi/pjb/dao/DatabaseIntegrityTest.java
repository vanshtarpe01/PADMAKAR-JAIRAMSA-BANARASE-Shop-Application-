package com.bajimandi.pjb.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 15: Database Schema & Integrity Tests")
class DatabaseIntegrityTest {

    private static final Set<String> REQUIRED_TABLES = Set.of(
            "app_users",
            "shop_settings",
            "farmers",
            "commodities",
            "expense_categories",
            "bills",
            "bill_items",
            "bill_expenses",
            "payments",
            "payment_allocations",
            "customers",
            "customer_sales",
            "customer_sale_items",
            "customer_receipts",
            "customer_payment_allocations",
            "audit_logs",
            "backup_history",
            "mandi_settings"
    );

    @Test
    @DisplayName("Verify all required database tables are declared in DDL scripts")
    void testAllTablesDeclaredInScripts() throws Exception {
        Set<String> declaredTables = new HashSet<>();

        String[] scripts = {
                "/database/02_create_tables.sql",
                "/database/05_create_backup_tables.sql"
        };

        for (String script : scripts) {
            try (InputStream in = getClass().getResourceAsStream(script)) {
                assertNotNull(in, "Script resource must exist: " + script);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String trimmed = line.trim().toUpperCase();
                        if (trimmed.startsWith("CREATE TABLE IF NOT EXISTS") || trimmed.startsWith("CREATE TABLE")) {
                            int firstBacktick = line.indexOf('`');
                            int secondBacktick = line.indexOf('`', firstBacktick + 1);
                            if (firstBacktick != -1 && secondBacktick != -1) {
                                String table = line.substring(firstBacktick + 1, secondBacktick).toLowerCase();
                                declaredTables.add(table);
                            }
                        }
                    }
                }
            }
        }

        for (String expectedTable : REQUIRED_TABLES) {
            assertTrue(declaredTables.contains(expectedTable),
                    "Table '" + expectedTable + "' must be declared in schema initialization scripts.");
        }
    }

    @Test
    @DisplayName("Verify financial tables forbid CASCADE DELETE on master and operational data")
    void testForbidCascadeDeleteOnFinancialTables() throws Exception {
        String script = "/database/02_create_tables.sql";
        try (InputStream in = getClass().getResourceAsStream(script);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String upper = line.toUpperCase();
                if (upper.contains("FOREIGN KEY")) {
                    assertFalse(upper.contains("ON DELETE CASCADE"),
                            "Financial records must never use ON DELETE CASCADE. Violating line: " + line);
                }
            }
        }
    }

    @Test
    @DisplayName("Verify indexes and constraints script covers key operational search paths")
    void testIndexesAndConstraintsCoverage() throws Exception {
        String script = "/database/03_indexes_and_constraints.sql";
        Set<String> constraints = new HashSet<>();
        Set<String> indexes = new HashSet<>();

        try (InputStream in = getClass().getResourceAsStream(script);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String upper = line.toUpperCase();
                if (upper.contains("ADD CONSTRAINT")) {
                    constraints.add(line.trim());
                } else if (upper.startsWith("CREATE INDEX")) {
                    indexes.add(line.trim());
                }
            }
        }

        assertTrue(constraints.size() >= 15, "Must declare at least 15 CHECK and UNIQUE constraints");
        assertTrue(indexes.size() >= 15, "Must declare at least 15 performance optimization indexes");
    }
}

