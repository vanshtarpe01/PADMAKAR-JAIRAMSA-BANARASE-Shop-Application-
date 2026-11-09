package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Report row for Farmer Sales Report (Bill summary, produce volumes, gross and net values).
 */
public class FarmerSalesRow {

    private Long billId;
    private String billNo;
    private LocalDate billDate;
    private Long farmerId;
    private String farmerName;
    private String farmerVillage;
    private int bagCount = 0;
    private BigDecimal netWeightKg = BigDecimal.ZERO;
    private BigDecimal grossTotal = BigDecimal.ZERO;
    private BigDecimal expenses = BigDecimal.ZERO;
    private BigDecimal netPayable = BigDecimal.ZERO;
    private String status;

    public FarmerSalesRow() {
    }

    public FarmerSalesRow(Long billId, String billNo, LocalDate billDate, Long farmerId,
                          String farmerName, String farmerVillage, int bagCount,
                          BigDecimal netWeightKg, BigDecimal grossTotal, BigDecimal expenses,
                          BigDecimal netPayable, String status) {
        this.billId = billId;
        this.billNo = billNo;
        this.billDate = billDate;
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.farmerVillage = farmerVillage;
        this.bagCount = bagCount;
        this.netWeightKg = netWeightKg != null ? netWeightKg : BigDecimal.ZERO;
        this.grossTotal = grossTotal != null ? grossTotal : BigDecimal.ZERO;
        this.expenses = expenses != null ? expenses : BigDecimal.ZERO;
        this.netPayable = netPayable != null ? netPayable : BigDecimal.ZERO;
        this.status = status;
    }

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public String getBillNo() {
        return billNo;
    }

    public void setBillNo(String billNo) {
        this.billNo = billNo;
    }

    public LocalDate getBillDate() {
        return billDate;
    }

    public void setBillDate(LocalDate billDate) {
        this.billDate = billDate;
    }

    public Long getFarmerId() {
        return farmerId;
    }

    public void setFarmerId(Long farmerId) {
        this.farmerId = farmerId;
    }

    public String getFarmerName() {
        return farmerName;
    }

    public void setFarmerName(String farmerName) {
        this.farmerName = farmerName;
    }

    public String getFarmerVillage() {
        return farmerVillage;
    }

    public void setFarmerVillage(String farmerVillage) {
        this.farmerVillage = farmerVillage;
    }

    public int getBagCount() {
        return bagCount;
    }

    public void setBagCount(int bagCount) {
        this.bagCount = bagCount;
    }

    public BigDecimal getNetWeightKg() {
        return netWeightKg;
    }

    public void setNetWeightKg(BigDecimal netWeightKg) {
        this.netWeightKg = netWeightKg;
    }

    public BigDecimal getGrossTotal() {
        return grossTotal;
    }

    public void setGrossTotal(BigDecimal grossTotal) {
        this.grossTotal = grossTotal;
    }

    public BigDecimal getExpenses() {
        return expenses;
    }

    public void setExpenses(BigDecimal expenses) {
        this.expenses = expenses;
    }

    public BigDecimal getNetPayable() {
        return netPayable;
    }

    public void setNetPayable(BigDecimal netPayable) {
        this.netPayable = netPayable;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getFormattedBillDate() {
        return DateTimeUtil.formatDate(billDate);
    }

    public String getFormattedWeight() {
        return String.format("%.3f KG", netWeightKg != null ? netWeightKg.doubleValue() : 0.0);
    }

    public String getFormattedGrossTotal() {
        return CurrencyFormatter.formatRupees(grossTotal);
    }

    public String getFormattedExpenses() {
        return CurrencyFormatter.formatRupees(expenses);
    }

    public String getFormattedNetPayable() {
        return CurrencyFormatter.formatRupees(netPayable);
    }

    public String getFarmerDisplay() {
        return farmerName + (farmerVillage != null && !farmerVillage.isBlank() ? " (" + farmerVillage + ")" : "");
    }
}

