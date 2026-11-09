package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.FarmerLedgerEntry;
import com.bajimandi.pjb.model.FarmerLedgerStatement;
import com.bajimandi.pjb.model.ShopSettings;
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
 * PDF generator for Farmer Account Ledger Statement (शेतकरी खातेवही पत्रक).
 */
public class FarmerStatementPdfService {

    private static final Logger LOGGER = Logger.getLogger(FarmerStatementPdfService.class.getName());

    public byte[] generatePdf(FarmerLedgerStatement statement, ShopSettings settings) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(statement, settings, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating farmer statement PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating farmer statement PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(FarmerLedgerStatement statement, ShopSettings settings, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(statement, settings, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting farmer statement PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export farmer statement PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(FarmerLedgerStatement stmt, ShopSettings settings, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Farmer Account Statement", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));

        String dateRange = (stmt != null && stmt.getFromDate() != null && stmt.getToDate() != null)
                ? PdfFormattingUtil.formatDate(stmt.getFromDate()) + " to " + PdfFormattingUtil.formatDate(stmt.getToDate())
                : "All Lifetime Transactions";
        document.add(PdfHeaderBuilder.buildReportTitleBanner("FARMER ACCOUNT STATEMENT (शेतकरी खातेवही पत्रक)", null, dateRange));

        // Two-column Farmer & Summary info
        String fName = (stmt != null && stmt.getFarmerName() != null) ? stmt.getFarmerName() : "-";
        String fVillage = (stmt != null && stmt.getFarmerVillage() != null) ? stmt.getFarmerVillage() : "-";
        String fMobile = (stmt != null && stmt.getFarmerMobile() != null) ? stmt.getFarmerMobile() : "-";
        String fCode = (stmt != null && stmt.getFarmerId() != null) ? "F-" + String.format("%04d", stmt.getFarmerId()) : "-";

        String[] farmerDetails = {
                "Farmer Name: " + fName,
                "Village / गाव: " + fVillage,
                "Mobile: " + fMobile,
                "Farmer ID: " + fCode
        };

        BigDecimal openBal = stmt != null ? stmt.getOpeningBalance() : BigDecimal.ZERO;
        BigDecimal billsTot = stmt != null ? stmt.getPeriodBillsTotal() : BigDecimal.ZERO;
        BigDecimal paidTot = stmt != null ? stmt.getPeriodAllocatedTotal() : BigDecimal.ZERO;
        BigDecimal closePay = stmt != null ? stmt.getClosingOutstandingPayable() : BigDecimal.ZERO;
        BigDecimal advBal = stmt != null ? stmt.getTotalFarmerAdvance() : BigDecimal.ZERO;

        String[] summaryDetails = {
                "Opening Payable (सुरुवातीची बाकी): " + PdfFormattingUtil.formatRupees(openBal),
                "Period Bills Net (कालावधीतील आवक पट्टी): " + PdfFormattingUtil.formatRupees(billsTot),
                "Period Payments (कालावधीतील देयके): " + PdfFormattingUtil.formatRupees(paidTot),
                "Closing Payable (अखेर देय बाकी): " + PdfFormattingUtil.formatRupees(closePay),
                "Farmer Advance (शिल्लक अनामत): " + PdfFormattingUtil.formatRupees(advBal)
        };

        document.add(PdfHeaderBuilder.buildTwoColumnInfoCard(
                "FARMER INFORMATION (शेतकऱ्याचा तपशील)", farmerDetails,
                "ACCOUNT SUMMARY (खाते सारांश)", summaryDetails
        ));

        // Running Balance Ledger Table
        float[] widths = {12f, 15f, 15f, 28f, 15f, 15f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Date", "Type", "Ref No", "Particulars / Description", "Debit (कमी)", "Running Balance (शिल्लक)");

        List<FarmerLedgerEntry> entries = (stmt != null) ? stmt.getEntries() : List.of();
        if (entries == null || entries.isEmpty()) {
            table.addEmptyNotice("No ledger entries found for the selected period.");
        } else {
            for (FarmerLedgerEntry e : entries) {
                boolean alt = table.isAlternate();
                String ref = e.getReferenceNumber() != null ? e.getReferenceNumber() : "-";
                table.addCustomRow(
                        PdfFormattingUtil.createCell(PdfFormattingUtil.formatDate(e.getDate()), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(e.getTransactionType(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(ref, Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(e.getDescription(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createAmountCell(e.getCredit() != null && e.getCredit().compareTo(BigDecimal.ZERO) > 0 ? e.getCredit() : e.getDebit(), alt),
                        PdfFormattingUtil.createAmountBoldCell(e.getRunningBalance(), alt)
                );
            }

            // Final Row
            PdfPCell cLabel = PdfFormattingUtil.createTotalCell("Closing Payable (निव्वळ देणे बाकी):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            cLabel.setColspan(5);
            table.addCustomRow(
                    cLabel,
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(closePay), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_SUCCESS_BG)
            );
        }

        document.add(table.build());
        document.close();
    }
}
