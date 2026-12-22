package com.bajimandi.pjb.exception;

import java.sql.SQLException;

/**
 * Exception thrown when database connection attempts fail or connection
 * configuration is invalid.
 */
public class DatabaseConnectionException extends AppException {

    private final String sqlState;
    private final int errorCode;
    private final String suggestedAction;

    public DatabaseConnectionException(String message) {
        this(message, null, null, 0, null);
    }

    public DatabaseConnectionException(String message, Throwable cause) {
        this(message, cause, extractSqlState(cause), extractErrorCode(cause), resolveSuggestedAction(cause));
    }

    public DatabaseConnectionException(String message, Throwable cause, String sqlState, int errorCode, String suggestedAction) {
        super(message, cause);
        this.sqlState = sqlState;
        this.errorCode = errorCode;
        this.suggestedAction = suggestedAction;
    }

    public String getSqlState() {
        return sqlState;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public String getSuggestedAction() {
        return suggestedAction;
    }

    private static String extractSqlState(Throwable cause) {
        if (cause instanceof SQLException sqlEx) {
            return sqlEx.getSQLState();
        }
        return null;
    }

    private static int extractErrorCode(Throwable cause) {
        if (cause instanceof SQLException sqlEx) {
            return sqlEx.getErrorCode();
        }
        return 0;
    }

    private static String resolveSuggestedAction(Throwable cause) {
        if (cause instanceof SQLException sqlEx) {
            int code = sqlEx.getErrorCode();
            String message = sqlEx.getMessage();
            if (code == 1045) { // ER_ACCESS_DENIED_ERROR
                return "Access denied for database user. Verify the username and password in application.properties.";
            } else if (code == 1049) { // ER_BAD_DB_ERROR
                return "The database 'bajimandi_db' does not exist. Run src/main/resources/database/01_create_database.sql to create it.";
            } else if (message != null && (message.contains("Communications link failure") || message.contains("Connection refused"))) {
                return "Cannot reach MySQL server on the specified port. Ensure the MySQL Windows service is running.";
            }
        }
        return "Verify that MySQL service is running and database configuration in application.properties is valid.";
    }
}

