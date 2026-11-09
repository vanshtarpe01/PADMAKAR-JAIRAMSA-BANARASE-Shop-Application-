package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Report model for Customer Udhari Outstanding & Advance balances.
 * Strictly for internal dalal accounting.
 */
public class CustomerOutstandingRow {

    private Long customerId;
    private String customerCode;
    private String customerName;
    private String mobile;
    private String businessName;
    private String village;
    private BigDecimal creditLimit;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal totalFinalizedSales = BigDecimal.ZERO;
    private int finalizedSalesCount = 0;
    private BigDecimal totalAllocatedPayments = BigDecimal.ZERO;
    private BigDecimal pendingUdhari = BigDecimal.ZERO;
    private BigDecimal customerAdvance = BigDecimal.ZERO;

    public CustomerOutstandingRow() {
    }

    public CustomerOutstandingRow(Long customerId, String customerCode, String customerName,
                                  String mobile, String businessName, String village, BigDecimal creditLimit,
                                  BigDecimal openingBalance, BigDecimal totalFinalizedSales, int finalizedSalesCount,
                                  BigDecimal totalAllocatedPayments, BigDecimal totalActiveReceipts) {
        this.customerId = customerId;
        this.customerCode = customerCode;
        this.customerName = customerName;
        this.mobile = mobile;
        this.businessName = businessName;
        this.village = village;
        this.creditLimit = creditLimit;
        this.openingBalance = (openingBalance != null) ? openingBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.totalFinalizedSales = (totalFinalizedSales != null) ? totalFinalizedSales.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.finalizedSalesCount = finalizedSalesCount;
        this.totalAllocatedPayments = (totalAllocatedPayments != null) ? totalAllocatedPayments.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        // Customer Outstanding Udhari = Opening Balance + Finalized Sales - Valid Allocated Payments
        BigDecimal calcUdhari = this.openingBalance.add(this.totalFinalizedSales).subtract(this.totalAllocatedPayments);
        this.pendingUdhari = calcUdhari.compareTo(BigDecimal.ZERO) > 0 ? calcUdhari.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // Customer Advance = Total Valid Receipts - Total Valid Allocations
        BigDecimal receipts = (totalActiveReceipts != null) ? totalActiveReceipts : BigDecimal.ZERO;
        BigDecimal calcAdvance = receipts.subtract(this.totalAllocatedPayments);
        this.customerAdvance = calcAdvance.compareTo(BigDecimal.ZERO) > 0 ? calcAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerCode() {
        return customerCode;
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(BigDecimal creditLimit) {
        this.creditLimit = creditLimit;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public void setOpeningBalance(BigDecimal openingBalance) {
        this.openingBalance = openingBalance;
    }

    public BigDecimal getTotalFinalizedSales() {
        return totalFinalizedSales;
    }

    public void setTotalFinalizedSales(BigDecimal totalFinalizedSales) {
        this.totalFinalizedSales = totalFinalizedSales;
    }

    public int getFinalizedSalesCount() {
        return finalizedSalesCount;
    }

    public void setFinalizedSalesCount(int finalizedSalesCount) {
        this.finalizedSalesCount = finalizedSalesCount;
    }

    public BigDecimal getTotalAllocatedPayments() {
        return totalAllocatedPayments;
    }

    public void setTotalAllocatedPayments(BigDecimal totalAllocatedPayments) {
        this.totalAllocatedPayments = totalAllocatedPayments;
    }

    public BigDecimal getPendingUdhari() {
        return pendingUdhari;
    }

    public void setPendingUdhari(BigDecimal pendingUdhari) {
        this.pendingUdhari = pendingUdhari;
    }

    public BigDecimal getCustomerAdvance() {
        return customerAdvance;
    }

    public void setCustomerAdvance(BigDecimal customerAdvance) {
        this.customerAdvance = customerAdvance;
    }

    public String getCustomerDisplay() {
        StringBuilder sb = new StringBuilder(customerName != null ? customerName : "-");
        if (businessName != null && !businessName.isBlank()) {
            sb.append(" (").append(businessName).append(")");
        }
        return sb.toString();
    }

    public String getFormattedSalesTotal() {
        return CurrencyFormatter.formatRupees(totalFinalizedSales);
    }

    public String getFormattedAllocatedPayments() {
        return CurrencyFormatter.formatRupees(totalAllocatedPayments);
    }

    public String getFormattedPendingUdhari() {
        return CurrencyFormatter.formatRupees(pendingUdhari);
    }

    public String getFormattedCustomerAdvance() {
        return CurrencyFormatter.formatRupees(customerAdvance);
    }
}

