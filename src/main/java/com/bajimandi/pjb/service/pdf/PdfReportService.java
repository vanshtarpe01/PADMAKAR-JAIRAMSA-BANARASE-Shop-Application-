package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.model.report.*;
import com.bajimandi.pjb.service.ShopSettingsService;

import java.awt.Desktop;
import java.io.File;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Master PDF Reporting Service.
 * Central entry point for generating, exporting, and opening PDF documents
 * across Farmer Billing, Statements, Customer Udhari, Business Summaries, and Commodities.
 */
public class PdfReportService {

    private static final Logger LOGGER = Logger.getLogger(PdfReportService.class.getName());
    private static final PdfReportService INSTANCE = new PdfReportService();

    private final FarmerBillPdfService farmerBillPdfService;
    private final FarmerStatementPdfService farmerStatementPdfService;
    private final FarmerOutstandingPdfService farmerOutstandingPdfService;
    private final FarmerSalesReportPdfService farmerSalesReportPdfService;
    private final FarmerPaymentReportPdfService farmerPaymentReportPdfService;
    private final CustomerOutstandingPdfService customerOutstandingPdfService;
    private final CustomerStatementPdfService customerStatementPdfService;
    private final InvoiceOutstandingPdfService invoiceOutstandingPdfService;
    private final CustomerPaymentCollectionReportPdfService customerCollectionPdfService;
    private final BusinessSummaryPdfService businessSummaryPdfService;
    private final CommodityReportPdfService commodityReportPdfService;
    private final ShopSettingsService shopSettingsService;

    public static PdfReportService getInstance() {
        return INSTANCE;
    }

    public PdfReportService() {
        this(
                new FarmerBillPdfService(),
                new FarmerStatementPdfService(),
                new FarmerOutstandingPdfService(),
                new FarmerSalesReportPdfService(),
                new FarmerPaymentReportPdfService(),
                new CustomerOutstandingPdfService(),
                new CustomerStatementPdfService(),
                new InvoiceOutstandingPdfService(),
                new CustomerPaymentCollectionReportPdfService(),
                new BusinessSummaryPdfService(),
                new CommodityReportPdfService(),
                ShopSettingsService.getInstance()
        );
    }

    public PdfReportService(FarmerBillPdfService farmerBillPdfService,
                            FarmerStatementPdfService farmerStatementPdfService,
                            FarmerOutstandingPdfService farmerOutstandingPdfService,
                            FarmerSalesReportPdfService farmerSalesReportPdfService,
                            FarmerPaymentReportPdfService farmerPaymentReportPdfService,
                            CustomerOutstandingPdfService customerOutstandingPdfService,
                            CustomerStatementPdfService customerStatementPdfService,
                            InvoiceOutstandingPdfService invoiceOutstandingPdfService,
                            CustomerPaymentCollectionReportPdfService customerCollectionPdfService,
                            BusinessSummaryPdfService businessSummaryPdfService,
                            CommodityReportPdfService commodityReportPdfService,
                            ShopSettingsService shopSettingsService) {
        this.farmerBillPdfService = farmerBillPdfService;
        this.farmerStatementPdfService = farmerStatementPdfService;
        this.farmerOutstandingPdfService = farmerOutstandingPdfService;
        this.farmerSalesReportPdfService = farmerSalesReportPdfService;
        this.farmerPaymentReportPdfService = farmerPaymentReportPdfService;
        this.customerOutstandingPdfService = customerOutstandingPdfService;
        this.customerStatementPdfService = customerStatementPdfService;
        this.invoiceOutstandingPdfService = invoiceOutstandingPdfService;
        this.customerCollectionPdfService = customerCollectionPdfService;
        this.businessSummaryPdfService = businessSummaryPdfService;
        this.commodityReportPdfService = commodityReportPdfService;
        this.shopSettingsService = shopSettingsService;
    }

    public ShopSettings getActiveShopSettings() {
        return (shopSettingsService != null) ? shopSettingsService.getShopSettings() : null;
    }

    // --- 1. Farmer Mandi Bill ---
    public byte[] generateFarmerBillPdf(FarmerBill bill) {
        return farmerBillPdfService.generateBillPdf(bill, getActiveShopSettings());
    }

    public void exportFarmerBillPdf(FarmerBill bill, File dest) {
        farmerBillPdfService.exportBillPdfToFile(bill, getActiveShopSettings(), dest);
    }

    // --- 2. Farmer Reports ---
    public byte[] generateFarmerStatementPdf(FarmerLedgerStatement stmt) {
        return farmerStatementPdfService.generatePdf(stmt, getActiveShopSettings());
    }

    public void exportFarmerStatementPdf(FarmerLedgerStatement stmt, File dest) {
        farmerStatementPdfService.exportToFile(stmt, getActiveShopSettings(), dest);
    }

    public byte[] generateFarmerOutstandingPdf(List<FarmerOutstandingRow> rows, String filter) {
        return farmerOutstandingPdfService.generatePdf(rows, getActiveShopSettings(), filter);
    }

