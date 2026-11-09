package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Domain entity representing an immutable entry in the Farmer Account Ledger.
 * Sign convention:
 * - Finalized farmer bill increases liability / payable (Debit).
 * - Allocated farmer payment decreases liability / payable (Credit).
 * - Running Balance = Previous Balance + Debit - Credit.
 * - Unallocated farmer payments remain as separate farmer advances.
 */
public class FarmerLedgerEntry {

    private LocalDate date;
    private String transactionType; // 'BILL', 'PAYMENT', 'OPENING_BALANCE'
    private String referenceNumber;
    private String description;
    private BigDecimal debit = BigDecimal.ZERO;  // Bill amount (adds to payable)
    private BigDecimal credit = BigDecimal.ZERO; // Payment allocated (reduces payable)
    private BigDecimal runningBalance = BigDecimal.ZERO;
    private BigDecimal unallocatedAdvance = BigDecimal.ZERO;
    private Long transactionId;
    private LocalDateTime createdAt;

    public FarmerLedgerEntry() {
    }

    public FarmerLedgerEntry(LocalDate date, String transactionType, String referenceNumber,
                             String description, BigDecimal debit, BigDecimal credit, BigDecimal runningBalance) {
        this.date = date;
        this.transactionType = transactionType;
        this.referenceNumber = referenceNumber;
        this.description = description;
        this.debit = (debit != null) ? debit.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.credit = (credit != null) ? credit.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.runningBalance = (runningBalance != null) ? runningBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    // --- Accessors ---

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

    public String getReferenceNumber() {
        return referenceNumber != null ? referenceNumber : "-";
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }

    public String getDescription() {
        return description != null ? description : "";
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

    public BigDecimal getUnallocatedAdvance() {
        return unallocatedAdvance != null ? unallocatedAdvance : BigDecimal.ZERO;
    }

    public void setUnallocatedAdvance(BigDecimal unallocatedAdvance) {
        this.unallocatedAdvance = (unallocatedAdvance != null) ? unallocatedAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) {
        this.transactionId = transactionId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // --- Helpers ---

    public boolean isBill() {
        return "BILL".equalsIgnoreCase(transactionType);
    }

    public boolean isPayment() {
        return "PAYMENT".equalsIgnoreCase(transactionType);
    }

    public boolean isOpeningBalance() {
        return "OPENING_BALANCE".equalsIgnoreCase(transactionType);
    }

    public String getFormattedDate() {
        return DateTimeUtil.formatDate(getDate());
    }

    public String getFormattedDebit() {
        return (debit != null && debit.compareTo(BigDecimal.ZERO) > 0) ? CurrencyFormatter.format(debit) : "-";
    }

    public String getFormattedCredit() {
        return (credit != null && credit.compareTo(BigDecimal.ZERO) > 0) ? CurrencyFormatter.format(credit) : "-";
    }

    public String getFormattedRunningBalance() {
        return CurrencyFormatter.format(getRunningBalance());
    }

    public String getFormattedAdvance() {
        return (unallocatedAdvance != null && unallocatedAdvance.compareTo(BigDecimal.ZERO) > 0)
                ? CurrencyFormatter.format(unallocatedAdvance) : "-";
    }
}

