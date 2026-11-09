package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.DateTimeUtil;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Domain entity representing an expense deduction category in Mandi billing
 * (e.g., Hamali, Vehicle Rent, Mapai, Vehicle Slip, Adhat Charges, Other Expenses).
 */
public class ExpenseCategory {

    private Long id;                          // expense_category_id
    private String categoryName;              // category_name
    private String marathiName;               // marathi_name
    private String description;               // description
    private String status = "ACTIVE";         // status: 'ACTIVE' or 'INACTIVE'
    private LocalDateTime createdAt;          // created_at

    public ExpenseCategory() {
    }

    public ExpenseCategory(String categoryName, String marathiName, String description, String status) {
        this.categoryName = categoryName;
        this.marathiName = marathiName;
        this.description = description;
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public ExpenseCategory(String categoryName, String marathiName) {
        this(categoryName, marathiName, null, "ACTIVE");
    }

    // --- ID Accessors (Both getId and getExpenseCategoryId) ---
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getExpenseCategoryId() {
        return id;
    }

    public void setExpenseCategoryId(Long expenseCategoryId) {
        this.id = expenseCategoryId;
    }

    public String getFormattedCode() {
        if (id != null) {
            return String.format("E%04d", id);
        }
        return "E----";
    }

    // --- Category Name ---
    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getName() {
        return categoryName;
    }

    public void setName(String name) {
        this.categoryName = name;
    }

    // --- Marathi / Local Name ---
    public String getMarathiName() {
        return marathiName;
    }

    public String getCategoryMarathiName() {
        return marathiName;
    }

    public void setMarathiName(String marathiName) {
        this.marathiName = marathiName;
    }

    public String getLocalName() {
        return marathiName;
    }

    public void setLocalName(String localName) {
        this.marathiName = localName;
    }

    // --- Description ---
    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    // --- Status and Active flag ---
    public String getStatus() {
        return status != null ? status : "ACTIVE";
    }

    public void setStatus(String status) {
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(this.status);
    }

    public void setActive(boolean active) {
        this.status = active ? "ACTIVE" : "INACTIVE";
    }

    // --- Timestamps ---
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getFormattedCreatedAt() {
        return createdAt != null ? DateTimeUtil.format(createdAt.toLocalDate()) : "-";
    }

    public String getDisplayName() {
        if (marathiName != null && !marathiName.isBlank()) {
            return categoryName + " (" + marathiName + ")";
        }
        return categoryName != null ? categoryName : "";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExpenseCategory that)) return false;
        return Objects.equals(id, that.id) || (categoryName != null && categoryName.equalsIgnoreCase(that.categoryName));
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, categoryName != null ? categoryName.toLowerCase() : null);
    }

    @Override
    public String toString() {
        return "ExpenseCategory{" +
                "id=" + id +
                ", code='" + getFormattedCode() + '\'' +
                ", categoryName='" + categoryName + '\'' +
                ", marathiName='" + marathiName + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}

