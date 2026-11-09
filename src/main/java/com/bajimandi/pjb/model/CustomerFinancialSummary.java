package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Encapsulates the complete financial summary and credit status of a customer.
 * Adheres strictly to Mandi customer accounting rules:
 * - Customer Outstanding = Opening Balance + Finalized Sales - Allocated Receipts
 * - Customer Advance = Valid Receipts - Total Valid Receipt Allocations
 * - Segregates Advance from Invoices (No auto-offsetting)
 * - Zero interest charged
 */
public class CustomerFinancialSummary {

    private final Long customerId;
    private final String customerName;
    private final BigDecimal openingBalance;
    private final LocalDate openingBalanceDate;
    private final BigDecimal totalFinalizedSales;
    private final int finalizedSalesCount;
    private final BigDecimal totalReceipts;
    private final BigDecimal allocatedReceipts;
    private final BigDecimal outstandingBalance;
    private final BigDecimal customerAdvance;
    private final BigDecimal creditLimit;

    public CustomerFinancialSummary(Long customerId, String customerName,
                                    BigDecimal openingBalance, LocalDate openingBalanceDate,
                                    BigDecimal totalFinalizedSales, int finalizedSalesCount,
                                    BigDecimal totalReceipts, BigDecimal allocatedReceipts,
                                    BigDecimal creditLimit) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.openingBalance = (openingBalance != null) ? openingBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.openingBalanceDate = openingBalanceDate;
        this.totalFinalizedSales = (totalFinalizedSales != null) ? totalFinalizedSales.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.finalizedSalesCount = finalizedSalesCount;
        this.totalReceipts = (totalReceipts != null) ? totalReceipts.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.allocatedReceipts = (allocatedReceipts != null) ? allocatedReceipts.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.creditLimit = (creditLimit != null) ? creditLimit.setScale(2, RoundingMode.HALF_UP) : null;

        // Customer Outstanding = Opening Balance + Finalized Sales - Allocated Receipts
        BigDecimal computedOutstanding = this.openingBalance
                .add(this.totalFinalizedSales)
                .subtract(this.allocatedReceipts);
        this.outstandingBalance = computedOutstanding.compareTo(BigDecimal.ZERO) > 0
                ? computedOutstanding.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // Customer Advance = Valid Receipts - Total Valid Receipt Allocations
        BigDecimal computedAdvance = this.totalReceipts.subtract(this.allocatedReceipts);
        this.customerAdvance = computedAdvance.compareTo(BigDecimal.ZERO) > 0
                ? computedAdvance.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public static CustomerFinancialSummary empty() {
        return empty(null, "");
    }

    public static CustomerFinancialSummary empty(Long customerId, String customerName) {
        return new CustomerFinancialSummary(customerId, customerName,
                BigDecimal.ZERO, null, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO, null);
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName != null ? customerName : "";
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public LocalDate getOpeningBalanceDate() {
        return openingBalanceDate;
    }

    public BigDecimal getTotalFinalizedSales() {
        return totalFinalizedSales;
    }

    public BigDecimal getTotalSales() {
        return totalFinalizedSales;
    }

    public int getFinalizedSalesCount() {
        return finalizedSalesCount;
    }

    public BigDecimal getTotalReceipts() {
        return totalReceipts;
    }

    public BigDecimal getAllocatedReceipts() {
        return allocatedReceipts;
    }

    public BigDecimal getOutstandingBalance() {
        return outstandingBalance;
    }

    public BigDecimal getCustomerAdvance() {
        return customerAdvance;
    }

    public BigDecimal getAdvanceBalance() {
        return customerAdvance;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public boolean hasCreditLimit() {
        return creditLimit != null && creditLimit.compareTo(BigDecimal.ZERO) >= 0;
    }

    public BigDecimal getAvailableCredit() {
        if (!hasCreditLimit()) {
            return null;
        }
        return creditLimit.subtract(outstandingBalance).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isCreditExceeded() {
        if (!hasCreditLimit()) {
            return false;
        }
        return outstandingBalance.compareTo(creditLimit) > 0;
    }

    public boolean hasOutstandingDebt() {
        return outstandingBalance.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean hasAdvance() {
        return customerAdvance.compareTo(BigDecimal.ZERO) > 0;
    }

    // --- Formatted Presentation ---

    public String getFormattedOpeningBalance() {
        return CurrencyFormatter.format(openingBalance);
    }

    public String getFormattedOpeningBalanceDate() {
        return openingBalanceDate != null ? DateTimeUtil.formatDate(openingBalanceDate) : "-";
    }

    public String getFormattedTotalFinalizedSales() {
        return CurrencyFormatter.format(totalFinalizedSales);
    }

    public String getFormattedTotalReceipts() {
        return CurrencyFormatter.format(totalReceipts);
    }

    public String getFormattedAllocatedReceipts() {
        return CurrencyFormatter.format(allocatedReceipts);
    }

    public String getFormattedOutstandingBalance() {
        return CurrencyFormatter.format(outstandingBalance);
    }

    public String getFormattedCustomerAdvance() {
        return CurrencyFormatter.format(customerAdvance);
    }

    public String getFormattedCreditLimit() {
        return creditLimit != null ? CurrencyFormatter.format(creditLimit) : "No Limit (मर्यादा नाही)";
    }

    public String getFormattedAvailableCredit() {
        BigDecimal avail = getAvailableCredit();
        return avail != null ? CurrencyFormatter.format(avail) : "Unlimited (अमर्यादित)";
    }
}

