package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Represents a single chronological row in a Farmer's account ledger statement.
 */
public class FarmerLedgerItem {

    private final LocalDate transactionDate;
    private final String transactionType;   // BILL, PAYMENT, ADVANCE, ADJUSTMENT
    private final String referenceNo;
    private final String description;
    private final BigDecimal debitAmount;   // Cash disbursed to farmer (decreases dalal payable)
    private final BigDecimal creditAmount;  // Finalized bill amount (increases dalal payable)
    private BigDecimal runningBalance;      // Running net payable balance after this transaction

    public FarmerLedgerItem(LocalDate transactionDate, String transactionType, String referenceNo,
                            String description, BigDecimal debitAmount, BigDecimal creditAmount,
                            BigDecimal runningBalance) {
        this.transactionDate = transactionDate;
        this.transactionType = transactionType;
        this.referenceNo = referenceNo;
        this.description = description;
        this.debitAmount = debitAmount != null ? debitAmount : BigDecimal.ZERO;
        this.creditAmount = creditAmount != null ? creditAmount : BigDecimal.ZERO;
        this.runningBalance = runningBalance != null ? runningBalance : BigDecimal.ZERO;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public String getFormattedDate() {
        return transactionDate != null ? DateTimeUtil.format(transactionDate) : "-";
    }

    public String getTransactionType() {
        return transactionType;
    }

    public String getReferenceNo() {
        return referenceNo != null ? referenceNo : "-";
    }

    public String getDescription() {
        return description != null ? description : "-";
    }

    public BigDecimal getDebitAmount() {
        return debitAmount;
    }

    public String getFormattedDebit() {
        if (debitAmount.compareTo(BigDecimal.ZERO) == 0) {
            return "-";
        }
        return CurrencyFormatter.format(debitAmount);
    }

    public BigDecimal getCreditAmount() {
        return creditAmount;
    }

    public String getFormattedCredit() {
        if (creditAmount.compareTo(BigDecimal.ZERO) == 0) {
            return "-";
        }
        return CurrencyFormatter.format(creditAmount);
    }

    public BigDecimal getRunningBalance() {
        return runningBalance;
    }

    public void setRunningBalance(BigDecimal runningBalance) {
        this.runningBalance = runningBalance != null ? runningBalance : BigDecimal.ZERO;
    }

    public String getFormattedRunningBalance() {
        return CurrencyFormatter.format(runningBalance);
    }

    public boolean isBill() {
        return "BILL".equalsIgnoreCase(transactionType);
    }

    public boolean isPayment() {
        return "PAYMENT".equalsIgnoreCase(transactionType) || "ADVANCE".equalsIgnoreCase(transactionType);
    }
}

