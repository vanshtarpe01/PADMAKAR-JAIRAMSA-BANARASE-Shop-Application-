package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.model.report.InvoiceOutstandingRow;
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
 * PDF generator for Customer Invoice Outstanding & Payment Status Report (थकबाकी विक्री पावत्या अहवाल).
 */
public class InvoiceOutstandingPdfService {

    private static final Logger LOGGER = Logger.getLogger(InvoiceOutstandingPdfService.class.getName());

    public byte[] generatePdf(List<InvoiceOutstandingRow> rows, ShopSettings settings, String filterText, String dateRangeText) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(rows, settings, filterText, dateRangeText, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating invoice outstanding PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating invoice outstanding PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(List<InvoiceOutstandingRow> rows, ShopSettings settings, String filterText, String dateRangeText, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(rows, settings, filterText, dateRangeText, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting invoice outstanding PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export invoice outstanding PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(List<InvoiceOutstandingRow> rows, ShopSettings settings, String filterText, String dateRangeText, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Customer Invoice Outstanding Report", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));
        document.add(PdfHeaderBuilder.buildReportTitleBanner("INVOICE OUTSTANDING REPORT (थकबाकी विक्री पावत्या अहवाल)", filterText, dateRangeText));

        float[] widths = {14f, 11f, 26f, 13f, 12f, 12f, 12f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Invoice No", "Date", "Customer (ग्राहक)", "Invoice Total", "Amount Paid", "Pending Due", "Status");

        if (rows == null || rows.isEmpty()) {
            table.addEmptyNotice("No invoice records found matching the criteria.");
        } else {
            BigDecimal totalInvoice = BigDecimal.ZERO;
            BigDecimal totalPaid = BigDecimal.ZERO;
            BigDecimal totalPending = BigDecimal.ZERO;

            for (InvoiceOutstandingRow r : rows) {
                boolean alt = table.isAlternate();
                table.addCustomRow(
                        PdfFormattingUtil.createCell(r.getInvoiceNo(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(r.getFormattedSaleDate(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createBoldCell(r.getCustomerDisplay(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createAmountCell(r.getInvoiceTotal(), alt),
                        PdfFormattingUtil.createAmountCell(r.getAmountPaid(), alt),
                        PdfFormattingUtil.createAmountBoldCell(r.getPendingAmount(), alt),
                        PdfFormattingUtil.createCell(r.getPaymentStatus(), Element.ALIGN_CENTER, alt)
                );

                totalInvoice = totalInvoice.add(r.getInvoiceTotal());
                totalPaid = totalPaid.add(r.getAmountPaid());
                totalPending = totalPending.add(r.getPendingAmount());
            }

            // Summary Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Total (" + rows.size() + " Invoices):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            totalLabel.setColspan(3);

            table.addCustomRow(
                    totalLabel,
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalInvoice), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalPaid), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT),
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(totalPending), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_DANGER_BG),
                    PdfFormattingUtil.createTotalCell("-", PdfFormattingUtil.FONT_TABLE_REGULAR, Element.ALIGN_CENTER, PdfFormattingUtil.COLOR_ROW_ALT)
            );
        }

        document.add(table.build());
        document.close();
    }
}

