package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.DatabaseConnectionException;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Health check utility for the local MySQL database.
 * Verifies connectivity, database presence, schema completeness across all 16 core tables,
 * and key master record row counts.
 */
public class DatabaseHealthChecker {

    private static final Logger LOGGER = Logger.getLogger(DatabaseHealthChecker.class.getName());

    public static final Set<String> REQUIRED_TABLES = Set.of(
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
        "audit_logs"
    );

    /**
     * Executes a full diagnostic health check on the local database.
     *
     * @return HealthCheckReport containing detailed status and diagnostics.
     */
    public HealthCheckReport checkHealth() {
        long startTime = System.currentTimeMillis();
        AppConfig config = AppConfig.getInstance();
        String targetDb = config.getDbName();

        // 1. Basic connection test
        DatabaseConfig.ConnectionValidationResult validation = DatabaseConfig.testConnection();
        if (!validation.isSuccessful()) {
            long latency = System.currentTimeMillis() - startTime;
            return HealthCheckReport.builder()
                    .healthy(false)
                    .reachable(false)
                    .databasePresent(false)
                    .databaseName(targetDb)
                    .latencyMs(latency)
                    .diagnostics("MySQL server is not reachable: " + validation.getMessage() + "\n" + validation.getDetails())
                    .build();
        }

        try (Connection conn = DatabaseConfig.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String serverVersion = meta.getDatabaseProductName() + " " + meta.getDatabaseProductVersion();

            // 2. Verify database presence
            boolean dbPresent = verifyDatabasePresent(conn, targetDb);
            if (!dbPresent) {
                long latency = System.currentTimeMillis() - startTime;
                return HealthCheckReport.builder()
                        .healthy(false)
                        .reachable(true)
                        .databasePresent(false)
                        .databaseName(targetDb)
                        .serverVersion(serverVersion)
                        .latencyMs(latency)
                        .diagnostics("MySQL server is active, but database '" + targetDb + "' does not exist. Run 01_create_database.sql.")
                        .build();
            }

            // 3. Inspect existing tables
            Set<String> existingTables = fetchExistingTables(conn, targetDb);
            Set<String> missingTables = new TreeSet<>(REQUIRED_TABLES);
            missingTables.removeAll(existingTables);

            // 4. Query record counts for existing tables
            Map<String, Long> rowCounts = new HashMap<>();
            for (String table : existingTables) {
                if (REQUIRED_TABLES.contains(table)) {
                    long count = queryRowCount(conn, table);
                    rowCounts.put(table, count);
                }
            }

            long latency = System.currentTimeMillis() - startTime;
            boolean allTablesPresent = missingTables.isEmpty();

            StringBuilder diag = new StringBuilder();
            if (allTablesPresent) {
                diag.append("Database is healthy. All 16 core tables are present.");
            } else {
                diag.append("Database is incomplete. Missing ").append(missingTables.size())
                    .append(" table(s): ").append(missingTables);
            }

            return HealthCheckReport.builder()
                    .healthy(allTablesPresent)
                    .reachable(true)
                    .databasePresent(true)
                    .databaseName(targetDb)
                    .serverVersion(serverVersion)
                    .existingTables(existingTables)
                    .missingTables(missingTables)
                    .rowCounts(rowCounts)
                    .latencyMs(latency)
                    .diagnostics(diag.toString())
                    .build();

        } catch (DatabaseConnectionException e) {
            long latency = System.currentTimeMillis() - startTime;
            return HealthCheckReport.builder()
                    .healthy(false)
                    .reachable(false)
                    .databasePresent(false)
                    .databaseName(targetDb)
                    .latencyMs(latency)
                    .diagnostics("Connection failed: " + e.getMessage())
                    .build();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error during health check: " + e.getMessage(), e);
            long latency = System.currentTimeMillis() - startTime;
            return HealthCheckReport.builder()
                    .healthy(false)
                    .reachable(false)
                    .databasePresent(false)
                    .databaseName(targetDb)
                    .latencyMs(latency)
                    .diagnostics("Unexpected health check error: " + e.getMessage())
                    .build();
        }
    }

