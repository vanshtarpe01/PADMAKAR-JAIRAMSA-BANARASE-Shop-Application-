package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Report model for Commodity quantity, volume, and trade value summaries.
 */
public class CommoditySummaryRow {

    private Long commodityId;
    private String commodityName;
    private String marathiName;
    private String unit = "KG";

    // Farmer produce volume & value
    private int farmerBillsCount = 0;
    private int totalBags = 0;
    private BigDecimal farmerWeightKg = BigDecimal.ZERO;
    private BigDecimal farmerGrossValue = BigDecimal.ZERO;
    private BigDecimal farmerNetValue = BigDecimal.ZERO;

    // Customer sales volume & value
    private int customerSalesCount = 0;
    private BigDecimal customerWeightKg = BigDecimal.ZERO;
    private BigDecimal customerSalesValue = BigDecimal.ZERO;

    public CommoditySummaryRow() {
    }

    public CommoditySummaryRow(Long commodityId, String commodityName, String marathiName, String unit,
                               int farmerBillsCount, int totalBags, BigDecimal farmerWeightKg,
                               BigDecimal farmerGrossValue, BigDecimal farmerNetValue,
                               int customerSalesCount, BigDecimal customerWeightKg, BigDecimal customerSalesValue) {
        this.commodityId = commodityId;
        this.commodityName = commodityName;
        this.marathiName = marathiName;
        this.unit = (unit != null && !unit.isBlank()) ? unit : "KG";
        this.farmerBillsCount = farmerBillsCount;
        this.totalBags = totalBags;
        this.farmerWeightKg = farmerWeightKg != null ? farmerWeightKg : BigDecimal.ZERO;
        this.farmerGrossValue = farmerGrossValue != null ? farmerGrossValue : BigDecimal.ZERO;
        this.farmerNetValue = farmerNetValue != null ? farmerNetValue : BigDecimal.ZERO;
        this.customerSalesCount = customerSalesCount;
        this.customerWeightKg = customerWeightKg != null ? customerWeightKg : BigDecimal.ZERO;
        this.customerSalesValue = customerSalesValue != null ? customerSalesValue : BigDecimal.ZERO;
    }

    public Long getCommodityId() {
        return commodityId;
    }

    public void setCommodityId(Long commodityId) {
        this.commodityId = commodityId;
    }

    public String getCommodityName() {
        return commodityName;
    }

    public void setCommodityName(String commodityName) {
        this.commodityName = commodityName;
    }

    public String getMarathiName() {
        return marathiName;
    }

    public void setMarathiName(String marathiName) {
        this.marathiName = marathiName;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public int getFarmerBillsCount() {
        return farmerBillsCount;
    }

    public void setFarmerBillsCount(int farmerBillsCount) {
        this.farmerBillsCount = farmerBillsCount;
    }

    public int getTotalBags() {
        return totalBags;
    }

    public void setTotalBags(int totalBags) {
        this.totalBags = totalBags;
    }

    public BigDecimal getFarmerWeightKg() {
        return farmerWeightKg;
    }

    public void setFarmerWeightKg(BigDecimal farmerWeightKg) {
        this.farmerWeightKg = farmerWeightKg;
    }

    public BigDecimal getFarmerGrossValue() {
        return farmerGrossValue;
    }

    public void setFarmerGrossValue(BigDecimal farmerGrossValue) {
        this.farmerGrossValue = farmerGrossValue;
    }

    public BigDecimal getFarmerNetValue() {
        return farmerNetValue;
    }

    public void setFarmerNetValue(BigDecimal farmerNetValue) {
        this.farmerNetValue = farmerNetValue;
    }

    public int getCustomerSalesCount() {
        return customerSalesCount;
    }

    public void setCustomerSalesCount(int customerSalesCount) {
        this.customerSalesCount = customerSalesCount;
    }

    public BigDecimal getCustomerWeightKg() {
        return customerWeightKg;
    }

    public void setCustomerWeightKg(BigDecimal customerWeightKg) {
        this.customerWeightKg = customerWeightKg;
    }

    public BigDecimal getCustomerSalesValue() {
        return customerSalesValue;
    }

    public void setCustomerSalesValue(BigDecimal customerSalesValue) {
        this.customerSalesValue = customerSalesValue;
    }

    public BigDecimal getAverageFarmerRatePer10Kg() {
        if (farmerWeightKg == null || farmerWeightKg.compareTo(BigDecimal.ZERO) <= 0 ||
            farmerGrossValue == null || farmerGrossValue.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        // Rate per 10kg = (Gross Value / (Weight / 10)) = (Gross Value * 10) / Weight
        return farmerGrossValue.multiply(new BigDecimal(10))
                .divide(farmerWeightKg, 2, RoundingMode.HALF_UP);
    }

    public String getCommodityDisplay() {
        if (marathiName != null && !marathiName.isBlank()) {
            return commodityName + " (" + marathiName + ")";
        }
        return commodityName != null ? commodityName : "-";
    }

    public String getFormattedFarmerWeight() {
        return String.format("%.3f %s", farmerWeightKg.doubleValue(), unit);
    }

    public String getFormattedCustomerWeight() {
        return String.format("%.3f %s", customerWeightKg.doubleValue(), unit);
    }

    public String getFormattedFarmerGrossValue() {
        return CurrencyFormatter.formatRupees(farmerGrossValue);
    }

    public String getFormattedFarmerNetValue() {
        return CurrencyFormatter.formatRupees(farmerNetValue);
    }

    public String getFormattedCustomerSalesValue() {
        return CurrencyFormatter.formatRupees(customerSalesValue);
    }

    public String getFormattedAvgRate() {
        return CurrencyFormatter.formatRupees(getAverageFarmerRatePer10Kg());
    }
}

