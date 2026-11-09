package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Domain entity representing a Customer Sales Invoice / Udhari transaction.
 * Maps to the `customer_sales` table in `bajimandi_db`.
 *
 * Adheres to Phase 11 rules:
 * - Payment status and received amounts are dynamically derived from `customer_payment_allocations`.
 * - No duplicate payment fields are stored in `customer_sales`.
 * - Advances are segregated and not auto-offset.
 * - Zero interest charged.
 */
public class CustomerSale {

    private Long saleId;
    private String invoiceNo;
    private Long customerId;
    private LocalDate saleDate = LocalDate.now();
    private LocalDate dueDate;
    private BigDecimal grossTotal = BigDecimal.ZERO;
    private BigDecimal discountAmount = BigDecimal.ZERO;
    private BigDecimal netTotal = BigDecimal.ZERO;
    private String status = "DRAFT"; // 'DRAFT', 'FINALIZED', 'CANCELLED'
    private String notes;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime finalizedAt;

    // Joined Customer details for UI convenience
    private String customerName;
    private String customerCode;
    private String customerMobile;
    private String customerBusinessName;
    private String customerVillage;
    private BigDecimal customerCreditLimit;
    private BigDecimal customerCurrentOutstanding;
    private BigDecimal customerAdvance;

    // Line items
    private List<CustomerSaleItem> items = new ArrayList<>();

    // Dynamic fields derived from `customer_payment_allocations`
    private BigDecimal amountReceived = BigDecimal.ZERO;
    private BigDecimal outstandingAmount = BigDecimal.ZERO;
    private String paymentStatus = "UNPAID"; // 'UNPAID', 'PARTIALLY_PAID', 'FULLY_PAID', 'DRAFT', 'CANCELLED'

    public CustomerSale() {
    }

    public CustomerSale(String invoiceNo, Long customerId, LocalDate saleDate) {
        this.invoiceNo = invoiceNo;
        this.customerId = customerId;
        this.saleDate = saleDate != null ? saleDate : LocalDate.now();
        this.status = "DRAFT";
    }

    // --- Status Helpers ---

    public boolean isDraft() {
        return "DRAFT".equalsIgnoreCase(this.status);
    }

    public boolean isFinalized() {
        return "FINALIZED".equalsIgnoreCase(this.status);
    }

    public boolean isCancelled() {
        return "CANCELLED".equalsIgnoreCase(this.status);
    }

    /**
     * Dynamically determines payment status based on sale status and allocated receipts.
     */
    public void computeDynamicPaymentStatus() {
        if (isDraft()) {
            this.paymentStatus = "DRAFT";
            this.outstandingAmount = this.netTotal != null ? this.netTotal : BigDecimal.ZERO;
            return;
        }
        if (isCancelled()) {
            this.paymentStatus = "CANCELLED";
            this.outstandingAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return;
        }

        BigDecimal net = (this.netTotal != null) ? this.netTotal : BigDecimal.ZERO;
        BigDecimal paid = (this.amountReceived != null) ? this.amountReceived : BigDecimal.ZERO;

        BigDecimal diff = net.subtract(paid);
        this.outstandingAmount = diff.compareTo(BigDecimal.ZERO) > 0 ? diff.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (paid.compareTo(BigDecimal.ZERO) <= 0) {
            this.paymentStatus = "UNPAID";
        } else if (paid.compareTo(net) < 0) {
            this.paymentStatus = "PARTIALLY_PAID";
        } else {
            this.paymentStatus = "FULLY_PAID";
        }
    }

    // --- Getters & Setters ---

    public Long getSaleId() {
        return saleId;
    }

    public void setSaleId(Long saleId) {
        this.saleId = saleId;
    }

    public String getInvoiceNo() {
        return invoiceNo;
    }

