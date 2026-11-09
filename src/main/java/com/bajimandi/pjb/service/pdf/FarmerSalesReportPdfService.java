package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.FarmerSalesRow;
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
 * PDF generator for Farmer Produce Sales Report (शेतकरी शेतमाल विक्री अहवाल).
 */
public class FarmerSalesReportPdfService {

    private static final Logger LOGGER = Logger.getLogger(FarmerSalesReportPdfService.class.getName());

    public byte[] generatePdf(List<FarmerSalesRow> rows, ShopSettings settings, String filterText, String dateRangeText) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, filterText, dateRangeText, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating farmer sales PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating farmer sales PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<FarmerSalesRow> rows, ShopSettings settings, String filterText, String dateRangeText, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, filterText, dateRangeText, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting farmer sales PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export farmer sales PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<FarmerSalesRow> rows, ShopSettings settings, String filterText, String dateRangeText, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Farmer Sales Report", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));
        document.add(PdfHeaderBuilder.buildReportTitleBanner("FARMER SALES REPORT (शेतकरी शेतमाल आवक व विक्री अहवाल)", filterText, dateRangeText));

        float[] widths = {14f, 10f, 24f, 8f, 12f, 11f, 10f, 11f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Bill No", "Date", "Farmer (शेतकरी)", "Bags", "Weight KG", "Gross Total", "Expenses", "Net Payable");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No farmer bill records found matching the criteria.");
        } else {
            int totalBags = 0;
            BigDecimal totalWeight = BigDecimal.ZERO;
            BigDecimal totalGross = BigDecimal.ZERO;
            BigDecimal totalExpenses = BigDecimal.ZERO;
            BigDecimal totalNet = BigDecimal.ZERO;

            for (FarmerSalesRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createCell(r.getBillNo(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(r.getFormattedBillDate(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createBoldCell(r.getFarmerDisplay(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(String.valueOf(r.getBagCount()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createCell(String.format("%.3f", r.getNetWeightKg().doubleValue()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createAmountCell(r.getGrossTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getExpenses(), alt),
                        PdfFormattingUtil.createAmountBoldCell(r.getNetPayable(), alt)
                );

                totalBags += r.getBagCount();
                totalWeight = totalWeight.add(r.getNetWeightKg());
                totalGross = totalGross.add(r.getGrossTotal());
                totalExpenses = totalExpenses.add(r.getExpenses());
                totalNet = totalNet.add(r.getNetPayable());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Total (" + rows.size() + " Bills):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            totalLabel.setColspan(3);

            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(totalBags + " Bags", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(String.format("%.3f KG", totalWeight.doubleValue()), PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalGross), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalExpenses), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalNet), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_SUCCESS_BG)
            );
        }

        document.add(table.build());
        document.close();
    }
}

