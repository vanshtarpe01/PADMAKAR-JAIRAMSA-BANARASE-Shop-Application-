package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Report model encapsulating complete Business Trade Activity Summary.
 */
public class BusinessSummaryReport {

    private LocalDate fromDate;
    private LocalDate toDate;

    private int totalFarmerBills = 0;
    private BigDecimal totalFarmerSales = BigDecimal.ZERO;

    private int totalCustomerSalesCount = 0;
    private BigDecimal totalCustomerSales = BigDecimal.ZERO;

    private int totalFarmerPaymentsCount = 0;
    private BigDecimal totalFarmerPayments = BigDecimal.ZERO;

    private int totalCustomerReceiptsCount = 0;
    private BigDecimal totalCustomerCollections = BigDecimal.ZERO;

    private BigDecimal totalMandiExpenses = BigDecimal.ZERO;

    private List<DailyBusinessSummaryRow> dailyRows = new ArrayList<>();
    private List<MonthlyBusinessSummaryRow> monthlyRows = new ArrayList<>();

    public BusinessSummaryReport() {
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

    public int getTotalFarmerBills() {
        return totalFarmerBills;
    }

    public void setTotalFarmerBills(int totalFarmerBills) {
        this.totalFarmerBills = totalFarmerBills;
    }

    public BigDecimal getTotalFarmerSales() {
        return totalFarmerSales;
    }

    public void setTotalFarmerSales(BigDecimal totalFarmerSales) {
        this.totalFarmerSales = totalFarmerSales;
    }

    public int getTotalCustomerSalesCount() {
        return totalCustomerSalesCount;
    }

    public void setTotalCustomerSalesCount(int totalCustomerSalesCount) {
        this.totalCustomerSalesCount = totalCustomerSalesCount;
    }

    public BigDecimal getTotalCustomerSales() {
        return totalCustomerSales;
    }

    public void setTotalCustomerSales(BigDecimal totalCustomerSales) {
        this.totalCustomerSales = totalCustomerSales;
    }

    public int getTotalFarmerPaymentsCount() {
        return totalFarmerPaymentsCount;
    }

    public void setTotalFarmerPaymentsCount(int totalFarmerPaymentsCount) {
        this.totalFarmerPaymentsCount = totalFarmerPaymentsCount;
    }

    public BigDecimal getTotalFarmerPayments() {
        return totalFarmerPayments;
    }

    public void setTotalFarmerPayments(BigDecimal totalFarmerPayments) {
        this.totalFarmerPayments = totalFarmerPayments;
    }

    public int getTotalCustomerReceiptsCount() {
        return totalCustomerReceiptsCount;
    }

    public void setTotalCustomerReceiptsCount(int totalCustomerReceiptsCount) {
        this.totalCustomerReceiptsCount = totalCustomerReceiptsCount;
    }

    public BigDecimal getTotalCustomerCollections() {
        return totalCustomerCollections;
    }

    public void setTotalCustomerCollections(BigDecimal totalCustomerCollections) {
        this.totalCustomerCollections = totalCustomerCollections;
    }

    public BigDecimal getTotalMandiExpenses() {
        return totalMandiExpenses;
    }

    public void setTotalMandiExpenses(BigDecimal totalMandiExpenses) {
        this.totalMandiExpenses = totalMandiExpenses;
    }

    public List<DailyBusinessSummaryRow> getDailyRows() {
        return dailyRows;
    }

    public void setDailyRows(List<DailyBusinessSummaryRow> dailyRows) {
        this.dailyRows = (dailyRows != null) ? dailyRows : new ArrayList<>();
    }

    public List<MonthlyBusinessSummaryRow> getMonthlyRows() {
        return monthlyRows;
    }

    public void setMonthlyRows(List<MonthlyBusinessSummaryRow> monthlyRows) {
        this.monthlyRows = (monthlyRows != null) ? monthlyRows : new ArrayList<>();
    }

    public String getFormattedDateRange() {
        if (fromDate == null && toDate == null) return "All Lifetime Transactions";
        if (fromDate != null && toDate != null) return DateTimeUtil.formatDate(fromDate) + " to " + DateTimeUtil.formatDate(toDate);
        if (fromDate != null) return "From " + DateTimeUtil.formatDate(fromDate);
        return "Up to " + DateTimeUtil.formatDate(toDate);
    }

    public String getFormattedFarmerSales() {
        return CurrencyFormatter.formatRupees(totalFarmerSales);
    }

    public String getFormattedCustomerSales() {
        return CurrencyFormatter.formatRupees(totalCustomerSales);
    }

    public String getFormattedFarmerPayments() {
        return CurrencyFormatter.formatRupees(totalFarmerPayments);
    }

    public String getFormattedCustomerCollections() {
        return CurrencyFormatter.formatRupees(totalCustomerCollections);
    }

    public String getFormattedMandiExpenses() {
        return CurrencyFormatter.formatRupees(totalMandiExpenses);
    }
}

