package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Domain entity representing the manual allocation of a farmer payment against a finalized bill.
 * Table: `payment_allocations`.
 */
public class PaymentAllocation {

    private Long allocationId;
    private Long paymentId;
    private Long billId;
    private BigDecimal allocatedAmount = BigDecimal.ZERO;

    // Presentation / Denormalized fields
    private String billNo;
    private LocalDate billDate;
    private BigDecimal billNetPayable = BigDecimal.ZERO;
    private BigDecimal billAlreadyAllocated = BigDecimal.ZERO;

    public PaymentAllocation() {
    }

    public PaymentAllocation(Long billId, BigDecimal allocatedAmount) {
        this.billId = billId;
        this.allocatedAmount = (allocatedAmount != null) ? allocatedAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public PaymentAllocation(Long paymentId, Long billId, BigDecimal allocatedAmount) {
        this.paymentId = paymentId;
        this.billId = billId;
        this.allocatedAmount = (allocatedAmount != null) ? allocatedAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public PaymentAllocation(Long allocationId, Long paymentId, Long billId, BigDecimal allocatedAmount) {
        this.allocationId = allocationId;
        this.paymentId = paymentId;
        this.billId = billId;
        this.allocatedAmount = (allocatedAmount != null) ? allocatedAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    // --- Accessors ---

    public Long getAllocationId() {
        return allocationId;
    }

    public void setAllocationId(Long allocationId) {
        this.allocationId = allocationId;
    }

    public Long getId() {
        return allocationId;
    }

    public void setId(Long id) {
        this.allocationId = id;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public BigDecimal getAllocatedAmount() {
        return allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO;
    }

    public void setAllocatedAmount(BigDecimal allocatedAmount) {
        this.allocatedAmount = (allocatedAmount != null) ? allocatedAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getBillNo() {
        return billNo != null ? billNo : "";
    }

    public String getBillNumber() {
        return getBillNo();
    }

    public void setBillNo(String billNo) {
        this.billNo = billNo;
    }

    public void setBillNumber(String billNumber) {
        this.billNo = billNumber;
    }

    public LocalDate getBillDate() {
        return billDate;
    }

    public void setBillDate(LocalDate billDate) {
        this.billDate = billDate;
    }

    public BigDecimal getBillNetPayable() {
        return billNetPayable != null ? billNetPayable : BigDecimal.ZERO;
    }

    public void setBillNetPayable(BigDecimal billNetPayable) {
        this.billNetPayable = (billNetPayable != null) ? billNetPayable.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getBillAlreadyAllocated() {
        return billAlreadyAllocated != null ? billAlreadyAllocated : BigDecimal.ZERO;
    }

    public void setBillAlreadyAllocated(BigDecimal billAlreadyAllocated) {
        this.billAlreadyAllocated = (billAlreadyAllocated != null) ? billAlreadyAllocated.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    // --- Formatted Presentation ---

    public String getFormattedAllocatedAmount() {
        return CurrencyFormatter.format(getAllocatedAmount());
    }

    public String getFormattedBillNetPayable() {
        return CurrencyFormatter.format(getBillNetPayable());
    }

    public String getFormattedBillDate() {
        return DateTimeUtil.formatDate(getBillDate());
    }
}
