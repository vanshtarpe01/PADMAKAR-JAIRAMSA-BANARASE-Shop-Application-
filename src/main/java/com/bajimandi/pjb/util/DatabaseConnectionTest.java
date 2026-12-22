package com.bajimandi.pjb.util;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.dao.DatabaseHealthChecker;
import com.bajimandi.pjb.dao.DatabaseInitializer;

import java.util.Map;
import java.util.Set;

/**
 * Standalone diagnostic utility to verify local MySQL database connectivity,
 * schema tables, and health status independently of the JavaFX graphical interface.
 *
 * Usage:
 *   java -cp target/bajimandi-management-system-1.0.0-SNAPSHOT.jar com.bajimandi.pjb.util.DatabaseConnectionTest
 *   java -cp ... com.bajimandi.pjb.util.DatabaseConnectionTest --init
 */
public class DatabaseConnectionTest {

    public static void main(String[] args) {
        System.out.println("================================================================================");
        System.out.println("  BAJIMANDI DALAL MANAGEMENT SYSTEM - DATABASE HEALTH & CONNECTION TEST");
        System.out.println("  Phase 2 Diagnostic Utility (Offline Desktop Runtime)");
        System.out.println("================================================================================\n");

        AppConfig config = AppConfig.getInstance();
        System.out.println("Target Configuration:");
        System.out.println("  - Host:      " + config.getDbHost());
        System.out.println("  - Port:      " + config.getDbPort());
        System.out.println("  - Database:  " + config.getDbName());
        System.out.println("  - User:      " + config.getDbUsername());
        System.out.println("  - SSL:       " + config.isDbUseSsl());
        System.out.println("  - Timeout:   " + config.getDbTimeoutSeconds() + " seconds\n");

        // Check if user requested auto-initialization
        boolean autoInit = false;
        for (String arg : args) {
            if ("--init".equalsIgnoreCase(arg) || "--setup".equalsIgnoreCase(arg)) {
                autoInit = true;
                break;
            }
        }

        if (autoInit) {
            System.out.println("Flag --init detected. Attempting database initialization...\n");
            DatabaseInitializer initializer = new DatabaseInitializer();
            DatabaseInitializer.InitializationResult initResult = initializer.initializeDatabase();
            if (initResult.isSuccess()) {
                System.out.println("SUCCESS: " + initResult.getMessage());
                System.out.println("Executed scripts: " + initResult.getExecutedScripts());
                System.out.println("Total statements executed: " + initResult.getStatementsExecuted() + "\n");
            } else {
                System.err.println("FAILED: " + initResult.getMessage() + "\n");
            }
        }

        System.out.println("Executing health check...");
        DatabaseHealthChecker checker = new DatabaseHealthChecker();
        DatabaseHealthChecker.HealthCheckReport report = checker.checkHealth();

        System.out.println("\n--------------------------------------------------------------------------------");
        System.out.println("DIAGNOSTIC REPORT SUMMARY:");
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println("  Server Reachable:   " + (report.isReachable() ? "YES" : "NO"));
        System.out.println("  Database Present:   " + (report.isDatabasePresent() ? "YES" : "NO"));
        System.out.println("  Overall Healthy:    " + (report.isHealthy() ? "YES (All 16 tables verified)" : "NO (Action required)"));
        System.out.println("  Response Latency:   " + report.getLatencyMs() + " ms");
        if (report.getServerVersion() != null && !report.getServerVersion().isBlank()) {
            System.out.println("  Server Version:     " + report.getServerVersion());
        }

        System.out.println("\nTABLE AUDIT (16 Core Tables):");
        Set<String> existing = report.getExistingTables();
        Set<String> missing = report.getMissingTables();
        Map<String, Long> rowCounts = report.getRowCounts();

        for (String table : DatabaseHealthChecker.REQUIRED_TABLES) {
            if (existing.contains(table)) {
                long rows = rowCounts.getOrDefault(table, -1L);
                String rowInfo = (rows >= 0) ? "(" + rows + " rows)" : "";
                System.out.printf("  [✓ FOUND]    %-30s %s%n", table, rowInfo);
            } else {
                System.out.printf("  [✗ MISSING]  %-30s%n", table);
            }
        }

        System.out.println("\n--------------------------------------------------------------------------------");
        System.out.println("DIAGNOSTICS & RECOMMENDATIONS:");
        System.out.println("--------------------------------------------------------------------------------");
        System.out.println(report.getDiagnostics());

        if (!report.isReachable()) {
            System.out.println("\nActionable Troubleshooting Steps:");
            System.out.println("1. Verify the MySQL Windows service is running (e.g. Services -> MySQL80).");
            System.out.println("2. Confirm MySQL port is 3306 and matches application.properties.");
            System.out.println("3. Ensure the dedicated user 'bajimandi_user' exists (run src/main/resources/database/01_create_database.sql).");
        } else if (!missing.isEmpty()) {
            System.out.println("\nActionable Troubleshooting Steps:");
            System.out.println("1. Re-run this utility with '--init' to auto-create missing tables:");
            System.out.println("   java -cp <jar-path> com.bajimandi.pjb.util.DatabaseConnectionTest --init");
            System.out.println("2. Or manually execute src/main/resources/database/02_create_tables.sql in MySQL Workbench.");
        } else {
            System.out.println("\nSTATUS: Local MySQL database is fully initialized and operational.");
        }
        System.out.println("================================================================================\n");
    }
}