    private boolean verifyDatabasePresent(Connection conn, String dbName) {
        String sql = "SELECT SCHEMA_NAME FROM INFORMATION_SCHEMA.SCHEMATA WHERE LOWER(SCHEMA_NAME) = LOWER(?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dbName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking database presence in information_schema: " + e.getMessage());
            // Fallback: check catalog
            try {
                return conn.getCatalog() != null && conn.getCatalog().equalsIgnoreCase(dbName);
            } catch (SQLException ex) {
                return false;
            }
        }
    }

    private Set<String> fetchExistingTables(Connection conn, String dbName) throws SQLException {
        Set<String> tables = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(dbName, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                String tableName = rs.getString("TABLE_NAME");
                if (tableName != null) {
                    tables.add(tableName.toLowerCase());
                }
            }
        }
        return tables;
    }

    private long queryRowCount(Connection conn, String tableName) {
        // Safe query since tableName is checked against hardcoded REQUIRED_TABLES
        String sql = "SELECT COUNT(*) FROM `" + tableName + "`";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.FINE, "Could not count rows in table " + tableName + ": " + e.getMessage());
        }
        return -1;
    }

    /**
     * Immutable health report value object.
     */
    public static final class HealthCheckReport {
        private final boolean healthy;
        private final boolean reachable;
        private final boolean databasePresent;
        private final String databaseName;
        private final String serverVersion;
        private final Set<String> existingTables;
        private final Set<String> missingTables;
        private final Map<String, Long> rowCounts;
        private final long latencyMs;
        private final String diagnostics;

        private HealthCheckReport(Builder builder) {
            this.healthy = builder.healthy;
            this.reachable = builder.reachable;
            this.databasePresent = builder.databasePresent;
            this.databaseName = builder.databaseName;
            this.serverVersion = builder.serverVersion;
            this.existingTables = Collections.unmodifiableSet(builder.existingTables);
            this.missingTables = Collections.unmodifiableSet(builder.missingTables);
            this.rowCounts = Collections.unmodifiableMap(builder.rowCounts);
            this.latencyMs = builder.latencyMs;
            this.diagnostics = builder.diagnostics;
        }

        public static Builder builder() {
            return new Builder();
        }

        public boolean isHealthy() {
            return healthy;
        }

        public boolean isReachable() {
            return reachable;
        }

        public boolean isDatabasePresent() {
            return databasePresent;
        }

        public String getDatabaseName() {
            return databaseName;
        }

        public String getServerVersion() {
            return serverVersion;
        }

        public Set<String> getExistingTables() {
            return existingTables;
        }

        public Set<String> getMissingTables() {
            return missingTables;
        }

        public Map<String, Long> getRowCounts() {
            return rowCounts;
        }

        public long getLatencyMs() {
            return latencyMs;
        }

        public String getDiagnostics() {
            return diagnostics;
        }

        @Override
        public String toString() {
            return "HealthCheckReport{" +
                    "healthy=" + healthy +
                    ", reachable=" + reachable +
                    ", databasePresent=" + databasePresent +
                    ", databaseName='" + databaseName + '\'' +
                    ", serverVersion='" + serverVersion + '\'' +
                    ", existingTables=" + existingTables.size() +
                    ", missingTables=" + missingTables.size() +
                    ", latencyMs=" + latencyMs +
                    '}';
        }

        public static class Builder {
            private boolean healthy = false;
            private boolean reachable = false;
            private boolean databasePresent = false;
            private String databaseName = "";
            private String serverVersion = "";
            private Set<String> existingTables = new HashSet<>();
            private Set<String> missingTables = new HashSet<>();
            private Map<String, Long> rowCounts = new HashMap<>();
            private long latencyMs = 0;
            private String diagnostics = "";

            public Builder healthy(boolean healthy) {
                this.healthy = healthy;
                return this;
            }

            public Builder reachable(boolean reachable) {
                this.reachable = reachable;
                return this;
            }

            public Builder databasePresent(boolean databasePresent) {
                this.databasePresent = databasePresent;
                return this;
            }

            public Builder databaseName(String databaseName) {
                this.databaseName = databaseName;
                return this;
            }

            public Builder serverVersion(String serverVersion) {
                this.serverVersion = serverVersion;
                return this;
            }

            public Builder existingTables(Set<String> existingTables) {
                this.existingTables = (existingTables != null) ? existingTables : new HashSet<>();
                return this;
            }

            public Builder missingTables(Set<String> missingTables) {
                this.missingTables = (missingTables != null) ? missingTables : new HashSet<>();
                return this;
            }

            public Builder rowCounts(Map<String, Long> rowCounts) {
                this.rowCounts = (rowCounts != null) ? rowCounts : new HashMap<>();
                return this;
            }

            public Builder latencyMs(long latencyMs) {
                this.latencyMs = latencyMs;
                return this;
            }

            public Builder diagnostics(String diagnostics) {
                this.diagnostics = diagnostics;
                return this;
            }

            public HealthCheckReport build() {
                return new HealthCheckReport(this);
            }
        }
    }
}

