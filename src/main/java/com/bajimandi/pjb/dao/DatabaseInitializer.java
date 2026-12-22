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
    private static final String SCHEMA_VERSION_KEY = "system.schema_version";
    private static final String CURRENT_SCHEMA_VERSION = "15.3";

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
        LOGGER.info("Starting database schema verification/initialization...");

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
            if (isSchemaCurrent(conn)) {
                LOGGER.info("Database schema is already up to date (version " + CURRENT_SCHEMA_VERSION + ").");
                return InitializationResult.success(0, List.of());
            }

            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try (Statement stmt = conn.createStatement()) {
                String activeCatalog = conn.getCatalog();
                for (String scriptPath : ORDERED_SCRIPTS) {
                    if (scriptPath.contains("03_indexes_and_constraints")) {
                        applyIncrementalColumns(conn);
                    }
                    LOGGER.info("Executing database script: " + scriptPath);
                    List<String> statements = parseStatements(scriptPath);

                    for (String sql : statements) {
                        if (!sql.isBlank()) {
                            if (activeCatalog != null && !activeCatalog.isBlank()
                                    && sql.trim().toUpperCase().startsWith("USE ")) {
                                continue;
                            }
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

                // Ensure non-breaking incremental column additions & updated constraints
                applyIncrementalColumns(conn);
                upgradeLineItemConstraints(conn);
                recordSchemaVersion(conn);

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

    private boolean isSchemaCurrent(Connection conn) {
        String sql = "SELECT setting_value FROM mandi_settings WHERE setting_key = ?";
        try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, SCHEMA_VERSION_KEY);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                if (rs.next() && CURRENT_SCHEMA_VERSION.equals(rs.getString(1))) {
                    return tableExists(conn, "commodity_categories") && tableExists(conn, "backup_history");
                }
            }
        } catch (SQLException ignored) {
            // Table/column may not exist yet on fresh database
        }
        return false;
    }

    private boolean tableExists(Connection conn, String tableName) throws SQLException {
        java.sql.DatabaseMetaData meta = conn.getMetaData();
        try (java.sql.ResultSet rs = meta.getTables(conn.getCatalog(), null, tableName, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private void recordSchemaVersion(Connection conn) throws SQLException {
        String sql = "INSERT INTO mandi_settings (setting_key, setting_value, description) VALUES (?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)";
        try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, SCHEMA_VERSION_KEY);
            ps.setString(2, CURRENT_SCHEMA_VERSION);
            ps.setString(3, "Applied database schema & seed version");
            ps.executeUpdate();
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
        ensureColumnExists(conn, "bill_items", "category_marathi_name", "VARCHAR(150) NULL");
        ensureColumnExists(conn, "bill_items", "rate_unit", "VARCHAR(20) NOT NULL DEFAULT 'PER_10_KG'");
        ensureColumnExists(conn, "customer_sale_items", "category_id", "BIGINT NULL");
        ensureColumnExists(conn, "customer_sale_items", "category_name", "VARCHAR(150) NULL");
        ensureColumnExists(conn, "customer_sale_items", "category_marathi_name", "VARCHAR(150) NULL");
        ensureColumnExists(conn, "customer_sale_items", "bag_count", "INT NOT NULL DEFAULT 0");
        ensureColumnExists(conn, "customer_sale_items", "rate_unit", "VARCHAR(20) NOT NULL DEFAULT 'PER_10_KG'");
    }

    private void upgradeLineItemConstraints(Connection conn) {
        ensureNonNegativeWeightCheck(conn, "bill_items", "chk_bill_items_net_weight", "net_weight_kg");
        ensureNonNegativeWeightCheck(conn, "customer_sale_items", "chk_sale_items_qty", "quantity_kg");
    }

    private void ensureNonNegativeWeightCheck(Connection conn, String tableName, String constraintName, String columnName) {
        try {
            String catalog = conn.getCatalog();
            if (catalog == null || catalog.isBlank()) {
                return;
            }
            String checkClause = null;
            String sql = "SELECT CHECK_CLAUSE FROM information_schema.CHECK_CONSTRAINTS " +
                         "WHERE CONSTRAINT_SCHEMA = ? AND CONSTRAINT_NAME = ?";
            try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, catalog);
                ps.setString(2, constraintName);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        checkClause = rs.getString("CHECK_CLAUSE");
                    }
                }
            }
            if (checkClause != null && !checkClause.contains(">=")) {
                try (java.sql.Statement stmt = conn.createStatement()) {
                    stmt.execute("ALTER TABLE `" + tableName + "` DROP CHECK `" + constraintName + "`");
                    stmt.execute("ALTER TABLE `" + tableName + "` ADD CONSTRAINT `" + constraintName + "` CHECK (`" + columnName + "` >= 0.000)");
                    LOGGER.info("Upgraded check constraint `" + constraintName + "` on `" + tableName + "` to allow >= 0.000");
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Could not upgrade check constraint " + constraintName + " on " + tableName + ": " + e.getMessage());
        }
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

