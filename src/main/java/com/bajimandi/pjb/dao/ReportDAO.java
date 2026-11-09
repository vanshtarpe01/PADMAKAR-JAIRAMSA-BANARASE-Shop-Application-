package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.report.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Data Access Object interface for analytical reports and financial summaries.
 * Uses only finalized bills and sales, active receipts, and strict segregation of advances.
 */
public interface ReportDAO {

    /**
     * Retrieves farmer outstanding payable and advance balance summary.
     */
    List<FarmerOutstandingRow> getFarmerOutstandingReport(String query);

    /**
     * Retrieves finalized farmer sales bills report.
     */
    List<FarmerSalesRow> getFarmerSalesReport(Long farmerId, Long commodityId, LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves farmer payment disbursement report.
     */
    List<FarmerPaymentRow> getFarmerPaymentReport(Long farmerId, String paymentMode, LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves customer udhari outstanding and advance balance report.
     */
    List<CustomerOutstandingRow> getCustomerOutstandingReport(String query);

    /**
     * Retrieves customer invoice outstanding report with payment status.
     */
    List<InvoiceOutstandingRow> getInvoiceOutstandingReport(Long customerId, String paymentStatus, LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves internal customer payment collection report.
     */
    List<CustomerCollectionRow> getCustomerPaymentCollectionReport(Long customerId, String paymentMode, LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves daily business summary rows over a date range.
     */
    List<DailyBusinessSummaryRow> getDailyBusinessSummaries(LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves monthly business summary rows over a date range.
     */
    List<MonthlyBusinessSummaryRow> getMonthlyBusinessSummaries(LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves complete business summary report over a date range.
     */
    BusinessSummaryReport getBusinessSummaryReport(LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves commodity-wise volume, weight, and trade value summaries.
     */
    List<CommoditySummaryRow> getCommoditySummaryReport(Long commodityId, LocalDate fromDate, LocalDate toDate);
}

