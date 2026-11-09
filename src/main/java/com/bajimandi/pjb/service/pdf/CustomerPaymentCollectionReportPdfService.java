package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.CustomerCollectionRow;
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
 * PDF generator for Internal Customer Payment Collection Report (अंतर्गत ग्राहक जमा वसुली अहवाल).
 * Strictly for internal dalal accounting. Not a customer-facing receipt.
 */
public class CustomerPaymentCollectionReportPdfService {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentCollectionReportPdfService.class.getName());

    public byte[] generatePdf(List<CustomerCollectionRow> rows, ShopSettings settings, String filterText, String dateRangeText) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, filterText, dateRangeText, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating customer collection report PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating customer collection report PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<CustomerCollectionRow> rows, ShopSettings settings, String filterText, String dateRangeText, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, filterText, dateRangeText, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting customer collection report PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export customer collection report PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<CustomerCollectionRow> rows, ShopSettings settings, String filterText, String dateRangeText, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Customer Payment Collection Report (Internal)", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));
        document.add(PdfHeaderBuilder.buildReportTitleBanner("CUSTOMER PAYMENT COLLECTION REPORT (अंतर्गत ग्राहक जमा वसुली अहवाल)", "Strictly Internal Mandi Accounting Record", dateRangeText));

        float[] widths = {14f, 11f, 25f, 10f, 14f, 13f, 13f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Entry No", "Date", "Customer (ग्राहक)", "Mode", "Amount Inward", "Allocated to Udhari", "Customer Advance");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No customer payment collection records found matching the criteria.");
        } else {
            BigDecimal totalAmt = BigDecimal.ZERO;
            BigDecimal totalAlloc = BigDecimal.ZERO;
            BigDecimal totalAdv = BigDecimal.ZERO;

            for (CustomerCollectionRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createCell(r.getPaymentNumber(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(r.getFormattedPaymentDate(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createBoldCell(r.getCustomerDisplay(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(r.getPaymentMode(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createAmountBoldCell(r.getAmountReceived(), alt),
                        PdfFormattingUtil.createAmountCell(r.getAllocatedAmount(), alt),
                        PdfFormattingUtil.createAmountCell(r.getUnallocatedAdvance(), alt)
                );

                totalAmt = totalAmt.add(r.getAmountReceived());
                totalAlloc = totalAlloc.add(r.getAllocatedAmount());
                totalAdv = totalAdv.add(r.getUnallocatedAdvance());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Total (" + rows.size() + " Entries):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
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

