package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.DatabaseConnectionException;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Initializes the MySQL database by executing Phase 2 DDL, constraints,
 * and initial master data scripts in strict sequential order.
 */
public class DatabaseInitializer {

    private static final Logger LOGGER = Logger.getLogger(DatabaseInitializer.class.getName());

    public static final String[] ORDERED_SCRIPTS = {
        "/database/02_create_tables.sql",
        "/database/03_indexes_and_constraints.sql",
        "/database/04_initial_master_data.sql",
        "/database/05_create_backup_tables.sql",
        "/database/06_commission_and_categories.sql"
    };

    /**
     * Executes all Phase 2 database setup scripts sequentially.
     *
     * @return InitializationResult summarizing execution outcome.
     */
    public InitializationResult initializeDatabase() {
        LOGGER.info("Starting Phase 2 database schema initialization...");

        // 1. Validate connectivity
        DatabaseConfig.ConnectionValidationResult validation = DatabaseConfig.testConnection();
        if (!validation.isSuccessful()) {
            String errorMsg = "Cannot initialize database. MySQL connection failed: " + validation.getMessage();
            LOGGER.warning(errorMsg);
            return InitializationResult.failure(errorMsg, List.of());
        }

        List<String> executedScripts = new ArrayList<>();
        int totalStatementsExecuted = 0;

        try (Connection conn = DatabaseConfig.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try (Statement stmt = conn.createStatement()) {
                for (String scriptPath : ORDERED_SCRIPTS) {
                    if (scriptPath.contains("03_indexes_and_constraints")) {
                        applyIncrementalColumns(conn);
                    }
                    LOGGER.info("Executing database script: " + scriptPath);
                    List<String> statements = parseStatements(scriptPath);

                    for (String sql : statements) {
                        if (!sql.isBlank()) {
                            try {
                                stmt.execute(sql);
                                totalStatementsExecuted++;
                            } catch (SQLException e) {
                                // For ALTER TABLE ADD CONSTRAINT / CREATE INDEX, check if duplicate constraint exists
                                int code = e.getErrorCode();
                                if (code == 1061 || code == 1826 || code == 3822 || code == 1022 || code == 1050) {
                                    LOGGER.fine("Constraint, index, or table already exists, continuing: " + e.getMessage());
                                } else {
                                    throw e;
                                }
                            }
                        }
                    }
                    executedScripts.add(scriptPath);
                    LOGGER.info("Successfully processed script: " + scriptPath + " (" + statements.size() + " statements)");
                }

                // Ensure non-breaking incremental column additions
                applyIncrementalColumns(conn);

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                String err = "Database initialization rolled back due to error: " + e.getMessage();
                LOGGER.log(Level.SEVERE, err, e);
                return InitializationResult.failure(err, executedScripts);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }

            LOGGER.info("Database initialization completed successfully. Total statements executed: " + totalStatementsExecuted);
            return InitializationResult.success(totalStatementsExecuted, executedScripts);

        } catch (DatabaseConnectionException e) {
            LOGGER.log(Level.SEVERE, "Database connection error during initialization: " + e.getMessage());
            return InitializationResult.failure(e.getMessage(), executedScripts);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error during database initialization: " + e.getMessage(), e);
            return InitializationResult.failure("Unexpected initialization error: " + e.getMessage(), executedScripts);
        }
    }

    /**
     * Reads and parses individual semicolon-terminated SQL statements from a classpath resource.
     *
     * @param resourcePath Path to the SQL resource on classpath.
     * @return List of clean SQL statements ready for JDBC execution.
     */
    public static List<String> parseStatements(String resourcePath) {
        List<String> statements = new ArrayList<>();
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalArgumentException("Classpath SQL resource not found: " + resourcePath);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder current = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    // Strip single-line comments and empty lines
                    if (trimmed.startsWith("--") || trimmed.startsWith("//") || trimmed.startsWith("#")) {
                        continue;
                    }
                    if (trimmed.isEmpty()) {
                        continue;
                    }

                    current.append(line).append("\n");

                    if (trimmed.endsWith(";")) {
                        String stmt = current.toString().trim();
                        // Remove trailing semicolon
                        if (stmt.endsWith(";")) {
                            stmt = stmt.substring(0, stmt.length() - 1).trim();
                        }
                        if (!stmt.isEmpty()) {
                            statements.add(stmt);
                        }
                        current.setLength(0);
                    }
                }
                if (current.length() > 0) {
                    String stmt = current.toString().trim();
                    if (!stmt.isEmpty()) {
                        statements.add(stmt);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed parsing SQL file " + resourcePath + ": " + e.getMessage(), e);
        }
        return statements;
    }

