package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Report model for Farmer Outstanding Payable & Advance balances.
 */
public class FarmerOutstandingRow {

    private Long farmerId;
    private String farmerName;
    private String mobile;
    private String village;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal totalFinalizedBills = BigDecimal.ZERO;
    private int finalizedBillsCount = 0;
    private BigDecimal totalAllocatedPayments = BigDecimal.ZERO;
    private BigDecimal outstandingPayable = BigDecimal.ZERO;
    private BigDecimal advanceBalance = BigDecimal.ZERO;

    public FarmerOutstandingRow() {
    }

    public FarmerOutstandingRow(Long farmerId, String farmerName, String mobile, String village,
                                BigDecimal openingBalance, BigDecimal totalFinalizedBills, int finalizedBillsCount,
                                BigDecimal totalAllocatedPayments, BigDecimal totalPayments) {
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.mobile = mobile;
        this.village = village;
        this.openingBalance = (openingBalance != null) ? openingBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.totalFinalizedBills = (totalFinalizedBills != null) ? totalFinalizedBills.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.finalizedBillsCount = finalizedBillsCount;
        this.totalAllocatedPayments = (totalAllocatedPayments != null) ? totalAllocatedPayments.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        // Outstanding Payable = Opening Payable + Finalized Bills - Valid Allocated Payments
        BigDecimal calcPayable = this.openingBalance.add(this.totalFinalizedBills).subtract(this.totalAllocatedPayments);
        this.outstandingPayable = calcPayable.compareTo(BigDecimal.ZERO) > 0 ? calcPayable.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // Advance = Total Valid Payments - Total Valid Allocations
        BigDecimal payments = (totalPayments != null) ? totalPayments : BigDecimal.ZERO;
        BigDecimal calcAdvance = payments.subtract(this.totalAllocatedPayments);
        this.advanceBalance = calcAdvance.compareTo(BigDecimal.ZERO) > 0 ? calcAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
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

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public void setOpeningBalance(BigDecimal openingBalance) {
        this.openingBalance = openingBalance;
    }

    public BigDecimal getTotalFinalizedBills() {
        return totalFinalizedBills;
    }

    public void setTotalFinalizedBills(BigDecimal totalFinalizedBills) {
        this.totalFinalizedBills = totalFinalizedBills;
    }

    public int getFinalizedBillsCount() {
        return finalizedBillsCount;
    }

    public void setFinalizedBillsCount(int finalizedBillsCount) {
        this.finalizedBillsCount = finalizedBillsCount;
    }

    public BigDecimal getTotalAllocatedPayments() {
        return totalAllocatedPayments;
    }

    public void setTotalAllocatedPayments(BigDecimal totalAllocatedPayments) {
        this.totalAllocatedPayments = totalAllocatedPayments;
    }

    public BigDecimal getOutstandingPayable() {
        return outstandingPayable;
    }

    public void setOutstandingPayable(BigDecimal outstandingPayable) {
        this.outstandingPayable = outstandingPayable;
    }

    public BigDecimal getAdvanceBalance() {
        return advanceBalance;
    }

    public void setAdvanceBalance(BigDecimal advanceBalance) {
        this.advanceBalance = advanceBalance;
    }

    // Presentation formatters
    public String getFarmerDisplay() {
        StringBuilder sb = new StringBuilder(farmerName != null ? farmerName : "-");
        if (village != null && !village.isBlank()) {
            sb.append(" (").append(village).append(")");
        }
        return sb.toString();
    }

    public String getFormattedBillsTotal() {
        return CurrencyFormatter.formatRupees(totalFinalizedBills);
    }

    public String getFormattedAllocatedPayments() {
        return CurrencyFormatter.formatRupees(totalAllocatedPayments);
    }

    public String getFormattedOutstandingPayable() {
        return CurrencyFormatter.formatRupees(outstandingPayable);
    }

    public String getFormattedAdvanceBalance() {
        return CurrencyFormatter.formatRupees(advanceBalance);
    }
}

