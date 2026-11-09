package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Report model for Internal Customer Payment Collections.
 * Strictly internal tracking for the dalal. Not a customer receipt.
 */
public class CustomerCollectionRow {

    private Long receiptId;
    private String paymentNumber;
    private LocalDate paymentDate;
    private Long customerId;
    private String customerName;
    private String customerBusiness;
    private String paymentMode;
    private String referenceNumber;
    private BigDecimal amountReceived = BigDecimal.ZERO;
    private BigDecimal allocatedAmount = BigDecimal.ZERO;
    private BigDecimal unallocatedAdvance = BigDecimal.ZERO;
    private String status;
    private String notes;

    public CustomerCollectionRow() {
    }

    public CustomerCollectionRow(Long receiptId, String paymentNumber, LocalDate paymentDate,
                                 Long customerId, String customerName, String customerBusiness,
                                 String paymentMode, String referenceNumber, BigDecimal amountReceived,
                                 BigDecimal allocatedAmount, String status, String notes) {
        this.receiptId = receiptId;
        this.paymentNumber = (paymentNumber != null && !paymentNumber.isBlank()) ? paymentNumber : String.format("CPAY-%05d", receiptId);
        this.paymentDate = paymentDate;
        this.customerId = customerId;
        this.customerName = customerName;
        this.customerBusiness = customerBusiness;
        this.paymentMode = paymentMode;
        this.referenceNumber = referenceNumber;
        this.amountReceived = amountReceived != null ? amountReceived : BigDecimal.ZERO;
        this.allocatedAmount = allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO;
        BigDecimal diff = this.amountReceived.subtract(this.allocatedAmount);
        this.unallocatedAdvance = diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
        this.status = status;
        this.notes = notes;
    }

    public Long getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(Long receiptId) {
        this.receiptId = receiptId;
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

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerBusiness() {
        return customerBusiness;
    }

    public void setCustomerBusiness(String customerBusiness) {
        this.customerBusiness = customerBusiness;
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

    public BigDecimal getAmountReceived() {
        return amountReceived;
    }

    public void setAmountReceived(BigDecimal amountReceived) {
        this.amountReceived = amountReceived;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public String getFormattedAmountReceived() {
        return CurrencyFormatter.formatRupees(amountReceived);
    }

    public String getFormattedAllocatedAmount() {
        return CurrencyFormatter.formatRupees(allocatedAmount);
    }

    public String getFormattedUnallocatedAdvance() {
        return CurrencyFormatter.formatRupees(unallocatedAdvance);
    }

    public String getCustomerDisplay() {
        return customerName + (customerBusiness != null && !customerBusiness.isBlank() ? " (" + customerBusiness + ")" : "");
    }
}

