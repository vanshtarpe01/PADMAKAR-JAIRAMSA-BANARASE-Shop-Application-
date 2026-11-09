package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.ReportDAO;
import com.bajimandi.pjb.dao.ReportDAOImpl;
import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.model.report.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service orchestrating business intelligence, accounting reports, and PDF exports.
 * Adheres strictly to Mandi financial rules:
 * - Only finalized bills and sales are used for financial balances
 * - Customer advances and farmer advances are segregated and never auto-offset
 * - Zero interest charged
 * - Never labels gross sales turnover as profit
 */
public class ReportService {

    private static final Logger LOGGER = Logger.getLogger(ReportService.class.getName());
    private static final ReportService INSTANCE = new ReportService();

    private final ReportDAO reportDAO;
    private final FarmerService farmerService;
    private final CustomerService customerService;
    private final CommodityService commodityService;
    private final FarmerBillingService farmerBillingService;
    private final FarmerLedgerService farmerLedgerService;
    private final CustomerLedgerService customerLedgerService;

    public static ReportService getInstance() {
        return INSTANCE;
    }

    public ReportService() {
        this(
                new ReportDAOImpl(),
                FarmerService.getInstance(),
                CustomerService.getInstance(),
                new CommodityService(),
                new FarmerBillingService(),
                FarmerLedgerService.getInstance(),
                CustomerLedgerService.getInstance()
        );
    }

    public ReportService(ReportDAO reportDAO,
                         FarmerService farmerService,
                         CustomerService customerService,
                         CommodityService commodityService,
                         FarmerBillingService farmerBillingService,
                         FarmerLedgerService farmerLedgerService,
                         CustomerLedgerService customerLedgerService) {
        this.reportDAO = reportDAO;
        this.farmerService = farmerService;
        this.customerService = customerService;
        this.commodityService = commodityService;
        this.farmerBillingService = farmerBillingService;
        this.farmerLedgerService = farmerLedgerService;
        this.customerLedgerService = customerLedgerService;
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null) {
            throw new IllegalArgumentException("From Date cannot be null.");
        }
        if (toDate == null) {
            throw new IllegalArgumentException("To Date cannot be null.");
        }
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("From Date (" + fromDate + ") cannot be after To Date (" + toDate + ").");
        }
    }

    // --- 1. Farmer Reports ---

    public List<FarmerOutstandingRow> getFarmerOutstandingReport(String query) {
        return reportDAO.getFarmerOutstandingReport(query);
    }

    public List<FarmerSalesRow> getFarmerSalesReport(Long farmerId, Long commodityId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getFarmerSalesReport(farmerId, commodityId, fromDate, toDate);
    }

    public List<FarmerPaymentRow> getFarmerPaymentReport(Long farmerId, String paymentMode, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getFarmerPaymentReport(farmerId, paymentMode, fromDate, toDate);
    }

    public FarmerLedgerStatement getFarmerStatement(Long farmerId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        if (farmerId == null) {
            throw new IllegalArgumentException("Farmer ID is required to generate statement.");
        }
        return farmerLedgerService.generateStatement(farmerId, fromDate, toDate, "ALL");
    }

    public Optional<FarmerBill> getFarmerBillWithItems(Long billId) {
        return farmerBillingService.getBillById(billId);
    }

    // --- 2. Customer Udhari Reports ---

    public List<CustomerOutstandingRow> getCustomerOutstandingReport(String query) {
        return reportDAO.getCustomerOutstandingReport(query);
    }

    public List<InvoiceOutstandingRow> getInvoiceOutstandingReport(Long customerId, String paymentStatus, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getInvoiceOutstandingReport(customerId, paymentStatus, fromDate, toDate);
    }

    public List<CustomerCollectionRow> getCustomerPaymentCollectionReport(Long customerId, String paymentMode, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getCustomerPaymentCollectionReport(customerId, paymentMode, fromDate, toDate);
    }

    public CustomerLedgerStatement getCustomerStatement(Long customerId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        if (customerId == null) {
            throw new IllegalArgumentException("Customer ID is required to generate statement.");
        }
        return customerLedgerService.generateStatement(customerId, fromDate, toDate, "ALL");
    }

    // --- 3. Business Summary Reports ---

    public BusinessSummaryReport getBusinessSummaryReport(LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getBusinessSummaryReport(fromDate, toDate);
    }

    public List<DailyBusinessSummaryRow> getDailyBusinessSummaries(LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getDailyBusinessSummaries(fromDate, toDate);
    }

    public List<MonthlyBusinessSummaryRow> getMonthlyBusinessSummaries(LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getMonthlyBusinessSummaries(fromDate, toDate);
    }

    // --- 4. Commodity Reports ---

    public List<CommoditySummaryRow> getCommoditySummaryReport(Long commodityId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return reportDAO.getCommoditySummaryReport(commodityId, fromDate, toDate);
    }

    // --- Master Data Dropdown Lookups ---

    public List<Farmer> getActiveFarmers() {
        return (farmerService != null) ? farmerService.getAllActiveFarmers() : List.of();
    }

    public List<Customer> getActiveCustomers() {
        return (customerService != null) ? customerService.getAllActiveCustomers() : List.of();
    }

    public List<Commodity> getActiveCommodities() {
        return (commodityService != null) ? commodityService.getAllActiveCommodities() : List.of();
    }
}
