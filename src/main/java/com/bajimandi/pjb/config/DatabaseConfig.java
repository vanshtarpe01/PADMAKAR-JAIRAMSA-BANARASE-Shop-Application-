package com.bajimandi.pjb.config;

import com.bajimandi.pjb.exception.DatabaseConnectionException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages JDBC database connectivity and connection validation for local MySQL.
 * Adheres strictly to security standards:
 * - Credentials are read dynamically from AppConfig (never hardcoded).
 * - Root account connections are explicitly disallowed.
 * - No static global persistent connection is retained; callers obtain connections
 *   and manage their lifecycle using try-with-resources.
 */
public final class DatabaseConfig {

    private static final Logger LOGGER = Logger.getLogger(DatabaseConfig.class.getName());
    private static final String MYSQL_DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";

    static {
        try {
            Class.forName(MYSQL_DRIVER_CLASS);
            LOGGER.fine("MySQL JDBC Driver registered successfully.");
        } catch (ClassNotFoundException e) {
            LOGGER.log(Level.SEVERE, "MySQL JDBC Driver not found on classpath: " + e.getMessage(), e);
        }
    }

    private DatabaseConfig() {
        // Utility class; prevent instantiation
    }

    /**
     * Builds and returns the JDBC connection URL based on current AppConfig settings.
     *
     * @return Formatted JDBC URL string.
     */
    public static String getJdbcUrl() {
        AppConfig config = AppConfig.getInstance();
        return String.format(
            "jdbc:mysql://%s:%d/%s?useSSL=%b&allowPublicKeyRetrieval=%b&serverTimezone=%s&connectTimeout=%d&characterEncoding=UTF-8&useUnicode=true",
            config.getDbHost(),
            config.getDbPort(),
            config.getDbName(),
            config.isDbUseSsl(),
            config.isDbAllowPublicKeyRetrieval(),
            config.getDbServerTimeZone(),
            config.getDbTimeoutSeconds() * 1000
        );
    }

    /**
     * Opens a new database connection. Callers MUST manage the connection lifecycle
     * using try-with-resources.
     *
     * @return An active java.sql.Connection instance.
     * @throws DatabaseConnectionException if connection fails or configuration is invalid.
     */
    public static Connection getConnection() throws DatabaseConnectionException {
        AppConfig config = AppConfig.getInstance();
        String username = config.getDbUsername();
        String password = config.getDbPassword();

        // Enforce security rule: Root account connections are forbidden
        if (username != null && "root".equalsIgnoreCase(username.trim())) {
            throw new DatabaseConnectionException(
                "Connecting with the MySQL 'root' user is prohibited for application security. " +
                "Please configure a dedicated application user (such as 'bajimandi_user') in application.properties."
            );
        }

        String jdbcUrl = getJdbcUrl();
        try {
            Connection connection = DriverManager.getConnection(jdbcUrl, username, password);
            LOGGER.fine("Successfully established JDBC connection to " + config.getDbHost() + ":" + config.getDbPort());
            return connection;
        } catch (SQLException e) {
            String errorMsg = String.format(
                "Failed to connect to MySQL database '%s' at %s:%d (User: '%s').",
                config.getDbName(),
                config.getDbHost(),
                config.getDbPort(),
                username
            );
            LOGGER.log(Level.WARNING, errorMsg + " Details: " + e.getMessage());
            throw new DatabaseConnectionException(errorMsg, e);
        }
    }

    /**
     * Validates database connectivity without throwing unhandled exceptions.
     * Safe to call during application startup or diagnostic checks.
     *
     * @return Result object describing connection status and latency or failure reason.
     */
    public static ConnectionValidationResult testConnection() {
        long startTime = System.currentTimeMillis();
        AppConfig config = AppConfig.getInstance();

        // Check if root user is configured
        if (config.getDbUsername() != null && "root".equalsIgnoreCase(config.getDbUsername().trim())) {
            return new ConnectionValidationResult(
                false,
                "Security Policy Violation",
                "Root user is disallowed. Please configure a non-root application user in application.properties.",
                0
            );
        }

        try (Connection conn = getConnection()) {
            int timeoutSeconds = Math.max(1, config.getDbTimeoutSeconds());
            boolean valid = conn.isValid(timeoutSeconds);

            if (valid) {
                // Execute a quick health query
                try (PreparedStatement stmt = conn.prepareStatement("SELECT 1");
                     ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        long latency = System.currentTimeMillis() - startTime;
                        return new ConnectionValidationResult(
                            true,
                            "Database connected successfully (" + latency + " ms)",
                            "Connected to " + config.getDbName() + " on " + config.getDbHost() + ":" + config.getDbPort(),
                            latency
                        );
                    }
                }
            }
            return new ConnectionValidationResult(false, "Connection validation failed", "Connection was established but failed validation check.", 0);
        } catch (DatabaseConnectionException e) {
            String details = (e.getSuggestedAction() != null) ? e.getSuggestedAction() : e.getMessage();
            return new ConnectionValidationResult(false, e.getMessage(), details, 0);
        } catch (Exception e) {
            return new ConnectionValidationResult(false, "Unexpected database error: " + e.getMessage(), e.toString(), 0);
        }
    }

    /**
     * Represents the outcome of a database connection test.
     */
    public static final class ConnectionValidationResult {
        private final boolean successful;
        private final String message;
        private final String details;
        private final long latencyMs;

        public ConnectionValidationResult(boolean successful, String message, String details, long latencyMs) {
            this.successful = successful;
            this.message = message;
            this.details = details;
            this.latencyMs = latencyMs;
        }

        public boolean isSuccessful() {
            return successful;
        }

        public String getMessage() {
            return message;
        }

        public String getDetails() {
            return details;
        }

        public long getLatencyMs() {
            return latencyMs;
        }

        @Override
        public String toString() {
            return "ConnectionValidationResult{" +
                    "successful=" + successful +
                    ", message='" + message + '\'' +
                    ", details='" + details + '\'' +
                    ", latencyMs=" + latencyMs +
                    '}';
        }
    }
}

