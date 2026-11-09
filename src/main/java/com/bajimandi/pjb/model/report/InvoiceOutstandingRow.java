package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Report row for Invoice Outstanding & Payment Status Report.
 */
public class InvoiceOutstandingRow {

    private Long saleId;
    private String invoiceNo;
    private LocalDate saleDate;
    private LocalDate dueDate;
    private Long customerId;
    private String customerName;
    private String customerBusiness;
    private BigDecimal invoiceTotal = BigDecimal.ZERO;
    private BigDecimal amountPaid = BigDecimal.ZERO;
    private BigDecimal pendingAmount = BigDecimal.ZERO;
    private String paymentStatus; // 'UNPAID', 'PARTIALLY_PAID', 'PAID'

    public InvoiceOutstandingRow() {
    }

    public InvoiceOutstandingRow(Long saleId, String invoiceNo, LocalDate saleDate, LocalDate dueDate,
                                 Long customerId, String customerName, String customerBusiness,
                                 BigDecimal invoiceTotal, BigDecimal amountPaid) {
        this.saleId = saleId;
        this.invoiceNo = invoiceNo;
        this.saleDate = saleDate;
        this.dueDate = dueDate;
        this.customerId = customerId;
        this.customerName = customerName;
        this.customerBusiness = customerBusiness;
        this.invoiceTotal = invoiceTotal != null ? invoiceTotal : BigDecimal.ZERO;
        this.amountPaid = amountPaid != null ? amountPaid : BigDecimal.ZERO;

        BigDecimal diff = this.invoiceTotal.subtract(this.amountPaid);
        this.pendingAmount = diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;

        if (this.amountPaid.compareTo(BigDecimal.ZERO) == 0) {
            this.paymentStatus = "UNPAID";
        } else if (this.pendingAmount.compareTo(BigDecimal.ZERO) == 0) {
            this.paymentStatus = "PAID";
        } else {
            this.paymentStatus = "PARTIALLY_PAID";
        }
    }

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

    public BigDecimal getInvoiceTotal() {
        return invoiceTotal;
    }

    public void setInvoiceTotal(BigDecimal invoiceTotal) {
        this.invoiceTotal = invoiceTotal;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
    }

    public BigDecimal getPendingAmount() {
        return pendingAmount;
    }

    public void setPendingAmount(BigDecimal pendingAmount) {
        this.pendingAmount = pendingAmount;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getFormattedSaleDate() {
        return DateTimeUtil.formatDate(saleDate);
    }

    public String getFormattedDueDate() {
        return DateTimeUtil.formatDate(dueDate);
    }

    public String getFormattedInvoiceTotal() {
        return CurrencyFormatter.formatRupees(invoiceTotal);
    }

    public String getFormattedAmountPaid() {
        return CurrencyFormatter.formatRupees(amountPaid);
    }

    public String getFormattedPendingAmount() {
        return CurrencyFormatter.formatRupees(pendingAmount);
    }

    public String getCustomerDisplay() {
        return customerName + (customerBusiness != null && !customerBusiness.isBlank() ? " (" + customerBusiness + ")" : "");
    }
}

