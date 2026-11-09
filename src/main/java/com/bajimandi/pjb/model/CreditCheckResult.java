package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Encapsulates the results of a prospective credit limit check for a customer sale.
 */
public class CreditCheckResult {

    private final boolean hasLimit;
    private final BigDecimal creditLimit;
    private final BigDecimal currentOutstanding;
    private final BigDecimal newSaleAmount;
    private final BigDecimal projectedOutstanding;
    private final BigDecimal remainingCredit;
    private final boolean exceeded;
    private final BigDecimal excessAmount;

    public CreditCheckResult(BigDecimal creditLimit, BigDecimal currentOutstanding, BigDecimal newSaleAmount) {
        this.currentOutstanding = (currentOutstanding != null) ? currentOutstanding.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.newSaleAmount = (newSaleAmount != null) ? newSaleAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.projectedOutstanding = this.currentOutstanding.add(this.newSaleAmount).setScale(2, RoundingMode.HALF_UP);

        if (creditLimit != null && creditLimit.compareTo(BigDecimal.ZERO) >= 0) {
            this.hasLimit = true;
            this.creditLimit = creditLimit.setScale(2, RoundingMode.HALF_UP);
            this.remainingCredit = this.creditLimit.subtract(this.projectedOutstanding).setScale(2, RoundingMode.HALF_UP);
            this.exceeded = this.projectedOutstanding.compareTo(this.creditLimit) > 0;
            this.excessAmount = this.exceeded ? this.projectedOutstanding.subtract(this.creditLimit).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        } else {
            this.hasLimit = false;
            this.creditLimit = null;
            this.remainingCredit = null;
            this.exceeded = false;
            this.excessAmount = BigDecimal.ZERO;
        }
    }

    public boolean hasLimit() {
        return hasLimit;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public BigDecimal getCurrentOutstanding() {
        return currentOutstanding;
    }

    public BigDecimal getNewSaleAmount() {
        return newSaleAmount;
    }

    public BigDecimal getProjectedOutstanding() {
        return projectedOutstanding;
    }

    public BigDecimal getRemainingCredit() {
        return remainingCredit;
    }

    public boolean isExceeded() {
        return exceeded;
    }

    public BigDecimal getExcessAmount() {
        return excessAmount;
    }

    public String getFormattedCreditLimit() {
        return hasLimit ? CurrencyFormatter.format(creditLimit) : "No Limit (मर्यादा नाही)";
    }

    public String getFormattedCurrentOutstanding() {
        return CurrencyFormatter.format(currentOutstanding);
    }

    public String getFormattedProjectedOutstanding() {
        return CurrencyFormatter.format(projectedOutstanding);
    }

    public String getFormattedExcessAmount() {
        return CurrencyFormatter.format(excessAmount);
    }
}

