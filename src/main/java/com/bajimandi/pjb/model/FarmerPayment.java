package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Domain entity representing a payment disbursed to a farmer.
 * Table: `payments`.
 * Supports full payments, partial bill allocations, advance payments, and multi-bill allocations.
 */
public class FarmerPayment {

    private Long paymentId;
    private String paymentNumber;
    private Long farmerId;
    private LocalDate paymentDate;
    private BigDecimal amount = BigDecimal.ZERO;
    private String paymentMode = "CASH"; // 'CASH', 'UPI', 'BANK'
    private String referenceNumber;
    private String notes;
    private LocalDateTime createdAt;

    // Presentation / Denormalized fields
    private String farmerName;
    private String farmerMobile;
    private String farmerVillage;

    // Allocated Bills
    private List<PaymentAllocation> allocations = new ArrayList<>();
    private BigDecimal totalAllocatedSummary;

    public FarmerPayment() {
    }

    public FarmerPayment(Long farmerId, LocalDate paymentDate, BigDecimal amount, String paymentMode) {
        this.farmerId = farmerId;
        this.paymentDate = (paymentDate != null) ? paymentDate : LocalDate.now();
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.paymentMode = (paymentMode != null && !paymentMode.isBlank()) ? paymentMode.toUpperCase() : "CASH";
    }

    // --- Accessors ---

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public Long getId() {
        return paymentId;
    }

    public void setId(Long id) {
        this.paymentId = id;
    }

    public String getPaymentNumber() {
        if (paymentNumber != null && !paymentNumber.isBlank()) {
            return paymentNumber;
        }
        if (paymentId != null) {
            return String.format("PAY-%05d", paymentId);
        }
        return "PAY-NEW";
    }

    public void setPaymentNumber(String paymentNumber) {
        this.paymentNumber = paymentNumber;
    }

    public Long getFarmerId() {
        return farmerId;
    }

    public void setFarmerId(Long farmerId) {
        this.farmerId = farmerId;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDate paymentDate) {
        this.paymentDate = paymentDate;
    }

    public BigDecimal getAmount() {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getPaymentMode() {
        return paymentMode != null ? paymentMode : "CASH";
    }

    public void setPaymentMode(String paymentMode) {
        this.paymentMode = (paymentMode != null && !paymentMode.isBlank()) ? paymentMode.toUpperCase() : "CASH";
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getFarmerName() {
        return farmerName != null ? farmerName : "";
    }

    public void setFarmerName(String farmerName) {
        this.farmerName = farmerName;
    }

    public String getFarmerMobile() {
        return farmerMobile;
    }

    public void setFarmerMobile(String farmerMobile) {
        this.farmerMobile = farmerMobile;
    }

    public String getFarmerVillage() {
        return farmerVillage;
    }

    public void setFarmerVillage(String farmerVillage) {
        this.farmerVillage = farmerVillage;
    }

    public List<PaymentAllocation> getAllocations() {
        return allocations != null ? allocations : List.of();
    }

    public void setAllocations(List<PaymentAllocation> allocations) {
        this.allocations = (allocations != null) ? allocations : new ArrayList<>();
    }

    public void addAllocation(PaymentAllocation allocation) {
        if (allocation != null) {
            if (this.allocations == null) {
                this.allocations = new ArrayList<>();
            }
            this.allocations.add(allocation);
        }
    }

    // --- Financial Aggregate Helpers ---

    public void setTotalAllocatedSummary(BigDecimal totalAllocatedSummary) {
        this.totalAllocatedSummary = (totalAllocatedSummary != null)
                ? totalAllocatedSummary.setScale(2, RoundingMode.HALF_UP)
                : null;
    }

    /**
     * Calculates the total amount allocated to finalized bills.
     */
    public BigDecimal getAllocatedAmount() {
        if (allocations != null && !allocations.isEmpty()) {
            return allocations.stream()
                    .map(PaymentAllocation::getAllocatedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
        }
        if (totalAllocatedSummary != null) {
            return totalAllocatedSummary;
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates unallocated payment balance retained as farmer advance.
     * Formula: Unallocated Advance = Payment Amount - Total Allocations
     */
    public BigDecimal getUnallocatedAdvance() {
        BigDecimal allocated = getAllocatedAmount();
        BigDecimal diff = getAmount().subtract(allocated);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isFullyAllocated() {
        return getAmount().compareTo(BigDecimal.ZERO) > 0 &&
                getAllocatedAmount().compareTo(getAmount()) >= 0;
    }

    public boolean isAdvanceOnly() {
        return getAllocatedAmount().compareTo(BigDecimal.ZERO) == 0;
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedAmount() {
        return CurrencyFormatter.format(getAmount());
    }

    public String getFormattedAllocatedAmount() {
        return CurrencyFormatter.format(getAllocatedAmount());
    }

    public String getFormattedUnallocatedAdvance() {
        return CurrencyFormatter.format(getUnallocatedAdvance());
    }

    public String getFormattedPaymentDate() {
        return DateTimeUtil.formatDate(getPaymentDate());
    }

    public String getFormattedDate() {
        return getFormattedPaymentDate();
    }

    public String getFormattedCreatedAt() {
        return createdAt != null ? DateTimeUtil.format(createdAt) : "-";
    }

    public String getFarmerDisplayInfo() {
        StringBuilder sb = new StringBuilder(getFarmerName());
        if (farmerVillage != null && !farmerVillage.isBlank()) {
            sb.append(" (").append(farmerVillage).append(")");
        }
        return sb.toString();
    }
}
