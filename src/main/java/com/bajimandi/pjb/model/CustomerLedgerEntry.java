package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Domain entity representing a single chronological entry in the Customer Udhari Ledger.
 * Follows standard mandi credit accounting sign conventions:
 * - Finalized sale increases outstanding debt (Debit).
 * - Allocated payment decreases outstanding debt (Credit).
 * - Opening balance increases initial outstanding debt (Debit).
 * - Reversals restore debit or credit as appropriate.
 */
public class CustomerLedgerEntry {

    private Long transactionId;
    private LocalDate date;
    private String transactionType; // 'OPENING_BALANCE', 'SALE', 'PAYMENT', 'PAYMENT_REVERSAL'
    private String referenceNo;
    private String description;
    private BigDecimal debit = BigDecimal.ZERO;
    private BigDecimal credit = BigDecimal.ZERO;
    private BigDecimal runningBalance = BigDecimal.ZERO;
    private LocalDateTime createdAt;
    private String status; // 'ACTIVE', 'FINALIZED', 'REVERSED', etc.

    public CustomerLedgerEntry() {
    }

    public CustomerLedgerEntry(Long transactionId, LocalDate date, String transactionType, String referenceNo,
                               String description, BigDecimal debit, BigDecimal credit, LocalDateTime createdAt) {
        this.transactionId = transactionId;
        this.date = date;
        this.transactionType = transactionType;
        this.referenceNo = referenceNo;
        this.description = description;
        this.debit = (debit != null) ? debit.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.credit = (credit != null) ? credit.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.createdAt = createdAt;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) {
        this.transactionId = transactionId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public String getReferenceNo() {
        return referenceNo;
    }

    public void setReferenceNo(String referenceNo) {
        this.referenceNo = referenceNo;
    }

    public String getReferenceNumber() {
        return referenceNo;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNo = referenceNumber;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getDebit() {
        return debit != null ? debit : BigDecimal.ZERO;
    }

    public void setDebit(BigDecimal debit) {
        this.debit = (debit != null) ? debit.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getCredit() {
        return credit != null ? credit : BigDecimal.ZERO;
    }

    public void setCredit(BigDecimal credit) {
        this.credit = (credit != null) ? credit.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getRunningBalance() {
        return runningBalance != null ? runningBalance : BigDecimal.ZERO;
    }

    public void setRunningBalance(BigDecimal runningBalance) {
        this.runningBalance = (runningBalance != null) ? runningBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    // --- Type Helpers ---

    public boolean isSale() {
        return "SALE".equalsIgnoreCase(transactionType);
    }

    public boolean isPayment() {
        return "PAYMENT".equalsIgnoreCase(transactionType);
    }

    public boolean isOpeningBalance() {
        return "OPENING_BALANCE".equalsIgnoreCase(transactionType);
    }

    public boolean isReversal() {
        return "PAYMENT_REVERSAL".equalsIgnoreCase(transactionType);
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedDate() {
        return DateTimeUtil.formatDate(date);
    }

    public String getFormattedDebit() {
        if (debit == null || debit.compareTo(BigDecimal.ZERO) == 0) {
            return "-";
        }
        return CurrencyFormatter.formatRupees(debit);
    }

    public String getFormattedCredit() {
        if (credit == null || credit.compareTo(BigDecimal.ZERO) == 0) {
            return "-";
        }
        return CurrencyFormatter.formatRupees(credit);
    }

    public String getFormattedRunningBalance() {
        return CurrencyFormatter.formatRupees(getRunningBalance());
    }

    @Override
    public String toString() {
        return "CustomerLedgerEntry{" +
                "date=" + date +
                ", transactionType='" + transactionType + '\'' +
                ", referenceNo='" + referenceNo + '\'' +
                ", debit=" + debit +
                ", credit=" + credit +
                ", runningBalance=" + runningBalance +
                '}';
    }
}

