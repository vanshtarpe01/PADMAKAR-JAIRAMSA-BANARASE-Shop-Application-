package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Domain entity representing an allocation of a customer payment to a finalized sale invoice.
 * Table: `customer_payment_allocations`.
 */
public class CustomerPaymentAllocation {

    private Long allocationId;
    private Long paymentId;
    private Long saleId;
    private BigDecimal allocatedAmount = BigDecimal.ZERO;

    // Joined / Presentation fields
    private String invoiceNo;
    private LocalDate saleDate;
    private BigDecimal invoiceNetTotal = BigDecimal.ZERO;
    private BigDecimal invoiceAlreadyAllocated = BigDecimal.ZERO;

    public CustomerPaymentAllocation() {
    }

    public CustomerPaymentAllocation(Long saleId, BigDecimal allocatedAmount) {
        this(null, saleId, allocatedAmount);
    }

    public CustomerPaymentAllocation(Long paymentId, Long saleId, BigDecimal allocatedAmount) {
        this.paymentId = paymentId;
        this.saleId = saleId;
        this.allocatedAmount = (allocatedAmount != null) ? allocatedAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public Long getAllocationId() {
        return allocationId;
    }

    public void setAllocationId(Long allocationId) {
        this.allocationId = allocationId;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public Long getReceiptId() {
        return paymentId;
    }

    public void setReceiptId(Long receiptId) {
        this.paymentId = receiptId;
    }

    public Long getSaleId() {
        return saleId;
    }

    public void setSaleId(Long saleId) {
        this.saleId = saleId;
    }

    public BigDecimal getAllocatedAmount() {
        return allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO;
    }

    public void setAllocatedAmount(BigDecimal allocatedAmount) {
        this.allocatedAmount = (allocatedAmount != null) ? allocatedAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getInvoiceNo() {
        return invoiceNo;
    }

    public void setInvoiceNo(String invoiceNo) {
        this.invoiceNo = invoiceNo;
    }

    public LocalDate getSaleDate() {
        return saleDate;
    }

    public void setSaleDate(LocalDate saleDate) {
        this.saleDate = saleDate;
    }

    public BigDecimal getInvoiceNetTotal() {
        return invoiceNetTotal != null ? invoiceNetTotal : BigDecimal.ZERO;
    }

    public void setInvoiceNetTotal(BigDecimal invoiceNetTotal) {
        this.invoiceNetTotal = (invoiceNetTotal != null) ? invoiceNetTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getInvoiceAlreadyAllocated() {
        return invoiceAlreadyAllocated != null ? invoiceAlreadyAllocated : BigDecimal.ZERO;
    }

    public void setInvoiceAlreadyAllocated(BigDecimal invoiceAlreadyAllocated) {
        this.invoiceAlreadyAllocated = (invoiceAlreadyAllocated != null) ? invoiceAlreadyAllocated.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getRemainingBalance() {
        BigDecimal total = getInvoiceNetTotal();
        BigDecimal prev = getInvoiceAlreadyAllocated();
        BigDecimal diff = total.subtract(prev);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public String getFormattedAllocatedAmount() {
        return CurrencyFormatter.formatRupees(getAllocatedAmount());
    }

    public String getFormattedInvoiceNetTotal() {
        return CurrencyFormatter.formatRupees(getInvoiceNetTotal());
    }

    public String getFormattedSaleDate() {
        return DateTimeUtil.formatDate(saleDate);
    }

    public String getFormattedRemainingBalance() {
        return CurrencyFormatter.formatRupees(getRemainingBalance());
    }

    @Override
    public String toString() {
        return "CustomerPaymentAllocation{" +
                "allocationId=" + allocationId +
                ", paymentId=" + paymentId +
                ", saleId=" + saleId +
                ", allocatedAmount=" + allocatedAmount +
                ", invoiceNo='" + invoiceNo + '\'' +
                '}';
    }
}

