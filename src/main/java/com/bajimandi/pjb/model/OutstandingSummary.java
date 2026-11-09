package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;

/**
 * Model representing outstanding debt or advances for top farmers or customers.
 */
public class OutstandingSummary {

    private Long id;
    private String name;
    private String village;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal settledAmount = BigDecimal.ZERO;
    private BigDecimal outstandingBalance = BigDecimal.ZERO;
    private BigDecimal advanceBalance = BigDecimal.ZERO;
    private String type; // "FARMER" or "CUSTOMER"

    public OutstandingSummary() {
    }

    public OutstandingSummary(Long id, String name, String village, BigDecimal totalAmount,
                              BigDecimal settledAmount, BigDecimal outstandingBalance,
                              BigDecimal advanceBalance, String type) {
        this.id = id;
        this.name = name;
        this.village = village;
        this.totalAmount = (totalAmount != null) ? totalAmount : BigDecimal.ZERO;
        this.settledAmount = (settledAmount != null) ? settledAmount : BigDecimal.ZERO;
        this.outstandingBalance = (outstandingBalance != null) ? outstandingBalance : BigDecimal.ZERO;
        this.advanceBalance = (advanceBalance != null) ? advanceBalance : BigDecimal.ZERO;
        this.type = type;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getFormattedTotalAmount() {
        return CurrencyFormatter.format(totalAmount);
    }

    public BigDecimal getSettledAmount() {
        return settledAmount;
    }

    public void setSettledAmount(BigDecimal settledAmount) {
        this.settledAmount = settledAmount;
    }

    public String getFormattedSettledAmount() {
        return CurrencyFormatter.format(settledAmount);
    }

    public BigDecimal getOutstandingBalance() {
        return outstandingBalance;
    }

    public void setOutstandingBalance(BigDecimal outstandingBalance) {
        this.outstandingBalance = outstandingBalance;
    }

    public String getFormattedOutstandingBalance() {
        return CurrencyFormatter.format(outstandingBalance);
    }

    public BigDecimal getAdvanceBalance() {
        return advanceBalance;
    }

    public void setAdvanceBalance(BigDecimal advanceBalance) {
        this.advanceBalance = advanceBalance;
    }

    public String getFormattedAdvanceBalance() {
        return CurrencyFormatter.format(advanceBalance);
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }
}

