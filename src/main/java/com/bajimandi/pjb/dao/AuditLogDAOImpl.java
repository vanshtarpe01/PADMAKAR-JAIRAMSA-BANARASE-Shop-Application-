package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.model.AuditLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of AuditLogDAO for MySQL `audit_logs` table.
 * Designed with fail-safe error handling so logging failures do not break critical business transactions.
 */
public class AuditLogDAOImpl implements AuditLogDAO {

    private static final Logger LOGGER = Logger.getLogger(AuditLogDAOImpl.class.getName());

    @Override
    public void log(AuditLog auditLog) {
        if (auditLog == null) {
            return;
        }

        String sql = "INSERT INTO audit_logs (user_id, action_type, module_name, record_id, old_values, new_values, description, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (auditLog.getUserId() != null) {
                ps.setLong(1, auditLog.getUserId());
            } else {
                ps.setNull(1, Types.BIGINT);
            }

            ps.setString(2, auditLog.getActionType());
            ps.setString(3, auditLog.getModuleName());
            ps.setString(4, (auditLog.getRecordId() != null) ? auditLog.getRecordId() : "-");

            if (auditLog.getOldValues() != null) {
                ps.setString(5, auditLog.getOldValues());
            } else {
                ps.setNull(5, Types.VARCHAR);
            }

            if (auditLog.getNewValues() != null) {
                ps.setString(6, auditLog.getNewValues());
            } else {
                ps.setNull(6, Types.VARCHAR);
            }

            ps.setString(7, auditLog.getDescription());

            ps.executeUpdate();
            LOGGER.fine("Audit log recorded: " + auditLog.getActionType() + " in " + auditLog.getModuleName());

        } catch (SQLException e) {
            // Log safely without interrupting operation or leaking parameters
            LOGGER.log(Level.WARNING, "Failed to persist audit log (" + auditLog.getActionType() + "): " + e.getMessage());
        }
    }

    @Override
    public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
        AuditLog entry = new AuditLog(userId, actionType, moduleName, recordId, description);
        log(entry);
    }
}

