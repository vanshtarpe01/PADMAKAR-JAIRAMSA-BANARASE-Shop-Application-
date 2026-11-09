package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.CustomerLedgerEntry;
import com.bajimandi.pjb.model.CustomerLedgerStatement;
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
 * PDF generator for Customer Udhari Ledger Statement (ग्राहक उधारी खातेवही पत्रक).
 * Strictly for internal dalal accounting and tracking.
 */
public class CustomerStatementPdfService {

    private static final Logger LOGGER = Logger.getLogger(CustomerStatementPdfService.class.getName());

    public byte[] generatePdf(CustomerLedgerStatement statement, ShopSettings settings) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writePdfToStream(statement, settings, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating customer statement PDF: " + e.getMessage(), e);
            throw new RuntimeException("Error generating customer statement PDF: " + e.getMessage(), e);
        }
    }

    public void exportToFile(CustomerLedgerStatement statement, ShopSettings settings, File dest) {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            writePdfToStream(statement, settings, fos);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting customer statement PDF: " + e.getMessage(), e);
            throw new RuntimeException("Failed to export customer statement PDF: " + e.getMessage(), e);
        }
    }

    private void writePdfToStream(CustomerLedgerStatement stmt, ShopSettings settings, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        writer.setPageEvent(new PdfHeaderFooterPageEvent("Customer Udhari Statement (Internal)", shopName));

        document.open();
        document.add(PdfHeaderBuilder.buildShopHeader(settings));

        String dateRange = (stmt != null && stmt.getFromDate() != null && stmt.getToDate() != null)
                ? PdfFormattingUtil.formatDate(stmt.getFromDate()) + " to " + PdfFormattingUtil.formatDate(stmt.getToDate())
                : "All Lifetime Transactions";
        document.add(PdfHeaderBuilder.buildReportTitleBanner("CUSTOMER UDHARI STATEMENT (ग्राहक उधारी खाते पत्रक)", "Internal Dalal Accounting • Zero Customer Receipt Issuance", dateRange));

        // Two-column Customer & Summary info
        String cName = (stmt != null && stmt.getCustomerName() != null) ? stmt.getCustomerName() : "-";
        String cBiz = (stmt != null && stmt.getCustomerBusiness() != null) ? stmt.getCustomerBusiness() : "-";
        String cVillage = (stmt != null && stmt.getCustomerVillage() != null) ? stmt.getCustomerVillage() : "-";
        String cMobile = (stmt != null && stmt.getCustomerMobile() != null) ? stmt.getCustomerMobile() : "-";

        String[] customerDetails = {
                "Customer: " + cName,
                "Business / Firm: " + cBiz,
                "Village / गाव: " + cVillage,
                "Mobile: " + cMobile
        };

        BigDecimal openUdhari = stmt != null ? stmt.getOpeningOutstanding() : BigDecimal.ZERO;
        BigDecimal salesTot = stmt != null ? stmt.getPeriodSalesTotal() : BigDecimal.ZERO;
        BigDecimal allocTot = stmt != null ? stmt.getPeriodAllocatedTotal() : BigDecimal.ZERO;
        BigDecimal inwardTot = stmt != null ? stmt.getPeriodPaymentsReceivedTotal() : BigDecimal.ZERO;
        BigDecimal closeUdhari = stmt != null ? stmt.getClosingOutstandingUdhari() : BigDecimal.ZERO;
        BigDecimal advBal = stmt != null ? stmt.getTotalCustomerAdvance() : BigDecimal.ZERO;

        String[] summaryDetails = {
                "Opening Udhari (सुरुवातीची येणे बाकी): " + PdfFormattingUtil.formatRupees(openUdhari),
                "Period Sales (कालावधीतील विक्री): " + PdfFormattingUtil.formatRupees(salesTot),
                "Period Payments Allocated (उधारीत जमा): " + PdfFormattingUtil.formatRupees(allocTot),
                "Total Cash Inward (एकूण रोख जमा): " + PdfFormattingUtil.formatRupees(inwardTot),
                "Closing Udhari (अखेर येणे उधारी): " + PdfFormattingUtil.formatRupees(closeUdhari),
                "Customer Advance (अनामत रक्कम): " + PdfFormattingUtil.formatRupees(advBal)
        };

        document.add(PdfHeaderBuilder.buildTwoColumnInfoCard(
                "CUSTOMER INFORMATION (ग्राहकाचा तपशील)", customerDetails,
                "ACCOUNT SUMMARY (उधारी सारांश)", summaryDetails
        ));

        // Running Balance Ledger Table
        float[] widths = {12f, 15f, 15f, 28f, 15f, 15f};
        PdfTableBuilder table = PdfTableBuilder.create(widths)
                .addHeaders("Date", "Type", "Ref No", "Particulars / Description", "Debit / Credit", "Running Udhari (बाकी)");

        List<CustomerLedgerEntry> entries = (stmt != null) ? stmt.getEntries() : List.of();
        if (entries == null || entries.isEmpty()) {
            table.addEmptyNotice("No ledger entries recorded for this customer in the selected period.");
        } else {
            for (CustomerLedgerEntry e : entries) {
                boolean alt = table.isAlternate();
                String ref = e.getReferenceNumber() != null ? e.getReferenceNumber() : "-";
                BigDecimal transAmt = e.isSale() ? e.getDebit() : e.getCredit();

                table.addCustomRow(
                        PdfFormattingUtil.createCell(PdfFormattingUtil.formatDate(e.getDate()), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(e.getTransactionType(), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(ref, Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(e.getDescription(), Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createAmountCell(transAmt, alt),
                        PdfFormattingUtil.createAmountBoldCell(e.getRunningBalance(), alt)
                );
            }

            // Final Row
            PdfPCell cLabel = PdfFormattingUtil.createTotalCell("Closing Outstanding Udhari (अखेर येणे निव्वळ उधारी):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            cLabel.setColspan(5);
            table.addCustomRow(
                    cLabel,
                    PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(closeUdhari), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_DANGER_BG)
            );
        }

        document.add(table.build());
        document.close();
    }
}

