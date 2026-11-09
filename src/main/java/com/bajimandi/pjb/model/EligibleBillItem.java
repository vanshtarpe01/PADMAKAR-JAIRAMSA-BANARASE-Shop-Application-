package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Model representing an eligible finalized farmer bill available for payment allocation.
 */
public class EligibleBillItem {

    private Long billId;
    private String billNo;
    private LocalDate billDate;
    private BigDecimal netPayable = BigDecimal.ZERO;
    private BigDecimal alreadyAllocated = BigDecimal.ZERO;
    private BigDecimal remainingOutstanding = BigDecimal.ZERO;
    private BigDecimal amountToAllocate = BigDecimal.ZERO;

    public EligibleBillItem() {
    }

    public EligibleBillItem(Long billId, String billNo, LocalDate billDate, BigDecimal netPayable, BigDecimal alreadyAllocated) {
        this.billId = billId;
        this.billNo = billNo;
        this.billDate = billDate;
        this.netPayable = (netPayable != null) ? netPayable.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.alreadyAllocated = (alreadyAllocated != null) ? alreadyAllocated.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.remainingOutstanding = this.netPayable.subtract(this.alreadyAllocated).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        this.amountToAllocate = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public String getBillNo() {
        return billNo;
    }

    public void setBillNo(String billNo) {
        this.billNo = billNo;
    }

    public LocalDate getBillDate() {
        return billDate;
    }

    public void setBillDate(LocalDate billDate) {
        this.billDate = billDate;
    }

    public BigDecimal getNetPayable() {
        return netPayable != null ? netPayable : BigDecimal.ZERO;
    }

    public void setNetPayable(BigDecimal netPayable) {
        this.netPayable = (netPayable != null) ? netPayable.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        updateRemaining();
    }

    public BigDecimal getAlreadyAllocated() {
        return alreadyAllocated != null ? alreadyAllocated : BigDecimal.ZERO;
    }

    public void setAlreadyAllocated(BigDecimal alreadyAllocated) {
        this.alreadyAllocated = (alreadyAllocated != null) ? alreadyAllocated.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        updateRemaining();
    }

    public BigDecimal getRemainingOutstanding() {
        return remainingOutstanding != null ? remainingOutstanding : BigDecimal.ZERO;
    }

    public void setRemainingOutstanding(BigDecimal remainingOutstanding) {
        this.remainingOutstanding = remainingOutstanding;
    }

    public BigDecimal getAmountToAllocate() {
        return amountToAllocate != null ? amountToAllocate : BigDecimal.ZERO;
    }

    public void setAmountToAllocate(BigDecimal amountToAllocate) {
        this.amountToAllocate = (amountToAllocate != null) ? amountToAllocate.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    private void updateRemaining() {
        this.remainingOutstanding = getNetPayable().subtract(getAlreadyAllocated()).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isPartiallyPaid() {
        return alreadyAllocated != null && alreadyAllocated.compareTo(BigDecimal.ZERO) > 0 &&
                getRemainingOutstanding().compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isFullyPaid() {
        return getRemainingOutstanding().compareTo(BigDecimal.ZERO) <= 0;
    }

    // --- Formatted Presentation ---

    public String getFormattedBillDate() {
        return DateTimeUtil.formatDate(getBillDate());
    }

    public String getFormattedNetPayable() {
        return CurrencyFormatter.format(getNetPayable());
    }

    public String getFormattedAlreadyAllocated() {
        return CurrencyFormatter.format(getAlreadyAllocated());
    }

    public String getFormattedRemainingOutstanding() {
        return CurrencyFormatter.format(getRemainingOutstanding());
    }

    public String getFormattedAmountToAllocate() {
        return CurrencyFormatter.format(getAmountToAllocate());
    }
}