    public void setInvoiceNo(String invoiceNo) {
        this.invoiceNo = invoiceNo;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public LocalDate getSaleDate() {
        return saleDate;
    }

    public void setSaleDate(LocalDate saleDate) {
        this.saleDate = saleDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public BigDecimal getGrossTotal() {
        return grossTotal != null ? grossTotal : BigDecimal.ZERO;
    }

    public void setGrossTotal(BigDecimal grossTotal) {
        this.grossTotal = (grossTotal != null) ? grossTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount != null ? discountAmount : BigDecimal.ZERO;
    }

    public void setDiscountAmount(BigDecimal discountAmount) {
        this.discountAmount = (discountAmount != null) ? discountAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getNetTotal() {
        return netTotal != null ? netTotal : BigDecimal.ZERO;
    }

    public void setNetTotal(BigDecimal netTotal) {
        this.netTotal = (netTotal != null) ? netTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getStatus() {
        return status != null ? status.toUpperCase() : "DRAFT";
    }

    public void setStatus(String status) {
        this.status = status != null ? status.toUpperCase() : "DRAFT";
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

    public LocalDateTime getFinalizedAt() {
        return finalizedAt;
    }

    public void setFinalizedAt(LocalDateTime finalizedAt) {
        this.finalizedAt = finalizedAt;
    }

    public List<CustomerSaleItem> getItems() {
        return items;
    }

    public void setItems(List<CustomerSaleItem> items) {
        this.items = items != null ? items : new ArrayList<>();
    }

    public void addItem(CustomerSaleItem item) {
        if (item != null) {
            this.items.add(item);
        }
    }

    public void removeItem(CustomerSaleItem item) {
        if (item != null) {
            this.items.remove(item);
        }
    }

    // --- Joined Customer Details ---

    public String getCustomerName() {
        return customerName != null ? customerName : "-";
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerCode() {
        return customerCode != null ? customerCode : "-";
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }

    public String getCustomerMobile() {
        return customerMobile != null ? customerMobile : "-";
    }

    public void setCustomerMobile(String customerMobile) {
        this.customerMobile = customerMobile;
    }

    public String getCustomerBusinessName() {
        return customerBusinessName;
    }

    public void setCustomerBusinessName(String customerBusinessName) {
        this.customerBusinessName = customerBusinessName;
    }

    public String getCustomerVillage() {
        return customerVillage;
    }

    public void setCustomerVillage(String customerVillage) {
        this.customerVillage = customerVillage;
    }

    public BigDecimal getCustomerCreditLimit() {
        return customerCreditLimit;
    }

    public void setCustomerCreditLimit(BigDecimal customerCreditLimit) {
        this.customerCreditLimit = (customerCreditLimit != null) ? customerCreditLimit.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public BigDecimal getCustomerCurrentOutstanding() {
        return customerCurrentOutstanding != null ? customerCurrentOutstanding : BigDecimal.ZERO;
    }

    public void setCustomerCurrentOutstanding(BigDecimal customerCurrentOutstanding) {
        this.customerCurrentOutstanding = (customerCurrentOutstanding != null) ? customerCurrentOutstanding.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getCustomerAdvance() {
        return customerAdvance != null ? customerAdvance : BigDecimal.ZERO;
    }

    public void setCustomerAdvance(BigDecimal customerAdvance) {
        this.customerAdvance = (customerAdvance != null) ? customerAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    // --- Dynamic Receipt & Payment Metrics ---

    public BigDecimal getAmountReceived() {
        return amountReceived != null ? amountReceived : BigDecimal.ZERO;
    }

    public void setAmountReceived(BigDecimal amountReceived) {
        this.amountReceived = (amountReceived != null) ? amountReceived.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        computeDynamicPaymentStatus();
    }

    public BigDecimal getOutstandingAmount() {
        return outstandingAmount != null ? outstandingAmount : BigDecimal.ZERO;
    }

    public void setOutstandingAmount(BigDecimal outstandingAmount) {
        this.outstandingAmount = (outstandingAmount != null) ? outstandingAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getPaymentStatus() {
        return paymentStatus != null ? paymentStatus : "UNPAID";
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public boolean isFullyPaid() {
        return "FULLY_PAID".equalsIgnoreCase(this.paymentStatus);
    }

    public boolean isPartiallyPaid() {
        return "PARTIALLY_PAID".equalsIgnoreCase(this.paymentStatus);
    }

    public boolean isUnpaid() {
        return "UNPAID".equalsIgnoreCase(this.paymentStatus);
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedSaleDate() {
        return saleDate != null ? DateTimeUtil.formatDate(saleDate) : "-";
    }

    public String getFormattedDueDate() {
        return dueDate != null ? DateTimeUtil.formatDate(dueDate) : "-";
    }

    public String getFormattedGrossTotal() {
        return CurrencyFormatter.format(getGrossTotal());
    }

    public String getFormattedDiscount() {
        return CurrencyFormatter.format(getDiscountAmount());
    }

    public String getFormattedNetTotal() {
        return CurrencyFormatter.format(getNetTotal());
    }

    public String getFormattedAmountReceived() {
        return CurrencyFormatter.format(getAmountReceived());
    }

    public String getFormattedOutstandingAmount() {
        return CurrencyFormatter.format(getOutstandingAmount());
    }

    public String getFormattedFinalizedAt() {
        return finalizedAt != null ? DateTimeUtil.format(finalizedAt) : "-";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CustomerSale that)) return false;
        return Objects.equals(saleId, that.saleId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(saleId);
    }

    @Override
    public String toString() {
        return String.format("CustomerSale[%s (ID: %d), Customer: %s, Net: ₹%.2f, Status: %s]",
                invoiceNo, saleId, customerName, netTotal, status);
    }
}
