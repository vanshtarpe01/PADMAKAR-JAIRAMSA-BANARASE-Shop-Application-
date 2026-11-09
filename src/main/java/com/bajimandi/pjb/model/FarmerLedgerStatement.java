package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Value object encapsulating the complete financial statement and ledger summary
 * for a farmer over a specified period.
 */
public class FarmerLedgerStatement {

    private Long farmerId;
    private String farmerName;
    private String farmerVillage;
    private String farmerMobile;

    private LocalDate fromDate;
    private LocalDate toDate;

    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal periodBillsTotal = BigDecimal.ZERO;
    private BigDecimal periodAllocatedTotal = BigDecimal.ZERO;
    private BigDecimal closingOutstandingPayable = BigDecimal.ZERO;
    private BigDecimal totalFarmerAdvance = BigDecimal.ZERO;

    private List<FarmerLedgerEntry> entries = new ArrayList<>();

    public FarmerLedgerStatement() {
    }

    public Long getFarmerId() {
        return farmerId;
    }

    public void setFarmerId(Long farmerId) {
        this.farmerId = farmerId;
    }

    public String getFarmerName() {
        return farmerName != null ? farmerName : "";
    }

    public void setFarmerName(String farmerName) {
        this.farmerName = farmerName;
    }

    public String getFarmerVillage() {
        return farmerVillage;
    }

    public void setFarmerVillage(String farmerVillage) {
        this.farmerVillage = farmerVillage;
    }

    public String getFarmerMobile() {
        return farmerMobile;
    }

    public void setFarmerMobile(String farmerMobile) {
        this.farmerMobile = farmerMobile;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public void setFromDate(LocalDate fromDate) {
        this.fromDate = fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public void setToDate(LocalDate toDate) {
        this.toDate = toDate;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance != null ? openingBalance : BigDecimal.ZERO;
    }

    public void setOpeningBalance(BigDecimal openingBalance) {
        this.openingBalance = (openingBalance != null) ? openingBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodBillsTotal() {
        return periodBillsTotal != null ? periodBillsTotal : BigDecimal.ZERO;
    }

    public void setPeriodBillsTotal(BigDecimal periodBillsTotal) {
        this.periodBillsTotal = (periodBillsTotal != null) ? periodBillsTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public void setPeriodBills(BigDecimal periodBills) {
        setPeriodBillsTotal(periodBills);
    }

    public BigDecimal getPeriodBills() {
        return getPeriodBillsTotal();
    }

    public BigDecimal getPeriodAllocatedTotal() {
        return periodAllocatedTotal != null ? periodAllocatedTotal : BigDecimal.ZERO;
    }

    public void setPeriodAllocatedTotal(BigDecimal periodAllocatedTotal) {
        this.periodAllocatedTotal = (periodAllocatedTotal != null) ? periodAllocatedTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public void setPeriodPayments(BigDecimal periodPayments) {
        setPeriodAllocatedTotal(periodPayments);
    }

    public BigDecimal getPeriodPayments() {
        return getPeriodAllocatedTotal();
    }

    public BigDecimal getClosingOutstandingPayable() {
        return closingOutstandingPayable != null ? closingOutstandingPayable : BigDecimal.ZERO;
    }

    public void setClosingOutstandingPayable(BigDecimal closingOutstandingPayable) {
        this.closingOutstandingPayable = (closingOutstandingPayable != null) ? closingOutstandingPayable.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public void setClosingBalance(BigDecimal closingBalance) {
        setClosingOutstandingPayable(closingBalance);
    }

    public BigDecimal getClosingBalance() {
        return getClosingOutstandingPayable();
    }

    public BigDecimal getTotalFarmerAdvance() {
        return totalFarmerAdvance != null ? totalFarmerAdvance : BigDecimal.ZERO;
    }

    public void setTotalFarmerAdvance(BigDecimal totalFarmerAdvance) {
        this.totalFarmerAdvance = (totalFarmerAdvance != null) ? totalFarmerAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public void setFarmerAdvance(BigDecimal farmerAdvance) {
        setTotalFarmerAdvance(farmerAdvance);
    }

    public BigDecimal getFarmerAdvance() {
        return getTotalFarmerAdvance();
    }

    public List<FarmerLedgerEntry> getEntries() {
        return entries != null ? entries : List.of();
    }

    public void setEntries(List<FarmerLedgerEntry> entries) {
        this.entries = (entries != null) ? entries : new ArrayList<>();
    }

    // --- Formatted Presentation ---

    public String getFormattedOpeningBalance() {
        return CurrencyFormatter.format(getOpeningBalance());
    }

    public String getFormattedPeriodBillsTotal() {
        return CurrencyFormatter.format(getPeriodBillsTotal());
    }

    public String getFormattedPeriodBills() {
        return getFormattedPeriodBillsTotal();
    }

    public String getFormattedPeriodAllocatedTotal() {
        return CurrencyFormatter.format(getPeriodAllocatedTotal());
    }

    public String getFormattedPeriodPayments() {
        return getFormattedPeriodAllocatedTotal();
    }

    public String getFormattedClosingOutstandingPayable() {
        return CurrencyFormatter.format(getClosingOutstandingPayable());
    }

    public String getFormattedClosingBalance() {
        return getFormattedClosingOutstandingPayable();
    }

    public String getFormattedTotalFarmerAdvance() {
        return CurrencyFormatter.format(getTotalFarmerAdvance());
    }

    public String getFormattedFarmerAdvance() {
        return getFormattedTotalFarmerAdvance();
    }

    public String getFormattedPeriodRange() {
        if (fromDate == null && toDate == null) {
            return "All Time (संपूर्ण इतिहास)";
        }
        String from = fromDate != null ? DateTimeUtil.formatDate(fromDate) : "Beginning";
        String to = toDate != null ? DateTimeUtil.formatDate(toDate) : "Today";
        return from + " to " + to;
    }
}
