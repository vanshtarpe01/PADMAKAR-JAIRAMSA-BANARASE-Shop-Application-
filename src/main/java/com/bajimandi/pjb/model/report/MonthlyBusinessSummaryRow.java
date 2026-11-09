package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Report model for monthly business trade activity summary.
 */
public class MonthlyBusinessSummaryRow {

    private String yearMonth; // "YYYY-MM"
    private String monthName; // e.g. "November 2026"
    private int farmerBillsCount = 0;
    private BigDecimal farmerSalesTotal = BigDecimal.ZERO;
    private int customerSalesCount = 0;
    private BigDecimal customerSalesTotal = BigDecimal.ZERO;
    private BigDecimal farmerPaymentsTotal = BigDecimal.ZERO;
    private BigDecimal customerCollectionsTotal = BigDecimal.ZERO;
    private BigDecimal mandiExpensesTotal = BigDecimal.ZERO;

    public MonthlyBusinessSummaryRow() {
    }

    public MonthlyBusinessSummaryRow(String yearMonth, int farmerBillsCount, BigDecimal farmerSalesTotal,
                                     int customerSalesCount, BigDecimal customerSalesTotal,
                                     BigDecimal farmerPaymentsTotal, BigDecimal customerCollectionsTotal,
                                     BigDecimal mandiExpensesTotal) {
        this.yearMonth = yearMonth;
        try {
            YearMonth ym = YearMonth.parse(yearMonth);
            this.monthName = ym.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
        } catch (Exception e) {
            this.monthName = yearMonth;
        }
        this.farmerBillsCount = farmerBillsCount;
        this.farmerSalesTotal = farmerSalesTotal != null ? farmerSalesTotal : BigDecimal.ZERO;
        this.customerSalesCount = customerSalesCount;
        this.customerSalesTotal = customerSalesTotal != null ? customerSalesTotal : BigDecimal.ZERO;
        this.farmerPaymentsTotal = farmerPaymentsTotal != null ? farmerPaymentsTotal : BigDecimal.ZERO;
        this.customerCollectionsTotal = customerCollectionsTotal != null ? customerCollectionsTotal : BigDecimal.ZERO;
        this.mandiExpensesTotal = mandiExpensesTotal != null ? mandiExpensesTotal : BigDecimal.ZERO;
    }

    public String getYearMonth() {
        return yearMonth;
    }

    public void setYearMonth(String yearMonth) {
        this.yearMonth = yearMonth;
    }

    public String getMonthName() {
        return monthName;
    }

    public void setMonthName(String monthName) {
        this.monthName = monthName;
    }

    public int getFarmerBillsCount() {
        return farmerBillsCount;
    }

    public void setFarmerBillsCount(int farmerBillsCount) {
        this.farmerBillsCount = farmerBillsCount;
    }

    public BigDecimal getFarmerSalesTotal() {
        return farmerSalesTotal;
    }

    public void setFarmerSalesTotal(BigDecimal farmerSalesTotal) {
        this.farmerSalesTotal = farmerSalesTotal;
    }

    public int getCustomerSalesCount() {
        return customerSalesCount;
    }

    public void setCustomerSalesCount(int customerSalesCount) {
        this.customerSalesCount = customerSalesCount;
    }

    public BigDecimal getCustomerSalesTotal() {
        return customerSalesTotal;
    }

    public void setCustomerSalesTotal(BigDecimal customerSalesTotal) {
        this.customerSalesTotal = customerSalesTotal;
    }

    public BigDecimal getFarmerPaymentsTotal() {
        return farmerPaymentsTotal;
    }

    public void setFarmerPaymentsTotal(BigDecimal farmerPaymentsTotal) {
        this.farmerPaymentsTotal = farmerPaymentsTotal;
    }

    public BigDecimal getCustomerCollectionsTotal() {
        return customerCollectionsTotal;
    }

    public void setCustomerCollectionsTotal(BigDecimal customerCollectionsTotal) {
        this.customerCollectionsTotal = customerCollectionsTotal;
    }

    public BigDecimal getMandiExpensesTotal() {
        return mandiExpensesTotal;
    }

    public void setMandiExpensesTotal(BigDecimal mandiExpensesTotal) {
        this.mandiExpensesTotal = mandiExpensesTotal;
    }

    public String getFormattedFarmerSales() {
        return CurrencyFormatter.formatRupees(farmerSalesTotal);
    }

    public String getFormattedCustomerSales() {
        return CurrencyFormatter.formatRupees(customerSalesTotal);
    }

    public String getFormattedFarmerPayments() {
        return CurrencyFormatter.formatRupees(farmerPaymentsTotal);
    }

    public String getFormattedCustomerCollections() {
        return CurrencyFormatter.formatRupees(customerCollectionsTotal);
    }

    public String getFormattedMandiExpenses() {
        return CurrencyFormatter.formatRupees(mandiExpensesTotal);
    }
}

