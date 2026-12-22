package com.bajimandi.pjb.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Domain entity representing a specific category or variety of an agricultural commodity.
 * Examples: Brinjal -> Gavrani (गावऱाणी), Aghori (आगोरी), Kategiri (काटेगिरी)
 */
public class CommodityCategory {

    private Long categoryId;
    private Long commodityId;
    private String categoryName;
    private String marathiName;
    private String description;
    private String status = "ACTIVE"; // ACTIVE, INACTIVE
    private LocalDateTime createdAt;

    // Presentation / Joined fields
    private String commodityName;

    public CommodityCategory() {
    }

    public CommodityCategory(Long commodityId, String categoryName, String marathiName, String description) {
        this(commodityId, categoryName, marathiName, description, "ACTIVE");
    }

    public CommodityCategory(Long commodityId, String categoryName, String marathiName, String description, String status) {
        this.commodityId = commodityId;
        this.categoryName = (categoryName != null) ? categoryName.trim() : null;
        this.marathiName = (marathiName != null && !marathiName.isBlank()) ? marathiName.trim() : null;
        this.description = (description != null && !description.isBlank()) ? description.trim() : null;
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public CommodityCategory(Long categoryId, Long commodityId, String categoryName, String marathiName,
                             String description, String status, LocalDateTime createdAt) {
        this(commodityId, categoryName, marathiName, description, status);
        this.categoryId = categoryId;
        this.createdAt = createdAt;
    }

    // --- Accessors ---

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getId() {
        return categoryId;
    }

    public void setId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getCommodityId() {
        return commodityId;
    }

    public void setCommodityId(Long commodityId) {
        this.commodityId = commodityId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = (categoryName != null) ? categoryName.trim() : null;
    }

    public String getName() {
        return categoryName;
    }

    public void setName(String name) {
        setCategoryName(name);
    }

    public String getMarathiName() {
        return marathiName;
    }

    public void setMarathiName(String marathiName) {
        this.marathiName = (marathiName != null && !marathiName.isBlank()) ? marathiName.trim() : null;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = (description != null && !description.isBlank()) ? description.trim() : null;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(this.status);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getCommodityName() {
        return commodityName;
    }

    public void setCommodityName(String commodityName) {
        this.commodityName = commodityName;
    }

    /**
     * Formats category for display: e.g. "Gavrani (गावराणी)" or "Gavrani".
     */
    public String getDisplayName() {
        return com.bajimandi.pjb.util.BilingualNameFormatter.format(categoryName, marathiName);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CommodityCategory that)) return false;
        return Objects.equals(categoryId, that.categoryId) &&
                Objects.equals(commodityId, that.commodityId) &&
                Objects.equals(categoryName, that.categoryName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(categoryId, commodityId, categoryName);
    }
}
