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
 * Domain entity representing an internal payment received from a customer.
 * Table: `customer_receipts`.
 * Used exclusively for internal accounting and tracking by the mandi dalal.
 * Supports manual allocation across finalized sales invoices, advance tracking, and controlled reversals.
 */
public class CustomerPayment {

    private Long paymentId;
    private String paymentNumber;
    private Long customerId;
    private LocalDate paymentDate;
    private BigDecimal amount = BigDecimal.ZERO;
    private String paymentMode = "CASH"; // 'CASH', 'UPI', 'BANK'
    private String referenceNumber;
    private String notes;
    private String status = "ACTIVE"; // 'ACTIVE', 'REVERSED'
    private LocalDateTime reversedAt;
    private String reversalReason;
    private Long reversedBy;
    private LocalDateTime createdAt;

    // Joined / Presentation fields
    private String customerName;
    private String customerMobile;
    private String customerBusiness;
    private String customerVillage;

    // Allocations
    private List<CustomerPaymentAllocation> allocations = new ArrayList<>();
    private BigDecimal totalAllocatedSummary;

    public CustomerPayment() {
    }

    public CustomerPayment(Long customerId, LocalDate paymentDate, BigDecimal amount, String paymentMode) {
        this.customerId = customerId;
        this.paymentDate = (paymentDate != null) ? paymentDate : LocalDate.now();
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.paymentMode = (paymentMode != null && !paymentMode.isBlank()) ? paymentMode.toUpperCase() : "CASH";
        this.status = "ACTIVE";
    }

    // --- Accessors & Mutators ---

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
            return String.format("CPAY-%05d", paymentId);
        }
        return "CPAY-NEW";
    }

    public void setPaymentNumber(String paymentNumber) {
        this.paymentNumber = paymentNumber;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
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
        this.paymentMode = (paymentMode != null) ? paymentMode.trim().toUpperCase() : null;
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

    public String getStatus() {
        return status != null ? status : "ACTIVE";
    }

    public void setStatus(String status) {
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(getStatus());
    }

    public boolean isReversed() {
        return "REVERSED".equalsIgnoreCase(getStatus());
    }

    public LocalDateTime getReversedAt() {
        return reversedAt;
    }

    public void setReversedAt(LocalDateTime reversedAt) {
        this.reversedAt = reversedAt;
    }

    public String getReversalReason() {
        return reversalReason;
    }

    public void setReversalReason(String reversalReason) {
        this.reversalReason = reversalReason;
    }

    public Long getReversedBy() {
        return reversedBy;
    }

    public void setReversedBy(Long reversedBy) {
        this.reversedBy = reversedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerMobile() {
        return customerMobile;
    }

    public void setCustomerMobile(String customerMobile) {
        this.customerMobile = customerMobile;
    }

    public String getCustomerBusiness() {
        return customerBusiness;
    }

    public void setCustomerBusiness(String customerBusiness) {
        this.customerBusiness = customerBusiness;
    }

    public String getCustomerVillage() {
        return customerVillage;
    }

    public void setCustomerVillage(String customerVillage) {
        this.customerVillage = customerVillage;
    }

    public List<CustomerPaymentAllocation> getAllocations() {
        return allocations;
    }

    public void setAllocations(List<CustomerPaymentAllocation> allocations) {
        this.allocations = (allocations != null) ? allocations : new ArrayList<>();
    }

    public void addAllocation(CustomerPaymentAllocation allocation) {
        if (allocation != null) {
            this.allocations.add(allocation);
        }
    }

    // --- Computed Financial Totals ---

    public void setTotalAllocatedSummary(BigDecimal totalAllocatedSummary) {
        this.totalAllocatedSummary = (totalAllocatedSummary != null)
                ? totalAllocatedSummary.setScale(2, RoundingMode.HALF_UP)
                : null;
    }

    public BigDecimal getTotalAllocated() {
        if (allocations != null && !allocations.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (CustomerPaymentAllocation alloc : allocations) {
                if (alloc != null && alloc.getAllocatedAmount() != null) {
                    sum = sum.add(alloc.getAllocatedAmount());
                }
            }
            return sum.setScale(2, RoundingMode.HALF_UP);
        }
        if (totalAllocatedSummary != null) {
            return totalAllocatedSummary;
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getUnallocatedAdvance() {
        BigDecimal totalAlloc = getTotalAllocated();
        BigDecimal diff = getAmount().subtract(totalAlloc);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedAmount() {
        return CurrencyFormatter.formatRupees(getAmount());
    }

    public String getFormattedTotalAllocated() {
        return CurrencyFormatter.formatRupees(getTotalAllocated());
    }

    public String getFormattedAllocatedAmount() {
        return getFormattedTotalAllocated();
    }

    public String getFormattedUnallocatedAdvance() {
        return CurrencyFormatter.formatRupees(getUnallocatedAdvance());
    }

    public String getFormattedPaymentDate() {
        return DateTimeUtil.formatDate(paymentDate);
    }

    public String getFormattedDate() {
        return getFormattedPaymentDate();
    }

    public String getFormattedCreatedAt() {
        return DateTimeUtil.formatDateTime(createdAt);
    }

    public String getFormattedReversedAt() {
        return DateTimeUtil.formatDateTime(reversedAt);
    }

    public String getFormattedCustomerDetails() {
        StringBuilder sb = new StringBuilder();
        if (customerName != null) sb.append(customerName);
        if (customerBusiness != null && !customerBusiness.isBlank()) sb.append(" (").append(customerBusiness).append(")");
        if (customerVillage != null && !customerVillage.isBlank()) sb.append(" - ").append(customerVillage);
        return sb.toString();
    }

    @Override
    public String toString() {
        return "CustomerPayment{" +
                "paymentId=" + paymentId +
                ", paymentNumber='" + paymentNumber + '\'' +
                ", customerId=" + customerId +
                ", paymentDate=" + paymentDate +
                ", amount=" + amount +
                ", paymentMode='" + paymentMode + '\'' +
                ", status='" + status + '\'' +
                ", totalAllocated=" + getTotalAllocated() +
                ", unallocatedAdvance=" + getUnallocatedAdvance() +
                '}';
    }
}

