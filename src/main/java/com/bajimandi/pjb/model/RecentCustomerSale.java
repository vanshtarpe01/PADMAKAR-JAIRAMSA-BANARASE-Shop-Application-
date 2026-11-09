package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Representation of a recent finalized customer sales invoice for the dashboard table.
 */
public class RecentCustomerSale {

    private Long saleId;
    private String invoiceNo;
    private Long customerId;
    private String customerName;
    private LocalDate saleDate;
    private LocalDate dueDate;
    private BigDecimal netTotal;
    private BigDecimal amountReceived;
    private String paymentStatus;

    public RecentCustomerSale() {
    }

    public RecentCustomerSale(Long saleId, String invoiceNo, Long customerId, String customerName,
                              LocalDate saleDate, LocalDate dueDate, BigDecimal netTotal,
                              BigDecimal amountReceived, String paymentStatus) {
        this.saleId = saleId;
        this.invoiceNo = invoiceNo;
        this.customerId = customerId;
        this.customerName = customerName;
        this.saleDate = saleDate;
        this.dueDate = dueDate;
        this.netTotal = netTotal;
        this.amountReceived = amountReceived;
        this.paymentStatus = paymentStatus;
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

    public LocalDate getSaleDate() {
        return saleDate;
    }

    public void setSaleDate(LocalDate saleDate) {
        this.saleDate = saleDate;
    }

    public String getFormattedSaleDate() {
        return DateTimeUtil.formatDate(saleDate);
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getFormattedDueDate() {
        return dueDate != null ? DateTimeUtil.formatDate(dueDate) : "-";
    }

    public boolean isOverdue() {
        if (dueDate == null || "PAID".equalsIgnoreCase(paymentStatus)) {
            return false;
        }
        return LocalDate.now().isAfter(dueDate);
    }

    public BigDecimal getNetTotal() {
        return netTotal;
    }

    public void setNetTotal(BigDecimal netTotal) {
        this.netTotal = netTotal;
    }

    public String getFormattedNetTotal() {
        return CurrencyFormatter.format(netTotal);
    }

    public BigDecimal getAmountReceived() {
        return amountReceived;
    }

    public void setAmountReceived(BigDecimal amountReceived) {
        this.amountReceived = amountReceived;
    }

    public String getFormattedAmountReceived() {
        return CurrencyFormatter.format(amountReceived);
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }
}

