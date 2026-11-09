package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.CustomerOutstandingRow;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * PDF generator for Customer Udhari Outstanding & Advance Balances Report.
 * STRICTLY INTERNAL DALAL ACCOUNTING REPORT.
 */
public class CustomerOutstandingPdfService {

    private static final Logger LOGGER = Logger.getLogger(CustomerOutstandingPdfService.class.getName());

    public byte[] generatePdf(List<CustomerOutstandingRow> rows, ShopSettings settings, String searchFilter) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, searchFilter, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating customer outstanding PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating customer outstanding PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<CustomerOutstandingRow> rows, ShopSettings settings, String searchFilter, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, searchFilter, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting customer outstanding PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export customer outstanding PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<CustomerOutstandingRow> rows, ShopSettings settings, String searchFilter, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Customer Udhari Outstanding Report (Internal)", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));

        String subtitle = (searchFilter != null && !searchFilter.isBlank()) ? "Filter: \"" + searchFilter + "\"" : "All Registered Customers";
        document.add(PdfHeaderBuilder.buildReportTitleBanner("CUSTOMER UDHARI OUTSTANDING REPORT (ग्राहक उधारी येणे बाकी अहवाल)", subtitle, "Internal Dalal Accounting • As of Today"));

        float[] widths = {8f, 22f, 16f, 13f, 13f, 14f, 14f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Code", "Customer (ग्राहक)", "Business / Village", "Finalized Sales", "Allocated Paid", "Pending Udhari", "Customer Advance");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No customer records found matching the criteria.");
        } else {
            BigDecimal totalSales = BigDecimal.ZERO;
            BigDecimal totalPaid = BigDecimal.ZERO;
            BigDecimal totalUdhari = BigDecimal.ZERO;
            BigDecimal totalAdvance = BigDecimal.ZERO;

            for (CustomerOutstandingRow r : rows) {
                boolean alt = table.isAlternate();
                String bizVill = (r.getBusinessName() != null ? r.getBusinessName() : "") +
                        (r.getVillage() != null && !r.getVillage().isBlank() ? " • " + r.getVillage() : "");

                table.addCustomRow(
                        PdfFormattingUtil.createCell(r.getCustomerCode(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createBoldCell(r.getCustomerName(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(bizVill, Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createAmountCell(r.getTotalFinalizedSales(), alt),
                        PdfFormattingUtil.createAmountCell(r.getTotalAllocatedPayments(), alt),
                        PdfFormattingUtil.createAmountBoldCell(r.getPendingUdhari(), alt),
                        PdfFormattingUtil.createAmountCell(r.getCustomerAdvance(), alt)
                );

                totalSales = totalSales.add(r.getTotalFinalizedSales());
                totalPaid = totalPaid.add(r.getTotalAllocatedPayments());
                totalUdhari = totalUdhari.add(r.getPendingUdhari());
                totalAdvance = totalAdvance.add(r.getCustomerAdvance());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Total (" + rows.size() + " Buyers):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            totalLabel.setColspan(3);

            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalSales), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalPaid), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalUdhari), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_DANGER_BG),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalAdvance), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT)
            );
        }

        document.add(table.build());
        document.close();
    }
}

