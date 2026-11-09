package com.bajimandi.pjb.model.report;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Report model for daily business trade activity summary.
 * Note: Sales are not labeled as profit.
 */
public class DailyBusinessSummaryRow {

    private LocalDate date;
    private int farmerBillsCount = 0;
    private BigDecimal farmerSalesTotal = BigDecimal.ZERO;
    private int customerSalesCount = 0;
    private BigDecimal customerSalesTotal = BigDecimal.ZERO;
    private BigDecimal farmerPaymentsTotal = BigDecimal.ZERO;
    private BigDecimal customerCollectionsTotal = BigDecimal.ZERO;
    private BigDecimal mandiExpensesTotal = BigDecimal.ZERO;

    public DailyBusinessSummaryRow() {
    }

    public DailyBusinessSummaryRow(LocalDate date, int farmerBillsCount, BigDecimal farmerSalesTotal,
                                   int customerSalesCount, BigDecimal customerSalesTotal,
                                   BigDecimal farmerPaymentsTotal, BigDecimal customerCollectionsTotal,
                                   BigDecimal mandiExpensesTotal) {
        this.date = date;
        this.farmerBillsCount = farmerBillsCount;
        this.farmerSalesTotal = farmerSalesTotal != null ? farmerSalesTotal : BigDecimal.ZERO;
        this.customerSalesCount = customerSalesCount;
        this.customerSalesTotal = customerSalesTotal != null ? customerSalesTotal : BigDecimal.ZERO;
        this.farmerPaymentsTotal = farmerPaymentsTotal != null ? farmerPaymentsTotal : BigDecimal.ZERO;
        this.customerCollectionsTotal = customerCollectionsTotal != null ? customerCollectionsTotal : BigDecimal.ZERO;
        this.mandiExpensesTotal = mandiExpensesTotal != null ? mandiExpensesTotal : BigDecimal.ZERO;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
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

    public String getFormattedDate() {
        return DateTimeUtil.formatDate(date);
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

