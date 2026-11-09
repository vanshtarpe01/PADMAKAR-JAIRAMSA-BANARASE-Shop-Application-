package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Report row for Farmer Payment Disbursement Report.
 */
public class FarmerPaymentRow {

    private Long paymentId;
    private String paymentNumber;
    private LocalDate paymentDate;
    private Long farmerId;
    private String farmerName;
    private String farmerVillage;
    private String paymentMode;
    private String referenceNumber;
    private BigDecimal amount = BigDecimal.ZERO;
    private BigDecimal allocatedAmount = BigDecimal.ZERO;
    private BigDecimal unallocatedAdvance = BigDecimal.ZERO;
    private String notes;

    public FarmerPaymentRow() {
    }

    public FarmerPaymentRow(Long paymentId, String paymentNumber, LocalDate paymentDate,
                            Long farmerId, String farmerName, String farmerVillage,
                            String paymentMode, String referenceNumber, BigDecimal amount,
                            BigDecimal allocatedAmount, String notes) {
        this.paymentId = paymentId;
        this.paymentNumber = (paymentNumber != null && !paymentNumber.isBlank()) ? paymentNumber : String.format("PAY-%05d", paymentId);
        this.paymentDate = paymentDate;
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.farmerVillage = farmerVillage;
        this.paymentMode = paymentMode;
        this.referenceNumber = referenceNumber;
        this.amount = amount != null ? amount : BigDecimal.ZERO;
        this.allocatedAmount = allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO;
        BigDecimal diff = this.amount.subtract(this.allocatedAmount);
        this.unallocatedAdvance = diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
        this.notes = notes;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public String getPaymentNumber() {
        return paymentNumber;
    }

    public void setPaymentNumber(String paymentNumber) {
        this.paymentNumber = paymentNumber;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDate paymentDate) {
        this.paymentDate = paymentDate;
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

    public String getPaymentMode() {
        return paymentMode;
    }

    public void setPaymentMode(String paymentMode) {
        this.paymentMode = paymentMode;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getAllocatedAmount() {
        return allocatedAmount;
    }

    public void setAllocatedAmount(BigDecimal allocatedAmount) {
        this.allocatedAmount = allocatedAmount;
    }

    public BigDecimal getUnallocatedAdvance() {
        return unallocatedAdvance;
    }

    public void setUnallocatedAdvance(BigDecimal unallocatedAdvance) {
        this.unallocatedAdvance = unallocatedAdvance;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getFormattedPaymentDate() {
        return DateTimeUtil.formatDate(paymentDate);
    }

    public String getFormattedAmount() {
        return CurrencyFormatter.formatRupees(amount);
    }

    public String getFormattedAllocatedAmount() {
        return CurrencyFormatter.formatRupees(allocatedAmount);
    }

    public String getFormattedUnallocatedAdvance() {
        return CurrencyFormatter.formatRupees(unallocatedAdvance);
    }

    public String getFarmerDisplay() {
        return farmerName + (farmerVillage != null && !farmerVillage.isBlank() ? " (" + farmerVillage + ")" : "");
    }
}

