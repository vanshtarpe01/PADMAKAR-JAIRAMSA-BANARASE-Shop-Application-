package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.BusinessSummaryReport;
import com.bajimandi.pjb.model.report.DailyBusinessSummaryRow;
import com.bajimandi.pjb.model.report.MonthlyBusinessSummaryRow;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * PDF generator for Business Trade Summary Reports (व्यापार उलाढाल व जमा-खर्च सारांश).
 * Explicitly states that sales totals represent trading turnover and not net business profit.
 */
public class BusinessSummaryPdfService {

    private static final Logger LOGGER = Logger.getLogger(BusinessSummaryPdfService.class.getName());

    public byte[] generatePdf(BusinessSummaryReport report, ShopSettings settings, boolean isMonthly) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(report, settings, isMonthly, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating business summary PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating business summary PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(BusinessSummaryReport report, ShopSettings settings, boolean isMonthly, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(report, settings, isMonthly, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting business summary PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export business summary PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(BusinessSummaryReport report, ShopSettings settings, boolean isMonthly, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        String title = isMonthly ? "Monthly Business Summary" : "Daily Business Summary";
        writer.setPageEvent(new PdfHeaderFooterPageEvent(title, shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));

        String dateRange = (report != null) ? report.getFormattedDateRange() : "All Lifetime Transactions";
        document.add(PdfHeaderBuilder.buildReportTitleBanner("BUSINESS SUMMARY REPORT (व्यापार उलाढाल सारांश अहवाल)",
                "Turnover & Cashflow Overview • Note: Gross sales do not represent net business profit", dateRange));

        // Top 5 Financial KPI Summary Cards
        PdfPTable kpiTable = new PdfPTable(5);
        kpiTable.setWidthPercentage(100);
        kpiTable.setSpacingAfter(10f);

        addKpiCell(kpiTable, "Farmer Sales (आवक)", report != null ? report.getFormattedFarmerSales() : "₹ 0.00", report != null ? report.getTotalFarmerBills() + " Bills" : "0 Bills");
        addKpiCell(kpiTable, "Customer Sales (विक्री)", report != null ? report.getFormattedCustomerSales() : "₹ 0.00", report != null ? report.getTotalCustomerSalesCount() + " Sales" : "0 Sales");
        addKpiCell(kpiTable, "Farmer Payments (देयके)", report != null ? report.getFormattedFarmerPayments() : "₹ 0.00", report != null ? report.getTotalFarmerPaymentsCount() + " Paid" : "0 Paid");
        addKpiCell(kpiTable, "Collections (जमा)", report != null ? report.getFormattedCustomerCollections() : "₹ 0.00", report != null ? report.getTotalCustomerReceiptsCount() + " Recvd" : "0 Recvd");
        addKpiCell(kpiTable, "Expenses (कपात)", report != null ? report.getFormattedMandiExpenses() : "₹ 0.00", "Hamali, Adhat, etc.");

        document.add(kpiTable);

        // Breakdown Table (Daily or Monthly)
        if (isMonthly) {
            renderMonthlyTable(document, report);
        } else {
            renderDailyTable(document, report);
        }

        document.close();
    }

    private void renderDailyTable(Document document, BusinessSummaryReport report) throws DocumentException {
        Paragraph title = new Paragraph("DAILY TRADE & CASHFLOW BREAKDOWN (दैनिक व्यापार व रोख उलाढाल)", PdfFormattingUtil.FONT_SECTION_HEADER);
        title.setSpacingAfter(4f);
        document.add(title);

        float[] widths = {14f, 17f, 17f, 17f, 17f, 18f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Date (दिनांक)", "Farmer Produce Sales", "Customer Sales", "Farmer Disbursements", "Customer Collections", "Mandi Expenses");

        List<DailyBusinessSummaryRow> rows = (report != null) ? report.getDailyRows() : List.of();
        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No business activity recorded for the selected period.");
        } else {
            for (DailyBusinessSummaryRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createCell(r.getFormattedDate(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createAmountCell(r.getFarmerSalesTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getCustomerSalesTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getFarmerPaymentsTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getCustomerCollectionsTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getMandiExpensesTotal(), alt)
                );
            }

            // Grand Total Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Period Total (एकूण):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(report.getFormattedFarmerSales(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedCustomerSales(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedFarmerPayments(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedCustomerCollections(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedMandiExpenses(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT)
            );
        }

        document.add(table.build());
    }

    private void renderMonthlyTable(Document document, BusinessSummaryReport report) throws DocumentException {
        Paragraph title = new Paragraph("MONTHLY TRADE & CASHFLOW BREAKDOWN (मासिक व्यापार व रोख उलाढाल)", PdfFormattingUtil.FONT_SECTION_HEADER);
        title.setSpacingAfter(4f);
        document.add(title);

        float[] widths = {16f, 17f, 17f, 17f, 16f, 17f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Month (महिना)", "Farmer Produce Sales", "Customer Sales", "Farmer Disbursements", "Customer Collections", "Mandi Expenses");

        List<MonthlyBusinessSummaryRow> rows = (report != null) ? report.getMonthlyRows() : List.of();
        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No business activity recorded for the selected period.");
        } else {
            for (MonthlyBusinessSummaryRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createBoldCell(r.getMonthName(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createAmountCell(r.getFarmerSalesTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getCustomerSalesTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getFarmerPaymentsTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getCustomerCollectionsTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getMandiExpensesTotal(), alt)
                );
            }

            // Grand Total Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Period Total (एकूण):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(report.getFormattedFarmerSales(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedCustomerSales(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedFarmerPayments(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedCustomerCollections(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(report.getFormattedMandiExpenses(), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT)
            );
        }

        document.add(table.build());
    }

    private void addKpiCell(PdfPTable table, String title, String amount, String subtitle) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(PdfFormattingUtil.COLOR_ROW_ALT);
        cell.setBorderColor(PdfFormattingUtil.COLOR_BORDER);
        cell.setBorderWidth(0.5f);
        cell.setPadding(6f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph pTitle = new Paragraph(title, PdfFormattingUtil.FONT_SUMMARY_LABEL);
        pTitle.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pTitle);

        Paragraph pAmt = new Paragraph(amount, PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD);
        pAmt.setAlignment(Element.ALIGN_CENTER);
        pAmt.setSpacingBefore(2f);
        cell.addElement(pAmt);

        if (subtitle != null && !subtitle.isBlank()) {
            Paragraph pSub = new Paragraph(subtitle, PdfFormattingUtil.FONT_FOOTER);
            pSub.setAlignment(Element.ALIGN_CENTER);
            pSub.setSpacingBefore(2f);
            cell.addElement(pSub);
        }

        table.addCell(cell);
    }
}

