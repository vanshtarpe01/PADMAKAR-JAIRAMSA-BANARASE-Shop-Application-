package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.DatabaseConnectionException;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages automated database schema migrations and seed initialization.
 * Automatically checks schema_version and applies pending SQL scripts on startup.
 */
public class DatabaseMigrationService {

    private static final Logger LOGGER = Logger.getLogger(DatabaseMigrationService.class.getName());

    private static final String SCHEMA_V1_SCRIPT = "/sql/02_schema_v1.sql";
    private static final String SEED_V1_SCRIPT = "/sql/03_seed_master_data.sql";

    /**
     * Executes pending database migrations.
     *
     * @return MigrationResult containing status and details.
     */
    public MigrationResult migrate() {
        LOGGER.info("Starting database schema migration check...");

        // 1. Check if database is reachable
        DatabaseConfig.ConnectionValidationResult check = DatabaseConfig.testConnection();
        if (!check.isSuccessful()) {
            return MigrationResult.failure("Database is offline: " + check.getMessage());
        }

        try (Connection conn = DatabaseConfig.getConnection()) {
            int currentVersion = getCurrentSchemaVersion(conn);
            LOGGER.info("Current schema version detected: " + currentVersion);

            List<String> appliedScripts = new ArrayList<>();

            // Migration V1
            if (currentVersion < 1) {
                LOGGER.info("Applying Migration V1 (Schema DDL)...");
                executeSqlScript(conn, SCHEMA_V1_SCRIPT);
                appliedScripts.add(SCHEMA_V1_SCRIPT);

                LOGGER.info("Applying Migration V1 (Master Seed Data)...");
                executeSqlScript(conn, SEED_V1_SCRIPT);
                appliedScripts.add(SEED_V1_SCRIPT);

                LOGGER.info("Schema Migration V1 completed successfully.");
            } else {
                LOGGER.info("Database schema is already up to date (Version " + currentVersion + ").");
            }

            return MigrationResult.success(currentVersion, appliedScripts);

        } catch (DatabaseConnectionException e) {
            LOGGER.log(Level.WARNING, "Cannot connect to database for migration: " + e.getMessage());
            return MigrationResult.failure(e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Migration failed with error: " + e.getMessage(), e);
            return MigrationResult.failure("Migration failed: " + e.getMessage());
        }
    }

    private int getCurrentSchemaVersion(Connection conn) {
        try {
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rs = meta.getTables(conn.getCatalog(), null, "schema_version", new String[]{"TABLE"})) {
                if (!rs.next()) {
                    return 0; // Table does not exist
                }
            }

            // Table exists; query latest version
            String query = "SELECT MAX(version) FROM schema_version";
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(query)) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.FINE, "Error checking schema_version table: " + e.getMessage());
        }
        return 0;
    }

    /**
     * Parses an SQL script from classpath and executes its statements sequentially.
     */
    public void executeSqlScript(Connection conn, String scriptPath) throws SQLException {
        List<String> statements = parseStatementsFromClasspath(scriptPath);
        boolean originalAutoCommit = conn.getAutoCommit();
        try {
            conn.setAutoCommit(false);
            try (Statement stmt = conn.createStatement()) {
                for (String sql : statements) {
                    if (!sql.isBlank()) {
                        stmt.execute(sql);
                    }
                }
            }
            conn.commit();
            LOGGER.info("Successfully executed " + statements.size() + " SQL statement(s) from " + scriptPath);
        } catch (SQLException e) {
            conn.rollback();
            LOGGER.log(Level.SEVERE, "Failed executing script " + scriptPath + " at statement. Rolled back transaction.", e);
            throw e;
        } finally {
            conn.setAutoCommit(originalAutoCommit);
        }
    }

    /**
     * Reads an SQL file from the classpath and separates individual statements by semicolon.
     */
    public static List<String> parseStatementsFromClasspath(String resourcePath) {
        List<String> statements = new ArrayList<>();
        try (InputStream in = DatabaseMigrationService.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IllegalArgumentException("SQL script resource not found: " + resourcePath);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder current = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    // Skip full-line comments
                    if (trimmed.startsWith("--") || trimmed.startsWith("/*") || trimmed.startsWith("#")) {
                        continue;
                    }
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    current.append(line).append("\n");
                    if (trimmed.endsWith(";")) {
                        String stmt = current.toString().trim();
                        // Remove trailing semicolon for JDBC statement execution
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
            throw new RuntimeException("Failed reading SQL resource " + resourcePath + ": " + e.getMessage(), e);
        }
        return statements;
    }

    /**
     * Migration execution result summary.
     */
    public static final class MigrationResult {
        private final boolean success;
        private final String message;
        private final int latestVersion;
        private final List<String> appliedScripts;

        private MigrationResult(boolean success, String message, int latestVersion, List<String> appliedScripts) {
            this.success = success;
            this.message = message;
            this.latestVersion = latestVersion;
            this.appliedScripts = (appliedScripts != null) ? appliedScripts : List.of();
        }

        public static MigrationResult success(int latestVersion, List<String> applied) {
            return new MigrationResult(true, "Database schema migration up to date.", latestVersion, applied);
        }

        public static MigrationResult failure(String message) {
            return new MigrationResult(false, message, 0, List.of());
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        public int getLatestVersion() {
            return latestVersion;
        }

        public List<String> getAppliedScripts() {
            return appliedScripts;
        }

        @Override
        public String toString() {
            return "MigrationResult{" +
                    "success=" + success +
                    ", message='" + message + '\'' +
                    ", latestVersion=" + latestVersion +
                    ", appliedScripts=" + appliedScripts +
                    '}';
        }
    }
}