    private void applyIncrementalColumns(Connection conn) {
        ensureColumnExists(conn, "farmers", "notes", "TEXT NULL");
        ensureColumnExists(conn, "commodities", "description", "TEXT NULL");
        ensureColumnExists(conn, "commodities", "created_at", "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
        ensureColumnExists(conn, "expense_categories", "description", "TEXT NULL");
        ensureColumnExists(conn, "expense_categories", "created_at", "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
        ensureColumnExists(conn, "customer_receipts", "receipt_number", "VARCHAR(50) NULL");
        ensureColumnExists(conn, "customer_receipts", "status", "VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'");
        ensureColumnExists(conn, "customer_receipts", "reversed_at", "TIMESTAMP NULL");
        ensureColumnExists(conn, "customer_receipts", "reversal_reason", "TEXT NULL");
        ensureColumnExists(conn, "customer_receipts", "reversed_by", "BIGINT NULL");
        ensureColumnExists(conn, "bills", "commission_percentage", "DECIMAL(5, 2) NOT NULL DEFAULT 0.00");
        ensureColumnExists(conn, "bills", "commission_amount", "DECIMAL(12, 2) NOT NULL DEFAULT 0.00");
        ensureColumnExists(conn, "bill_items", "category_id", "BIGINT NULL");
        ensureColumnExists(conn, "bill_items", "category_name", "VARCHAR(150) NULL");
        ensureColumnExists(conn, "customer_sale_items", "category_id", "BIGINT NULL");
        ensureColumnExists(conn, "customer_sale_items", "category_name", "VARCHAR(150) NULL");
    }

    private void ensureColumnExists(Connection conn, String tableName, String columnName, String columnDefinition) {
        try {
            java.sql.DatabaseMetaData meta = conn.getMetaData();
            try (java.sql.ResultSet rs = meta.getColumns(conn.getCatalog(), null, tableName, columnName)) {
                if (!rs.next()) {
                    String alterSql = "ALTER TABLE `" + tableName + "` ADD COLUMN `" + columnName + "` " + columnDefinition;
                    try (java.sql.Statement stmt = conn.createStatement()) {
                        stmt.execute(alterSql);
                        LOGGER.info("Applied schema alteration: " + alterSql);
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Could not verify/add column " + columnName + " on table " + tableName + ": " + e.getMessage());
        }
    }

    /**
     * Immutable result holding database initialization status.
     */
    public static final class InitializationResult {
        private final boolean success;
        private final String message;
        private final int statementsExecuted;
        private final List<String> executedScripts;

        private InitializationResult(boolean success, String message, int statementsExecuted, List<String> executedScripts) {
            this.success = success;
            this.message = message;
            this.statementsExecuted = statementsExecuted;
            this.executedScripts = Collections.unmodifiableList(new ArrayList<>(executedScripts));
        }

        public static InitializationResult success(int statementsExecuted, List<String> executedScripts) {
            return new InitializationResult(true, "Database initialized successfully.", statementsExecuted, executedScripts);
        }

        public static InitializationResult failure(String message, List<String> executedScripts) {
            return new InitializationResult(false, message, 0, executedScripts);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public int getStatementsExecuted() {
            return statementsExecuted;
        }

        public List<String> getExecutedScripts() {
            return executedScripts;
        }

        @Override
        public String toString() {
            return "InitializationResult{" +
                    "success=" + success +
                    ", message='" + message + '\'' +
                    ", statementsExecuted=" + statementsExecuted +
                    ", executedScripts=" + executedScripts +
                    '}';
        }
    }
}

