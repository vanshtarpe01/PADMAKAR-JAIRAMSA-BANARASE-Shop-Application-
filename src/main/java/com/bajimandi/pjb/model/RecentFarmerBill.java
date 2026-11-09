package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Representation of a recent finalized farmer arrival bill for the dashboard table.
 */
public class RecentFarmerBill {

    private Long billId;
    private String billNo;
    private Long farmerId;
    private String farmerName;
    private LocalDate billDate;
    private BigDecimal netPayable;
    private BigDecimal amountPaid;
    private String paymentStatus;

    public RecentFarmerBill() {
    }

    public RecentFarmerBill(Long billId, String billNo, Long farmerId, String farmerName,
                            LocalDate billDate, BigDecimal netPayable, BigDecimal amountPaid, String paymentStatus) {
        this.billId = billId;
        this.billNo = billNo;
        this.farmerId = farmerId;
        this.farmerName = farmerName;
        this.billDate = billDate;
        this.netPayable = netPayable;
        this.amountPaid = amountPaid;
        this.paymentStatus = paymentStatus;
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

    public Long getFarmerId() {
        return farmerId;
    }

    public void setFarmerId(Long farmerId) {
        this.farmerId = farmerId;
    }

    public String getFarmerName() {
        return farmerName;
    }

    public void setFarmerName(String farmerName) {
        this.farmerName = farmerName;
    }

    public LocalDate getBillDate() {
        return billDate;
    }

    public void setBillDate(LocalDate billDate) {
        this.billDate = billDate;
    }

    public String getFormattedDate() {
        return DateTimeUtil.formatDate(billDate);
    }

    public BigDecimal getNetPayable() {
        return netPayable;
    }

    public void setNetPayable(BigDecimal netPayable) {
        this.netPayable = netPayable;
    }

    public String getFormattedNetPayable() {
        return CurrencyFormatter.format(netPayable);
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
    }

    public String getFormattedAmountPaid() {
        return CurrencyFormatter.format(amountPaid);
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }
}

