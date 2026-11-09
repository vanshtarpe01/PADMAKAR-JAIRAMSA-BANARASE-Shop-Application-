package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Model representing an eligible finalized customer sale invoice available for manual payment allocation.
 */
public class EligibleSaleInvoiceItem {

    private Long saleId;
    private String invoiceNo;
    private LocalDate saleDate;
    private BigDecimal netTotal = BigDecimal.ZERO;
    private BigDecimal previouslyPaid = BigDecimal.ZERO;
    private BigDecimal pendingAmount = BigDecimal.ZERO;
    private BigDecimal amountToAllocate = BigDecimal.ZERO;

    public EligibleSaleInvoiceItem() {
    }

    public EligibleSaleInvoiceItem(Long saleId, String invoiceNo, LocalDate saleDate, BigDecimal netTotal, BigDecimal previouslyPaid) {
        this.saleId = saleId;
        this.invoiceNo = invoiceNo;
        this.saleDate = saleDate;
        this.netTotal = (netTotal != null) ? netTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.previouslyPaid = (previouslyPaid != null) ? previouslyPaid.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.pendingAmount = this.netTotal.subtract(this.previouslyPaid).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        this.amountToAllocate = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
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

    public BigDecimal getNetTotal() {
        return netTotal != null ? netTotal : BigDecimal.ZERO;
    }

    public void setNetTotal(BigDecimal netTotal) {
        this.netTotal = (netTotal != null) ? netTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        recalculatePending();
    }

    public BigDecimal getPreviouslyPaid() {
        return previouslyPaid != null ? previouslyPaid : BigDecimal.ZERO;
    }

    public void setPreviouslyPaid(BigDecimal previouslyPaid) {
        this.previouslyPaid = (previouslyPaid != null) ? previouslyPaid.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        recalculatePending();
    }

    public BigDecimal getPendingAmount() {
        return pendingAmount != null ? pendingAmount : BigDecimal.ZERO;
    }

    public void setPendingAmount(BigDecimal pendingAmount) {
        this.pendingAmount = (pendingAmount != null) ? pendingAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getAmountToAllocate() {
        return amountToAllocate != null ? amountToAllocate : BigDecimal.ZERO;
    }

    public void setAmountToAllocate(BigDecimal amountToAllocate) {
        this.amountToAllocate = (amountToAllocate != null) ? amountToAllocate.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public void recalculatePending() {
        BigDecimal diff = getNetTotal().subtract(getPreviouslyPaid());
        this.pendingAmount = diff.compareTo(BigDecimal.ZERO) > 0 ? diff.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isPartiallyPaid() {
        return previouslyPaid != null && previouslyPaid.compareTo(BigDecimal.ZERO) > 0 && pendingAmount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isFullyPaid() {
        return pendingAmount != null && pendingAmount.compareTo(BigDecimal.ZERO) == 0;
    }

    // --- Presentation Formatting ---

    public String getFormattedSaleDate() {
        return DateTimeUtil.formatDate(saleDate);
    }

    public String getFormattedNetTotal() {
        return CurrencyFormatter.formatRupees(getNetTotal());
    }

    public String getFormattedPreviouslyPaid() {
        return CurrencyFormatter.formatRupees(getPreviouslyPaid());
    }

    public String getFormattedPendingAmount() {
        return CurrencyFormatter.formatRupees(getPendingAmount());
    }

    public String getFormattedAmountToAllocate() {
        return CurrencyFormatter.formatRupees(getAmountToAllocate());
    }

    @Override
    public String toString() {
        return "EligibleSaleInvoiceItem{" +
                "saleId=" + saleId +
                ", invoiceNo='" + invoiceNo + '\'' +
                ", saleDate=" + saleDate +
                ", netTotal=" + netTotal +
                ", previouslyPaid=" + previouslyPaid +
                ", pendingAmount=" + pendingAmount +
                ", amountToAllocate=" + amountToAllocate +
                '}';
    }
}

