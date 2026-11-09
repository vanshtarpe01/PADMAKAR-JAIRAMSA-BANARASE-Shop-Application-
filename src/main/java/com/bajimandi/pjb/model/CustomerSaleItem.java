package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Domain entity representing a commodity line item within a customer sales invoice.
 * Maps to `customer_sale_items` in `bajimandi_db`.
 *
 * Mandi Auction Calculation Convention:
 * Line Total = (Quantity in KG / 10) * Rate per 10 KG
 */
public class CustomerSaleItem {

    private Long saleItemId;
    private Long saleId;
    private Long commodityId;
    private String commodityName; // Joined for UI display
    private Long categoryId;
    private String categoryName;
    private BigDecimal quantityKg = BigDecimal.ZERO;
    private BigDecimal ratePer10Kg = BigDecimal.ZERO;
    private BigDecimal lineTotal = BigDecimal.ZERO;

    public CustomerSaleItem() {
    }

    public CustomerSaleItem(Long commodityId, String commodityName, BigDecimal quantityKg, BigDecimal ratePer10Kg) {
        this(commodityId, commodityName, null, null, quantityKg, ratePer10Kg);
    }

    public CustomerSaleItem(Long commodityId, String commodityName, Long categoryId, String categoryName, BigDecimal quantityKg, BigDecimal ratePer10Kg) {
        this.commodityId = commodityId;
        this.commodityName = commodityName;
        this.categoryId = categoryId;
        this.categoryName = (categoryName != null) ? categoryName.trim() : null;
        this.quantityKg = (quantityKg != null) ? quantityKg.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.ratePer10Kg = (ratePer10Kg != null) ? ratePer10Kg.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.lineTotal = calculateLineTotal(this.quantityKg, this.ratePer10Kg);
    }

    public CustomerSaleItem(Long saleItemId, Long saleId, Long commodityId, String commodityName,
                            BigDecimal quantityKg, BigDecimal ratePer10Kg, BigDecimal lineTotal) {
        this(saleItemId, saleId, commodityId, commodityName, null, null, quantityKg, ratePer10Kg, lineTotal);
    }

    public CustomerSaleItem(Long saleItemId, Long saleId, Long commodityId, String commodityName,
                            Long categoryId, String categoryName,
                            BigDecimal quantityKg, BigDecimal ratePer10Kg, BigDecimal lineTotal) {
        this.saleItemId = saleItemId;
        this.saleId = saleId;
        this.commodityId = commodityId;
        this.commodityName = commodityName;
        this.categoryId = categoryId;
        this.categoryName = (categoryName != null) ? categoryName.trim() : null;
        this.quantityKg = (quantityKg != null) ? quantityKg.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.ratePer10Kg = (ratePer10Kg != null) ? ratePer10Kg.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.lineTotal = (lineTotal != null) ? lineTotal.setScale(2, RoundingMode.HALF_UP) : calculateLineTotal(this.quantityKg, this.ratePer10Kg);
    }

    /**
     * Mandi formula: Line Total = (Quantity in KG / 10) * Rate per 10 KG
     */
    public static BigDecimal calculateLineTotal(BigDecimal qtyKg, BigDecimal rate10Kg) {
        if (qtyKg == null || rate10Kg == null || qtyKg.compareTo(BigDecimal.ZERO) <= 0 || rate10Kg.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return qtyKg.divide(BigDecimal.TEN, 4, RoundingMode.HALF_UP)
                .multiply(rate10Kg)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public void recalculateLineTotal() {
        this.lineTotal = calculateLineTotal(this.quantityKg, this.ratePer10Kg);
    }

    // --- Getters & Setters ---

    public Long getSaleItemId() {
        return saleItemId;
    }

    public void setSaleItemId(Long saleItemId) {
        this.saleItemId = saleItemId;
    }

    public Long getSaleId() {
        return saleId;
    }

    public void setSaleId(Long saleId) {
        this.saleId = saleId;
    }

    public Long getCommodityId() {
        return commodityId;
    }

    public void setCommodityId(Long commodityId) {
        this.commodityId = commodityId;
    }

    public String getCommodityName() {
        return commodityName != null ? commodityName : "-";
    }

    public void setCommodityName(String commodityName) {
        this.commodityName = commodityName;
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
            return getCommodityName() + " [" + categoryName + "]";
        }
        return getCommodityName();
    }

    public BigDecimal getQuantityKg() {
        return quantityKg != null ? quantityKg : BigDecimal.ZERO;
    }

    public void setQuantityKg(BigDecimal quantityKg) {
        this.quantityKg = (quantityKg != null) ? quantityKg.setScale(3, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        recalculateLineTotal();
    }

    public BigDecimal getRatePer10Kg() {
        return ratePer10Kg != null ? ratePer10Kg : BigDecimal.ZERO;
    }

    public void setRatePer10Kg(BigDecimal ratePer10Kg) {
        this.ratePer10Kg = (ratePer10Kg != null) ? ratePer10Kg.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        recalculateLineTotal();
    }

    public BigDecimal getLineTotal() {
        return lineTotal != null ? lineTotal : BigDecimal.ZERO;
    }

    public void setLineTotal(BigDecimal lineTotal) {
        this.lineTotal = (lineTotal != null) ? lineTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedQuantity() {
        return String.format("%.3f KG", getQuantityKg().doubleValue());
    }

    public String getFormattedRate() {
        return CurrencyFormatter.format(getRatePer10Kg()) + " / 10 KG";
    }

    public String getFormattedLineTotal() {
        return CurrencyFormatter.format(getLineTotal());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CustomerSaleItem that)) return false;
        return Objects.equals(saleItemId, that.saleItemId) &&
                Objects.equals(commodityId, that.commodityId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(saleItemId, commodityId);
    }

    @Override
    public String toString() {
        return String.format("CustomerSaleItem[%s: %.3f KG @ ₹%.2f/10KG = ₹%.2f]",
                commodityName, quantityKg, ratePer10Kg, lineTotal);
    }
}

