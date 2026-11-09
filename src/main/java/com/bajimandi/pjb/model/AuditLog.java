package com.bajimandi.pjb.model;

import java.time.LocalDateTime;

/**
 * Domain entity representing an audit log entry in `audit_logs`.
 * Records important authentication, authorization, and administrative events without
 * exposing credentials or sensitive plaintexts.
 */
public class AuditLog {

    private Long auditId;
    private Long userId;
    private String actionType;
    private String moduleName;
    private String recordId;
    private String oldValues;
    private String newValues;
    private String description;
    private LocalDateTime createdAt;

    public AuditLog() {
    }

    public AuditLog(Long userId, String actionType, String moduleName, String recordId, String description) {
        this.userId = userId;
        this.actionType = actionType;
        this.moduleName = moduleName;
        this.recordId = recordId;
        this.description = description;
    }

    public AuditLog(Long userId, String actionType, String moduleName, String recordId,
                    String oldValues, String newValues, String description) {
        this(userId, actionType, moduleName, recordId, description);
        this.oldValues = oldValues;
        this.newValues = newValues;
    }

    public Long getAuditId() {
        return auditId;
    }

    public void setAuditId(Long auditId) {
        this.auditId = auditId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getActionType() {
        return actionType;
    }

    public void setActionType(String actionType) {
        this.actionType = actionType;
    }

    public String getModuleName() {
        return moduleName;
    }

    public void setModuleName(String moduleName) {
        this.moduleName = moduleName;
    }

    public String getRecordId() {
        return recordId;
    }

    public void setRecordId(String recordId) {
        this.recordId = recordId;
    }

    public String getOldValues() {
        return oldValues;
    }

    public void setOldValues(String oldValues) {
        this.oldValues = oldValues;
    }

    public String getNewValues() {
        return newValues;
    }

    public void setNewValues(String newValues) {
        this.newValues = newValues;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "AuditLog{" +
                "auditId=" + auditId +
                ", userId=" + userId +
                ", actionType='" + actionType + '\'' +
                ", moduleName='" + moduleName + '\'' +
                ", recordId='" + recordId + '\'' +
                ", description='" + description + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}

