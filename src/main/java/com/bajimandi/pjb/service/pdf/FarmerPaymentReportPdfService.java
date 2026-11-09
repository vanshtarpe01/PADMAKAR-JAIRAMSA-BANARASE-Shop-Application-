package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.FarmerPaymentRow;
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
 * PDF generator for Farmer Payment Disbursement Report (शेतकरी देयके अहवाल).
 */
public class FarmerPaymentReportPdfService {

    private static final Logger LOGGER = Logger.getLogger(FarmerPaymentReportPdfService.class.getName());

    public byte[] generatePdf(List<FarmerPaymentRow> rows, ShopSettings settings, String filterText, String dateRangeText) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, filterText, dateRangeText, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating farmer payment PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating farmer payment PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<FarmerPaymentRow> rows, ShopSettings settings, String filterText, String dateRangeText, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, filterText, dateRangeText, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting farmer payment PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export farmer payment PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<FarmerPaymentRow> rows, ShopSettings settings, String filterText, String dateRangeText, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Farmer Payments Report", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));
        document.add(PdfHeaderBuilder.buildReportTitleBanner("FARMER PAYMENTS REPORT (शेतकरी देयके अहवाल)", filterText, dateRangeText));

        float[] widths = {12f, 10f, 26f, 10f, 14f, 14f, 14f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Pay No", "Date", "Farmer (शेतकरी)", "Mode", "Disbursed Amt", "Allocated to Bills", "Farmer Advance");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No farmer payment records found matching the criteria.");
        } else {
            BigDecimal totalAmt = BigDecimal.ZERO;
            BigDecimal totalAlloc = BigDecimal.ZERO;
            BigDecimal totalAdv = BigDecimal.ZERO;

            for (FarmerPaymentRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createCell(r.getPaymentNumber(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(r.getFormattedPaymentDate(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createBoldCell(r.getFarmerDisplay(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(r.getPaymentMode(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createAmountBoldCell(r.getAmount(), alt),
                        PdfFormattingUtil.createAmountCell(r.getAllocatedAmount(), alt),
                        PdfFormattingUtil.createAmountCell(r.getUnallocatedAdvance(), alt)
                );

                totalAmt = totalAmt.add(r.getAmount());
                totalAlloc = totalAlloc.add(r.getAllocatedAmount());
                totalAdv = totalAdv.add(r.getUnallocatedAdvance());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Total (" + rows.size() + " Payments):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            totalLabel.setColspan(4);

            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalAmt), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalAlloc), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalAdv), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT)
            );
        }

        document.add(table.build());
        document.close();
    }
}

