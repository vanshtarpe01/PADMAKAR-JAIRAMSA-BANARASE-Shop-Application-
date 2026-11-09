package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.CommoditySummaryRow;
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
 * PDF generator for Commodity-wise Volume, Weight, and Trade Value Reports (शेतमाल / जिन्नस अहवाल).
 */
public class CommodityReportPdfService {

    private static final Logger LOGGER = Logger.getLogger(CommodityReportPdfService.class.getName());

    public byte[] generatePdf(List<CommoditySummaryRow> rows, ShopSettings settings, String filterText, String dateRangeText) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, filterText, dateRangeText, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating commodity report PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating commodity report PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<CommoditySummaryRow> rows, ShopSettings settings, String filterText, String dateRangeText, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, filterText, dateRangeText, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting commodity report PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export commodity report PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<CommoditySummaryRow> rows, ShopSettings settings, String filterText, String dateRangeText, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Commodity Trade Summary Report", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));
        document.add(PdfHeaderBuilder.buildReportTitleBanner("COMMODITY TRADE SUMMARY REPORT (शेतमाल / जिन्नस व्यापार अहवाल)", filterText, dateRangeText));

        float[] widths = {22f, 11f, 15f, 13f, 13f, 13f, 13f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Commodity (शेतमाल)", "Bags", "Arrival Wt (KG)", "Avg Rate/10KG", "Produce Value", "Sale Wt (KG)", "Sale Value");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No commodity trade data found for the selected criteria.");
        } else {
            int totalBags = 0;
            BigDecimal totalFarmerWt = BigDecimal.ZERO;
            BigDecimal totalFarmerGross = BigDecimal.ZERO;
            BigDecimal totalCustWt = BigDecimal.ZERO;
            BigDecimal totalCustSales = BigDecimal.ZERO;

            for (CommoditySummaryRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createBoldCell(r.getCommodityDisplay(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(String.valueOf(r.getTotalBags()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createCell(String.format("%.3f", r.getFarmerWeightKg().doubleValue()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createCell(PdfFormattingUtil.formatRupees(r.getAverageFarmerRatePer10Kg()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createAmountCell(r.getFarmerGrossValue(), alt),
                        PdfFormattingUtil.createCell(String.format("%.3f", r.getCustomerWeightKg().doubleValue()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createAmountCell(r.getCustomerSalesValue(), alt)
                );

                totalBags += r.getTotalBags();
                totalFarmerWt = totalFarmerWt.add(r.getFarmerWeightKg());
                totalFarmerGross = totalFarmerGross.add(r.getFarmerGrossValue());
                totalCustWt = totalCustWt.add(r.getCustomerWeightKg());
                totalCustSales = totalCustSales.add(r.getCustomerSalesValue());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Total (" + rows.size() + " Commodities):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);

            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(totalBags + " Bags", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(String.format("%.3f KG", totalFarmerWt.doubleValue()), PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell("-", PdfFormattingUtil.FONT_TABLE_REGULAR, Element.ALIGN_CENTER, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalFarmerGross), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(String.format("%.3f KG", totalCustWt.doubleValue()), PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalCustSales), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_SUCCESS_BG)
            );
        }

        document.add(table.build());
        document.close();
    }
}

