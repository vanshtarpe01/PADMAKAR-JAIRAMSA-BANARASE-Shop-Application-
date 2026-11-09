package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.AuditLog;

/**
 * Data Access Object interface for system audit trails in `audit_logs`.
 */
public interface AuditLogDAO {

    /**
     * Records a structured audit log entry.
     *
     * @param auditLog The audit log item.
     */
    void log(AuditLog auditLog);

    /**
     * Convenience method to log an operational event.
     *
     * @param userId      ID of the user performing the action (nullable for system/unauthenticated).
     * @param actionType  Action category (e.g., LOGIN_SUCCESS, LOGOUT, PASSWORD_CHANGE).
     * @param moduleName  Source module (e.g., AUTH, SHOP_SETTINGS).
     * @param recordId    Target record identifier.
     * @param description Brief summary of the event (never containing credentials).
     */
    void logEvent(Long userId, String actionType, String moduleName, String recordId, String description);
}

