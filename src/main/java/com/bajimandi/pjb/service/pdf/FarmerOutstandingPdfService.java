package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.FarmerOutstandingRow;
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
 * PDF generator for Farmer Outstanding Payable & Advance Summary Report.
 */
public class FarmerOutstandingPdfService {

    private static final Logger LOGGER = Logger.getLogger(FarmerOutstandingPdfService.class.getName());

    public byte[] generatePdf(List<FarmerOutstandingRow> rows, ShopSettings settings, String searchFilter) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, searchFilter, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating farmer outstanding PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating farmer outstanding PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<FarmerOutstandingRow> rows, ShopSettings settings, String searchFilter, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, searchFilter, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting farmer outstanding PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export farmer outstanding PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<FarmerOutstandingRow> rows, ShopSettings settings, String searchFilter, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Farmer Outstanding Report", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));

        String subtitle = (searchFilter != null && !searchFilter.isBlank()) ? "Filter: \"" + searchFilter + "\"" : "All Registered Farmers";
        document.add(PdfHeaderBuilder.buildReportTitleBanner("FARMER OUTSTANDING REPORT (शेतकरी देय बाकी अहवाल)", subtitle, "As of Today"));

        float[] widths = {8f, 28f, 16f, 16f, 16f, 16f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("ID", "Farmer Name (शेतकरी)", "Finalized Bills", "Allocated Paid", "Outstanding Payable", "Advance Balance");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No farmer records found matching the criteria.");
        } else {
            BigDecimal totalBills = BigDecimal.ZERO;
            BigDecimal totalPaid = BigDecimal.ZERO;
            BigDecimal totalPayable = BigDecimal.ZERO;
            BigDecimal totalAdvance = BigDecimal.ZERO;

            for (FarmerOutstandingRow r : rows) {
                boolean alt = table.isAlternate();
                String code = "F-" + String.format("%04d", r.getFarmerId());
                table.addCustomRow(
                        PdfFormattingUtil.createCell(code, Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createBoldCell(r.getFarmerDisplay(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createAmountCell(r.getTotalFinalizedBills(), alt),
                        PdfFormattingUtil.createAmountCell(r.getTotalAllocatedPayments(), alt),
                        PdfFormattingUtil.createAmountBoldCell(r.getOutstandingPayable(), alt),
                        PdfFormattingUtil.createAmountCell(r.getAdvanceBalance(), alt)
                );

                totalBills = totalBills.add(r.getTotalFinalizedBills());
                totalPaid = totalPaid.add(r.getTotalAllocatedPayments());
                totalPayable = totalPayable.add(r.getOutstandingPayable());
                totalAdvance = totalAdvance.add(r.getAdvanceBalance());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Grand Total (एकूण):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            totalLabel.setColspan(2);
            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalBills), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalPaid), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalPayable), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_SUCCESS_BG),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalAdvance), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT)
            );
        }

        document.add(table.build());
        document.close();
    }
}

