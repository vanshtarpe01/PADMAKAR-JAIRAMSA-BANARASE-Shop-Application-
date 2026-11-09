package com.bajimandi.pjb.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Encapsulates all aggregated financial KPI indicators for the accounting dashboard.
 * Distinguishes lifetime balances (payable/receivable) from date-filtered period metrics.
 */
public class DashboardSummary {

    // --- Lifetime Cumulative Balances ---
    private BigDecimal totalFarmerPayable = BigDecimal.ZERO;
    private BigDecimal totalCustomerReceivable = BigDecimal.ZERO;
    private BigDecimal totalFarmerAdvances = BigDecimal.ZERO;
    private BigDecimal totalCustomerAdvances = BigDecimal.ZERO;

    // --- Period Date-Filtered Metrics ---
    private BigDecimal periodFarmerSales = BigDecimal.ZERO;
    private BigDecimal periodCustomerSales = BigDecimal.ZERO;
    private BigDecimal periodExpenses = BigDecimal.ZERO;
    private BigDecimal periodCustomerCollections = BigDecimal.ZERO;
    private BigDecimal periodFarmerPayments = BigDecimal.ZERO;

    // --- Master Record Counts ---
    private int activeFarmersCount = 0;
    private int activeCustomersCount = 0;

    // --- Filter Metadata ---
    private DateFilterOption filterOption = DateFilterOption.TODAY;
    private LocalDate startDate = LocalDate.now();
    private LocalDate endDate = LocalDate.now();

    public DashboardSummary() {
    }

    public BigDecimal getTotalFarmerPayable() {
        return totalFarmerPayable;
    }

    public void setTotalFarmerPayable(BigDecimal totalFarmerPayable) {
        this.totalFarmerPayable = (totalFarmerPayable != null) ? totalFarmerPayable : BigDecimal.ZERO;
    }

    public BigDecimal getTotalCustomerReceivable() {
        return totalCustomerReceivable;
    }

    public void setTotalCustomerReceivable(BigDecimal totalCustomerReceivable) {
        this.totalCustomerReceivable = (totalCustomerReceivable != null) ? totalCustomerReceivable : BigDecimal.ZERO;
    }

    public BigDecimal getTotalFarmerAdvances() {
        return totalFarmerAdvances;
    }

    public void setTotalFarmerAdvances(BigDecimal totalFarmerAdvances) {
        this.totalFarmerAdvances = (totalFarmerAdvances != null) ? totalFarmerAdvances : BigDecimal.ZERO;
    }

    public BigDecimal getTotalCustomerAdvances() {
        return totalCustomerAdvances;
    }

    public void setTotalCustomerAdvances(BigDecimal totalCustomerAdvances) {
        this.totalCustomerAdvances = (totalCustomerAdvances != null) ? totalCustomerAdvances : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodFarmerSales() {
        return periodFarmerSales;
    }

    public void setPeriodFarmerSales(BigDecimal periodFarmerSales) {
        this.periodFarmerSales = (periodFarmerSales != null) ? periodFarmerSales : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodCustomerSales() {
        return periodCustomerSales;
    }

    public void setPeriodCustomerSales(BigDecimal periodCustomerSales) {
        this.periodCustomerSales = (periodCustomerSales != null) ? periodCustomerSales : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodExpenses() {
        return periodExpenses;
    }

    public void setPeriodExpenses(BigDecimal periodExpenses) {
        this.periodExpenses = (periodExpenses != null) ? periodExpenses : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodCustomerCollections() {
        return periodCustomerCollections;
    }

    public void setPeriodCustomerCollections(BigDecimal periodCustomerCollections) {
        this.periodCustomerCollections = (periodCustomerCollections != null) ? periodCustomerCollections : BigDecimal.ZERO;
    }

    public BigDecimal getPeriodFarmerPayments() {
        return periodFarmerPayments;
    }

    public void setPeriodFarmerPayments(BigDecimal periodFarmerPayments) {
        this.periodFarmerPayments = (periodFarmerPayments != null) ? periodFarmerPayments : BigDecimal.ZERO;
    }

    public int getActiveFarmersCount() {
        return activeFarmersCount;
    }

    public void setActiveFarmersCount(int activeFarmersCount) {
        this.activeFarmersCount = activeFarmersCount;
    }

    public int getActiveCustomersCount() {
        return activeCustomersCount;
    }

    public void setActiveCustomersCount(int activeCustomersCount) {
        this.activeCustomersCount = activeCustomersCount;
    }

    public DateFilterOption getFilterOption() {
        return filterOption;
    }

    public void setFilterOption(DateFilterOption filterOption) {
        this.filterOption = filterOption;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    @Override
    public String toString() {
        return "DashboardSummary{" +
                "farmerPayable=" + totalFarmerPayable +
                ", customerReceivable=" + totalCustomerReceivable +
                ", periodFarmerSales=" + periodFarmerSales +
                ", periodCustomerSales=" + periodCustomerSales +
                ", periodExpenses=" + periodExpenses +
                ", periodCollections=" + periodCustomerCollections +
                ", periodFarmerPayments=" + periodFarmerPayments +
                '}';
    }
}

