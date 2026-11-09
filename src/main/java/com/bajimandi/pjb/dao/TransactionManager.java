package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages atomic JDBC database transactions for multi-table financial operations.
 * Ensures that changes are committed only if all steps succeed; otherwise, rolls back.
 */
public final class TransactionManager {

    private static final Logger LOGGER = Logger.getLogger(TransactionManager.class.getName());

    private TransactionManager() {
        // Prevent instantiation
    }

    @FunctionalInterface
    public interface TransactionCallback<T> {
        T doInTransaction(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    public interface VoidTransactionCallback {
        void doInTransaction(Connection connection) throws SQLException;
    }

    /**
     * Executes a unit of work that returns a value within an atomic database transaction.
     *
     * @param callback The transactional logic to execute.
     * @param <T>      Return type.
     * @return Result of the callback.
     * @throws AppException if transaction fails and rolls back.
     */
    public static <T> T executeInTransaction(TransactionCallback<T> callback) {
        try (Connection conn = DatabaseConfig.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                T result = callback.doInTransaction(conn);
                conn.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                    LOGGER.log(Level.WARNING, "Transaction rolled back due to error: " + e.getMessage());
                } catch (SQLException rollbackEx) {
                    LOGGER.log(Level.SEVERE, "Failed rolling back transaction: " + rollbackEx.getMessage(), rollbackEx);
                }
                throw (e instanceof AppException appEx) ? appEx : new AppException("Transaction failed: " + e.getMessage(), e);
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException e) {
                    LOGGER.log(Level.FINE, "Could not restore autocommit: " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            throw new AppException("Failed to acquire connection for transaction", e);
        }
    }

    /**
     * Executes a void unit of work within an atomic database transaction.
     *
     * @param callback The transactional logic to execute.
     * @throws AppException if transaction fails and rolls back.
     */
    public static void executeInTransaction(VoidTransactionCallback callback) {
        executeInTransaction(conn -> {
            callback.doInTransaction(conn);
            return null;
        });
    }
}

