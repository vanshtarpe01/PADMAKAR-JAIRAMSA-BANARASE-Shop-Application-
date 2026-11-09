package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Statement model aggregating Customer Udhari Ledger financial metrics and chronological entries.
 */
public class CustomerLedgerStatement {

    private Long customerId;
    private String customerName;
    private String customerBusiness;
    private String customerMobile;
    private String customerVillage;

    private LocalDate fromDate;
    private LocalDate toDate;

    // Financial KPI Summary Cards
    private BigDecimal openingOutstanding = BigDecimal.ZERO;
    private BigDecimal periodSalesTotal = BigDecimal.ZERO;
    private BigDecimal periodPaymentsReceivedTotal = BigDecimal.ZERO;
    private BigDecimal periodAllocatedTotal = BigDecimal.ZERO;
    private BigDecimal closingOutstandingUdhari = BigDecimal.ZERO;
    private BigDecimal totalCustomerAdvance = BigDecimal.ZERO;

    private List<CustomerLedgerEntry> entries = new ArrayList<>();

    public CustomerLedgerStatement() {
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

    public String getCustomerMobile() {
        return customerMobile;
    }

    public void setCustomerMobile(String customerMobile) {
        this.customerMobile = customerMobile;
    }

    public String getCustomerVillage() {
        return customerVillage;
    }

    public void setCustomerVillage(String customerVillage) {
        this.customerVillage = customerVillage;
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

    public BigDecimal getOpeningOutstanding() {
        return openingOutstanding != null ? openingOutstanding : BigDecimal.ZERO;
    }

    public void setOpeningOutstanding(BigDecimal openingOutstanding) {
        this.openingOutstanding = (openingOutstanding != null) ? openingOutstanding.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodSalesTotal() {
        return periodSalesTotal != null ? periodSalesTotal : BigDecimal.ZERO;
    }

    public void setPeriodSalesTotal(BigDecimal periodSalesTotal) {
        this.periodSalesTotal = (periodSalesTotal != null) ? periodSalesTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodPaymentsReceivedTotal() {
        return periodPaymentsReceivedTotal != null ? periodPaymentsReceivedTotal : BigDecimal.ZERO;
    }

    public void setPeriodPaymentsReceivedTotal(BigDecimal periodPaymentsReceivedTotal) {
        this.periodPaymentsReceivedTotal = (periodPaymentsReceivedTotal != null) ? periodPaymentsReceivedTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodAllocatedTotal() {
        return periodAllocatedTotal != null ? periodAllocatedTotal : BigDecimal.ZERO;
    }

    public void setPeriodAllocatedTotal(BigDecimal periodAllocatedTotal) {
        this.periodAllocatedTotal = (periodAllocatedTotal != null) ? periodAllocatedTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getClosingOutstandingUdhari() {
        return closingOutstandingUdhari != null ? closingOutstandingUdhari : BigDecimal.ZERO;
    }

    public void setClosingOutstandingUdhari(BigDecimal closingOutstandingUdhari) {
        this.closingOutstandingUdhari = (closingOutstandingUdhari != null) ? closingOutstandingUdhari.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getTotalCustomerAdvance() {
        return totalCustomerAdvance != null ? totalCustomerAdvance : BigDecimal.ZERO;
    }

    public void setTotalCustomerAdvance(BigDecimal totalCustomerAdvance) {
        this.totalCustomerAdvance = (totalCustomerAdvance != null) ? totalCustomerAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public List<CustomerLedgerEntry> getEntries() {
        return entries;
    }

    public void setEntries(List<CustomerLedgerEntry> entries) {
        this.entries = (entries != null) ? entries : new ArrayList<>();
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedOpeningOutstanding() {
        return CurrencyFormatter.formatRupees(getOpeningOutstanding());
    }

    public String getFormattedPeriodSalesTotal() {
        return CurrencyFormatter.formatRupees(getPeriodSalesTotal());
    }

    public String getFormattedPeriodSales() {
        return getFormattedPeriodSalesTotal();
    }

    public String getFormattedPeriodPaymentsReceivedTotal() {
        return CurrencyFormatter.formatRupees(getPeriodPaymentsReceivedTotal());
    }

    public String getFormattedPeriodPaymentsReceived() {
        return getFormattedPeriodPaymentsReceivedTotal();
    }

    public String getFormattedPeriodAllocatedTotal() {
        return CurrencyFormatter.formatRupees(getPeriodAllocatedTotal());
    }

    public String getFormattedPeriodAllocated() {
        return getFormattedPeriodAllocatedTotal();
    }

    public String getFormattedClosingOutstandingUdhari() {
        return CurrencyFormatter.formatRupees(getClosingOutstandingUdhari());
    }

    public String getFormattedClosingOutstanding() {
        return getFormattedClosingOutstandingUdhari();
    }

    public String getFormattedTotalCustomerAdvance() {
        return CurrencyFormatter.formatRupees(getTotalCustomerAdvance());
    }

    public String getFormattedDateRange() {
        if (fromDate == null && toDate == null) {
            return "All Lifetime Transactions";
        }
        if (fromDate != null && toDate != null) {
            return DateTimeUtil.formatDate(fromDate) + " to " + DateTimeUtil.formatDate(toDate);
        }
        if (fromDate != null) {
            return "From " + DateTimeUtil.formatDate(fromDate);
        }
        return "Up to " + DateTimeUtil.formatDate(toDate);
    }
}

