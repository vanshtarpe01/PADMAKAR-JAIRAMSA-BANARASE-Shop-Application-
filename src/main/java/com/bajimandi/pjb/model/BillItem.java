package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Domain entity representing a commodity line item in a farmer mandi bill.
 * Formula: Line Total = (Net Weight in KG / 10) * Auction Rate per 10 KG.
 */
public class BillItem {

    private Long billItemId;
    private Long billId;
    private Long commodityId;
    private int bagCount = 0;
    private BigDecimal netWeightKg = BigDecimal.ZERO;
    private BigDecimal ratePer10kg = BigDecimal.ZERO;
    private BigDecimal lineTotal = BigDecimal.ZERO;

    // Presentation / Denormalized fields
    private Long categoryId;
    private String categoryName;
    private String commodityName;
    private String commodityLocalName;
    private String commodityUnit = "KG";

    public BillItem() {
    }

    public BillItem(Long commodityId, int bagCount, BigDecimal netWeightKg, BigDecimal ratePer10kg) {
        this(commodityId, null, null, bagCount, netWeightKg, ratePer10kg);
    }

    public BillItem(Long commodityId, Long categoryId, String categoryName, int bagCount, BigDecimal netWeightKg, BigDecimal ratePer10kg) {
        this.commodityId = commodityId;
        this.categoryId = categoryId;
        this.categoryName = (categoryName != null) ? categoryName.trim() : null;
        this.bagCount = Math.max(0, bagCount);
        this.netWeightKg = (netWeightKg != null) ? netWeightKg.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.ratePer10kg = (ratePer10kg != null) ? ratePer10kg.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        calculateLineTotal();
    }

    public void calculateLineTotal() {
        if (netWeightKg == null || ratePer10kg == null ||
                netWeightKg.compareTo(BigDecimal.ZERO) <= 0 || ratePer10kg.compareTo(BigDecimal.ZERO) <= 0) {
            this.lineTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return;
        }

        // (net_weight_kg / 10) * rate_per_10kg
        BigDecimal tenKgUnits = netWeightKg.divide(new BigDecimal("10"), 6, RoundingMode.HALF_UP);
        this.lineTotal = tenKgUnits.multiply(ratePer10kg).setScale(2, RoundingMode.HALF_UP);
    }

    // --- Accessors ---

    public Long getBillItemId() {
        return billItemId;
    }

    public void setBillItemId(Long billItemId) {
        this.billItemId = billItemId;
    }

    public Long getId() {
        return billItemId;
    }

    public void setId(Long id) {
        this.billItemId = id;
    }

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public Long getCommodityId() {
        return commodityId;
    }

    public void setCommodityId(Long commodityId) {
        this.commodityId = commodityId;
    }

    public int getBagCount() {
        return bagCount;
    }

    public void setBagCount(int bagCount) {
        this.bagCount = Math.max(0, bagCount);
    }

    public BigDecimal getNetWeightKg() {
        return netWeightKg != null ? netWeightKg : BigDecimal.ZERO;
    }

    public void setNetWeightKg(BigDecimal netWeightKg) {
        this.netWeightKg = (netWeightKg != null) ? netWeightKg.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        calculateLineTotal();
    }

    public BigDecimal getRatePer10kg() {
        return ratePer10kg != null ? ratePer10kg : BigDecimal.ZERO;
    }

    public void setRatePer10kg(BigDecimal ratePer10kg) {
        this.ratePer10kg = (ratePer10kg != null) ? ratePer10kg.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        calculateLineTotal();
    }

    public BigDecimal getLineTotal() {
        return lineTotal != null ? lineTotal : BigDecimal.ZERO;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = (lineTotal != null) ? lineTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getCommodityName() {
        return commodityName != null ? commodityName : "";
    }

    public void setCommodityName(String commodityName) {
        this.commodityName = commodityName;
    }

    public String getCommodityLocalName() {
        return commodityLocalName;
    }

    public void setCommodityLocalName(String commodityLocalName) {
        this.commodityLocalName = commodityLocalName;
    }

    public String getCommodityUnit() {
        return commodityUnit != null ? commodityUnit : "KG";
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = (categoryName != null && !categoryName.isBlank()) ? categoryName.trim() : null;
    }

    public String getCommodityWithCategory() {
        if (categoryName != null && !categoryName.isBlank()) {
            return getDisplayName() + " [" + categoryName + "]";
        }
        return getDisplayName();
    }

    public void setCommodityUnit(String commodityUnit) {
        this.commodityUnit = commodityUnit;
    }

    // --- Formatted Presentation ---

    public String getFormattedNetWeight() {
        return String.format("%.2f KG", getNetWeightKg().doubleValue());
    }

    public String getFormattedRate() {
        return CurrencyFormatter.format(getRatePer10kg());
    }

    public String getFormattedLineTotal() {
        return CurrencyFormatter.format(getLineTotal());
    }

    public String getDisplayName() {
        if (commodityLocalName != null && !commodityLocalName.isBlank()) {
            return getCommodityName() + " (" + commodityLocalName + ")";
        }
        return getCommodityName();
    }
}

