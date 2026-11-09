package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Domain entity representing an agricultural commodity/produce traded in the Mandi
 * (e.g., Wheat, Soybean, Gram, Onion, Tomato).
 */
public class Commodity {

    private Long id;                          // commodity_id
    private String name;                      // commodity_name
    private String localName;                 // marathi_name
    private String unit = "KG";               // unit (default: KG)
    private String description;               // description
    private String status = "ACTIVE";         // status: 'ACTIVE' or 'INACTIVE'
    private LocalDateTime createdAt;          // created_at
    private LocalDateTime updatedAt;

    // Legacy fields (maintained for backward compatibility with Phase 1-6)
    private UnitOfMeasure defaultUnit = UnitOfMeasure.BAG;
    private BigDecimal defaultRate = BigDecimal.ZERO;

    public Commodity() {
    }

    public Commodity(String name, String localName, String unit, String description, String status) {
        this.name = name;
        this.localName = localName;
        this.unit = (unit != null && !unit.isBlank()) ? unit.toUpperCase() : "KG";
        this.description = description;
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public Commodity(String name, String localName, String unit, String status) {
        this(name, localName, unit, null, status);
    }

    public Commodity(String name, String localName) {
        this(name, localName, "KG", null, "ACTIVE");
    }

    public Commodity(String name, String localName, UnitOfMeasure defaultUnit, BigDecimal defaultRate) {
        this.name = name;
        this.localName = localName;
        this.defaultUnit = (defaultUnit != null) ? defaultUnit : UnitOfMeasure.BAG;
        this.unit = this.defaultUnit.name();
        this.defaultRate = (defaultRate != null) ? defaultRate : BigDecimal.ZERO;
        this.status = "ACTIVE";
    }

    // --- ID Accessors (Both getId and getCommodityId) ---
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCommodityId() {
        return id;
    }

    public void setCommodityId(Long commodityId) {
        this.id = commodityId;
    }

    public String getFormattedCode() {
        if (id != null) {
            return String.format("C%04d", id);
        }
        return "C----";
    }

    // --- Name Accessors (Both getName and getCommodityName) ---
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCommodityName() {
        return name;
    }

    public void setCommodityName(String commodityName) {
        this.name = commodityName;
    }

    // --- Local / Marathi Name ---
    public String getLocalName() {
        return localName;
    }

    public void setLocalName(String localName) {
        this.localName = localName;
    }

    public String getMarathiName() {
        return localName;
    }

    public void setMarathiName(String marathiName) {
        this.localName = marathiName;
    }

    // --- Unit Accessors ---
    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = (unit != null && !unit.isBlank()) ? unit.toUpperCase().trim() : null;
        if (this.unit != null) {
            this.defaultUnit = UnitOfMeasure.fromString(this.unit);
        } else {
            this.defaultUnit = null;
        }
    }

    public UnitOfMeasure getDefaultUnit() {
        if (unit != null) {
            return UnitOfMeasure.fromString(unit);
        }
        return defaultUnit != null ? defaultUnit : UnitOfMeasure.BAG;
    }

    public void setDefaultUnit(UnitOfMeasure defaultUnit) {
        this.defaultUnit = (defaultUnit != null) ? defaultUnit : UnitOfMeasure.BAG;
        this.unit = this.defaultUnit.name();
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

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    // --- Legacy Rate ---
    public BigDecimal getDefaultRate() {
        return defaultRate != null ? defaultRate : BigDecimal.ZERO;
    }

    public void setDefaultRate(BigDecimal defaultRate) {
        this.defaultRate = defaultRate != null ? defaultRate : BigDecimal.ZERO;
    }

    public String getDisplayName() {
        if (localName != null && !localName.isBlank()) {
            return name + " (" + localName + ")";
        }
        return name != null ? name : "";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Commodity that)) return false;
        return Objects.equals(id, that.id) || (name != null && name.equalsIgnoreCase(that.name));
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name != null ? name.toLowerCase() : null);
    }

    @Override
    public String toString() {
        return "Commodity{" +
                "id=" + id +
                ", code='" + getFormattedCode() + '\'' +
                ", name='" + name + '\'' +
                ", localName='" + localName + '\'' +
                ", unit='" + unit + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}