    public void exportFarmerOutstandingPdf(List<FarmerOutstandingRow> rows, String filter, File dest) {
        farmerOutstandingPdfService.exportToFile(rows, getActiveShopSettings(), filter, dest);
    }

    public byte[] generateFarmerSalesPdf(List<FarmerSalesRow> rows, String filter, String dateRange) {
        return farmerSalesReportPdfService.generatePdf(rows, getActiveShopSettings(), filter, dateRange);
    }

    public void exportFarmerSalesPdf(List<FarmerSalesRow> rows, String filter, String dateRange, File dest) {
        farmerSalesReportPdfService.exportToFile(rows, getActiveShopSettings(), filter, dateRange, dest);
    }

    public byte[] generateFarmerPaymentPdf(List<FarmerPaymentRow> rows, String filter, String dateRange) {
        return farmerPaymentReportPdfService.generatePdf(rows, getActiveShopSettings(), filter, dateRange);
    }

    public void exportFarmerPaymentPdf(List<FarmerPaymentRow> rows, String filter, String dateRange, File dest) {
        farmerPaymentReportPdfService.exportToFile(rows, getActiveShopSettings(), filter, dateRange, dest);
    }

    // --- 3. Customer Udhari Reports ---
    public byte[] generateCustomerOutstandingPdf(List<CustomerOutstandingRow> rows, String filter) {
        return customerOutstandingPdfService.generatePdf(rows, getActiveShopSettings(), filter);
    }

    public void exportCustomerOutstandingPdf(List<CustomerOutstandingRow> rows, String filter, File dest) {
        customerOutstandingPdfService.exportToFile(rows, getActiveShopSettings(), filter, dest);
    }

    public byte[] generateCustomerStatementPdf(CustomerLedgerStatement stmt) {
        return customerStatementPdfService.generatePdf(stmt, getActiveShopSettings());
    }

    public void exportCustomerStatementPdf(CustomerLedgerStatement stmt, File dest) {
        customerStatementPdfService.exportToFile(stmt, getActiveShopSettings(), dest);
    }

    public byte[] generateInvoiceOutstandingPdf(List<InvoiceOutstandingRow> rows, String filter, String dateRange) {
        return invoiceOutstandingPdfService.generatePdf(rows, getActiveShopSettings(), filter, dateRange);
    }

    public void exportInvoiceOutstandingPdf(List<InvoiceOutstandingRow> rows, String filter, String dateRange, File dest) {
        invoiceOutstandingPdfService.exportToFile(rows, getActiveShopSettings(), filter, dateRange, dest);
    }

    public byte[] generateCustomerCollectionPdf(List<CustomerCollectionRow> rows, String filter, String dateRange) {
        return customerCollectionPdfService.generatePdf(rows, getActiveShopSettings(), filter, dateRange);
    }

    public void exportCustomerCollectionPdf(List<CustomerCollectionRow> rows, String filter, String dateRange, File dest) {
        customerCollectionPdfService.exportToFile(rows, getActiveShopSettings(), filter, dateRange, dest);
    }

    // --- 4. Business Summary ---
    public byte[] generateBusinessSummaryPdf(BusinessSummaryReport report, boolean isMonthly) {
        return businessSummaryPdfService.generatePdf(report, getActiveShopSettings(), isMonthly);
    }

    public void exportBusinessSummaryPdf(BusinessSummaryReport report, boolean isMonthly, File dest) {
        businessSummaryPdfService.exportToFile(report, getActiveShopSettings(), isMonthly, dest);
    }

    // --- 5. Commodity Reports ---
    public byte[] generateCommodityReportPdf(List<CommoditySummaryRow> rows, String filter, String dateRange) {
        return commodityReportPdfService.generatePdf(rows, getActiveShopSettings(), filter, dateRange);
    }

    public void exportCommodityReportPdf(List<CommoditySummaryRow> rows, String filter, String dateRange, File dest) {
        commodityReportPdfService.exportToFile(rows, getActiveShopSettings(), filter, dateRange, dest);
    }

    // --- Utility: Open Generated PDF ---
    public boolean openPdf(File file) {
        if (file == null || !file.exists()) {
            LOGGER.warning("Cannot open PDF: file does not exist.");
            return false;
        }

        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file);
                return true;
            } else {
                // Windows fallback
                String os = System.getProperty("os.name", "").toLowerCase();
                if (os.contains("win")) {
                    new ProcessBuilder("cmd", "/c", "start", "\"\"", file.getAbsolutePath()).start();
                    return true;
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to open PDF in default viewer: " + e.getMessage(), e);
        }
        return false;
    }

    // --- Utility: Print PDF directly with fallback to open ---
    public boolean printPdf(File file) {
        if (file == null || !file.exists()) {
            LOGGER.warning("Cannot print PDF: file does not exist.");
            return false;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.PRINT)) {
                Desktop.getDesktop().print(file);
                return true;
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Direct print not supported or failed, opening PDF instead: " + e.getMessage(), e);
        }
        return openPdf(file);
    }
}

