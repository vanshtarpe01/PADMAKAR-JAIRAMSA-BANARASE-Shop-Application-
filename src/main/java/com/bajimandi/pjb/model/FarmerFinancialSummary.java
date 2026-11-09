package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;

/**
 * Encapsulates the complete financial summary for an individual farmer.
 * Segregates payable liabilities from unallocated farmer advances.
 */
public class FarmerFinancialSummary {

    private final BigDecimal totalBillsAmount;
    private final int finalizedBillsCount;
    private final BigDecimal totalPaymentsAmount;
    private final BigDecimal totalAllocatedAmount;
    private final BigDecimal outstandingPayable;
    private final BigDecimal unallocatedAdvance;

    public FarmerFinancialSummary(BigDecimal totalBillsAmount, int finalizedBillsCount,
                                  BigDecimal totalPaymentsAmount, BigDecimal totalAllocatedAmount) {
        this.totalBillsAmount = totalBillsAmount != null ? totalBillsAmount : BigDecimal.ZERO;
        this.finalizedBillsCount = finalizedBillsCount;
        this.totalPaymentsAmount = totalPaymentsAmount != null ? totalPaymentsAmount : BigDecimal.ZERO;
        this.totalAllocatedAmount = totalAllocatedAmount != null ? totalAllocatedAmount : BigDecimal.ZERO;

        // Outstanding Payable = Total Finalized Bills - Total Allocated to Bills
        this.outstandingPayable = this.totalBillsAmount.subtract(this.totalAllocatedAmount).max(BigDecimal.ZERO);

        // Unallocated Farmer Advance = Total Payments Disbursed - Total Allocations
        this.unallocatedAdvance = this.totalPaymentsAmount.subtract(this.totalAllocatedAmount).max(BigDecimal.ZERO);
    }

    public static FarmerFinancialSummary empty() {
        return new FarmerFinancialSummary(BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public BigDecimal getTotalBillsAmount() {
        return totalBillsAmount;
    }

    public int getFinalizedBillsCount() {
        return finalizedBillsCount;
    }

    public BigDecimal getTotalPaymentsAmount() {
        return totalPaymentsAmount;
    }

    public BigDecimal getTotalAllocatedAmount() {
        return totalAllocatedAmount;
    }

    public BigDecimal getOutstandingPayable() {
        return outstandingPayable;
    }

    public BigDecimal getUnallocatedAdvance() {
        return unallocatedAdvance;
    }

    public boolean hasOutstandingDebt() {
        return outstandingPayable.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean hasUnallocatedAdvance() {
        return unallocatedAdvance.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean hasUnresolvedBalance() {
        return hasOutstandingDebt() || hasUnallocatedAdvance();
    }

    public String getFormattedTotalBills() {
        return CurrencyFormatter.format(totalBillsAmount);
    }

    public String getFormattedTotalPayments() {
        return CurrencyFormatter.format(totalPaymentsAmount);
    }

    public String getFormattedOutstandingPayable() {
        return CurrencyFormatter.format(outstandingPayable);
    }

    public String getFormattedUnallocatedAdvance() {
        return CurrencyFormatter.format(unallocatedAdvance);
    }
}

