package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.util.NumberToWordsConverter;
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
 * PDF generation service for the Farmer Mandi Auction Bill (Patti / शेतकरी पट्टी).
 * Formats commodity line items, expense deductions, gross totals, net payables,
 * and amount in words in Indian Mandi accounting standard.
 */
public class FarmerBillPdfService {

    private static final Logger LOGGER = Logger.getLogger(FarmerBillPdfService.class.getName());

    public byte[] generateBillPdf(FarmerBill bill, ShopSettings settings) {
        if (bill == null) {
            throw new IllegalArgumentException("Farmer bill cannot be null for PDF generation.");
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            writeBillPdfToStream(bill, settings, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed generating PDF for bill #" + bill.getBillNo() + ": " + e.getMessage(), e);
            throw new RuntimeException("Error generating farmer bill PDF: " + e.getMessage(), e);
        }
    }

    public void exportBillPdfToFile(FarmerBill bill, ShopSettings settings, File destinationFile) {
        if (bill == null || destinationFile == null) {
            throw new IllegalArgumentException("Bill and destination file cannot be null.");
        }

        try (FileOutputStream fos = new FileOutputStream(destinationFile)) {
            writeBillPdfToStream(bill, settings, fos);
            LOGGER.info("Successfully exported farmer bill PDF to: " + destinationFile.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed exporting PDF to file " + destinationFile.getAbsolutePath() + ": " + e.getMessage(), e);
            throw new RuntimeException("Failed to export farmer bill PDF: " + e.getMessage(), e);
        }
    }

    private void writeBillPdfToStream(FarmerBill bill, ShopSettings settings, OutputStream out) throws DocumentException {
        // Document: A4 size, 25pt margins
        Document document = new Document(PageSize.A4, 25f, 25f, 30f, 30f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String docTitle = "Farmer Mandi Bill #" + bill.getBillNo();
        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName()
                : "PADMAKAR JAIRAMSA BANARASE";

        PdfHeaderFooterPageEvent event = new PdfHeaderFooterPageEvent(docTitle, shopName);
        writer.setPageEvent(event);

        document.open();

        // 1. Shop Branding Header
        document.add(PdfHeaderBuilder.buildShopHeader(settings));

        // 2. Bill & Farmer Two-Column Info Box
        String[] farmerDetails = {
                "Farmer Name: " + (bill.getFarmerName() != null ? bill.getFarmerName() : "-"),
                "Village / गाव: " + (bill.getFarmerVillage() != null ? bill.getFarmerVillage() : "-"),
                "Mobile: " + (bill.getFarmerMobile() != null ? bill.getFarmerMobile() : "-"),
                "Farmer ID: " + (bill.getFarmerId() != null ? "F-" + String.format("%04d", bill.getFarmerId()) : "-")
        };

        String[] billDetails = {
                "Bill No / पावती क्र.: " + bill.getBillNo(),
                "Bill Date / दिनांक: " + PdfFormattingUtil.formatDate(bill.getBillDate()),
                "Status: " + bill.getStatus() + (bill.isDraft() ? " (DRAFT BILL)" : ""),
                "Auction Lot Type: Mandi Produce Arrival (शेतमाल आवक)"
        };

        document.add(PdfHeaderBuilder.buildTwoColumnInfoCard(
                "FARMER INFORMATION (शेतकऱ्याची माहिती)", farmerDetails,
                "BILL DETAILS (पावती तपशील)", billDetails
        ));

        // 3. Commodity Item Entry Table
        Paragraph itemTitle = new Paragraph("PRODUCE & AUCTION DETAILS (शेतमाल वजन व दर तपशील)", PdfFormattingUtil.FONT_SECTION_HEADER);
        itemTitle.setSpacingAfter(4f);
        document.add(itemTitle);

        float[] itemWidths = {8f, 32f, 15f, 15f, 15f, 15f};
        PdfTableBuilder itemTable = PdfTableBuilder.create(itemWidths)
                .addHeaders("Sr.", "Commodity (शेतमाल)", "Bags (पोती)", "Net Weight (KG)", "Rate / 10 KG", "Total (रक्कम)");

        List<BillItem> items = bill.getItems();
        if (items == null || items.isEmpty()) {
            itemTable.addEmptyNotice("No commodity lots recorded on this bill.");
        } else {
            int sr = 1;
            int totalBags = 0;
            BigDecimal totalWeight = BigDecimal.ZERO;

            for (BillItem item : items) {
                boolean alt = itemTable.isAlternate();
                String cName = item.getCommodityName() != null ? item.getCommodityName() : ("Commodity #" + item.getCommodityId());
                if (item.getCommodityLocalName() != null && !item.getCommodityLocalName().isBlank() && PdfFormattingUtil.isUnicodeSupported()) {
                    cName += " (" + item.getCommodityLocalName() + ")";
                }

                itemTable.addCustomRow(
                        PdfFormattingUtil.createCell(String.valueOf(sr++), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(cName, Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createCell(String.valueOf(item.getBagCount()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createCell(String.format("%.3f", item.getNetWeightKg().doubleValue()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createCell(PdfFormattingUtil.formatRupees(item.getRatePer10kg()), Element.ALIGN_RIGHT, alt),
                        PdfFormattingUtil.createAmountCell(item.getLineTotal(), alt)
                );

                totalBags += item.getBagCount();
                if (item.getNetWeightKg() != null) {
                    totalWeight = totalWeight.add(item.getNetWeightKg());
                }
            }

            // Commodity Totals Row
            PdfPCell totalLabel = PdfFormattingUtil.createTotalCell("Produce Subtotal (एकूण माल):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            totalLabel.setColspan(2);

            PdfPCell bagsTotalCell = PdfFormattingUtil.createTotalCell(totalBags + " Bags", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            PdfPCell weightTotalCell = PdfFormattingUtil.createTotalCell(String.format("%.3f KG", totalWeight.doubleValue()), PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            PdfPCell emptyCell = PdfFormattingUtil.createTotalCell("-", PdfFormattingUtil.FONT_TABLE_REGULAR, Element.ALIGN_CENTER, PdfFormattingUtil.COLOR_ROW_ALT);
            PdfPCell grossTotalCell = PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(bill.getGrossTotal()), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);

            itemTable.addCustomRow(totalLabel, bagsTotalCell, weightTotalCell, emptyCell, grossTotalCell);
        }
        document.add(itemTable.build());

        // 4. Expenses / Deductions Section
        Paragraph expenseTitle = new Paragraph("EXPENSE DEDUCTIONS (मंडी खर्च व कपात)", PdfFormattingUtil.FONT_SECTION_HEADER);
        expenseTitle.setSpacingAfter(4f);
        document.add(expenseTitle);

        float[] expWidths = {10f, 60f, 30f};
        PdfTableBuilder expTable = PdfTableBuilder.create(expWidths)
                .addHeaders("Sr.", "Deduction Category (कपात प्रकार)", "Deducted Amount (कपात रक्कम)");

        List<BillExpense> expenses = bill.getExpenses();
        if (expenses == null || expenses.isEmpty()) {
            expTable.addEmptyNotice("No expense deductions applied to this bill (Zero deductions).");
        } else {
            int sr = 1;
            for (BillExpense exp : expenses) {
                boolean alt = expTable.isAlternate();
                String catName = exp.getCategoryName() != null ? exp.getCategoryName() : "Expense";
                if (exp.getCategoryMarathiName() != null && !exp.getCategoryMarathiName().isBlank() && PdfFormattingUtil.isUnicodeSupported()) {
                    catName += " (" + exp.getCategoryMarathiName() + ")";
                }
                if (exp.getDescription() != null && !exp.getDescription().isBlank()) {
                    catName += " - " + exp.getDescription();
                }

                expTable.addCustomRow(
                        PdfFormattingUtil.createCell(String.valueOf(sr++), Element.ALIGN_CENTER, alt),
                        PdfFormattingUtil.createCell(catName, Element.ALIGN_LEFT, alt),
                        PdfFormattingUtil.createAmountCell(exp.getAmount(), alt)
                );
            }

            // Total Expenses Row
            PdfPCell expLabel = PdfFormattingUtil.createTotalCell("Total Expenses (एकूण कपात):", PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            expLabel.setColspan(2);
            PdfPCell expTotalCell = PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(bill.getExpenseTotal()), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
            expTable.addCustomRow(expLabel, expTotalCell);
        }
        document.add(expTable.build());

        // 5. Final Summary Card (Gross Total, Total Expenses, Net Payable)
        PdfPTable summaryTable = new PdfPTable(2);
        summaryTable.setWidthPercentage(100);
        try {
            summaryTable.setWidths(new float[]{65f, 35f});
        } catch (Exception ignored) {}
        summaryTable.setSpacingBefore(6f);
        summaryTable.setSpacingAfter(8f);

        // Left Box: Amount in words & Notes
        PdfPCell leftBox = new PdfPCell();
        leftBox.setBackgroundColor(PdfFormattingUtil.COLOR_ROW_ALT);
        leftBox.setBorderColor(PdfFormattingUtil.COLOR_BORDER);
        leftBox.setBorderWidth(1f);
        leftBox.setPadding(8f);

        Paragraph wordsHeader = new Paragraph("AMOUNT IN WORDS (अक्षरी रक्कम):", PdfFormattingUtil.FONT_TABLE_BOLD);
        leftBox.addElement(wordsHeader);

        String words = NumberToWordsConverter.convertToIndianCurrencyWords(bill.getNetPayable());
        Paragraph wordsText = new Paragraph(words, PdfFormattingUtil.FONT_WORDS);
        wordsText.setSpacingBefore(3f);
        leftBox.addElement(wordsText);

        if (bill.getNotes() != null && !bill.getNotes().isBlank()) {
            Paragraph notesTitle = new Paragraph("Notes: " + bill.getNotes(), PdfFormattingUtil.FONT_TABLE_REGULAR);
            notesTitle.setSpacingBefore(6f);
            leftBox.addElement(notesTitle);
        }

        // Right Box: Financial Calculation Rows
        PdfPCell rightBox = new PdfPCell();
        rightBox.setBackgroundColor(PdfFormattingUtil.COLOR_WHITE);
        rightBox.setBorderColor(PdfFormattingUtil.COLOR_BORDER);
        rightBox.setBorderWidth(1f);
        rightBox.setPadding(6f);

        PdfPTable finTable = new PdfPTable(2);
        finTable.setWidthPercentage(100);
        try {
            finTable.setWidths(new float[]{60f, 40f});
        } catch (Exception ignored) {}

        addFinancialRow(finTable, "Gross Produce Total (एकूण माल):", PdfFormattingUtil.formatRupees(bill.getGrossTotal()), PdfFormattingUtil.FONT_SUMMARY_LABEL, PdfFormattingUtil.FONT_SUMMARY_VALUE);
        addFinancialRow(finTable, "Less: Expenses (वजा कपात):", "- " + PdfFormattingUtil.formatRupees(bill.getExpenseTotal()), PdfFormattingUtil.FONT_SUMMARY_LABEL, PdfFormattingUtil.FONT_SUMMARY_VALUE);

        // Highlight Net Payable row
        PdfPCell netLabelCell = new PdfPCell(new Phrase("NET PAYABLE (देय रक्कम):", PdfFormattingUtil.FONT_NET_PAYABLE_LABEL));
        netLabelCell.setBackgroundColor(PdfFormattingUtil.COLOR_SUCCESS_BG);
        netLabelCell.setPadding(5f);
        netLabelCell.setBorder(Rectangle.NO_BORDER);

        PdfPCell netValCell = new PdfPCell(new Phrase(PdfFormattingUtil.formatRupees(bill.getNetPayable()), PdfFormattingUtil.FONT_NET_PAYABLE_VALUE));
        netValCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        netValCell.setBackgroundColor(PdfFormattingUtil.COLOR_SUCCESS_BG);
        netValCell.setPadding(5f);
        netValCell.setBorder(Rectangle.NO_BORDER);

        finTable.addCell(netLabelCell);
        finTable.addCell(netValCell);

        rightBox.addElement(finTable);

        summaryTable.addCell(leftBox);
        summaryTable.addCell(rightBox);
        document.add(summaryTable);

        // 6. Signatures and Authorizations
        PdfPTable signTable = new PdfPTable(2);
        signTable.setWidthPercentage(100);
        try {
            signTable.setWidths(new float[]{50f, 50f});
        } catch (Exception ignored) {}
        signTable.setSpacingBefore(18f);

        PdfPCell farmerSignCell = new PdfPCell();
        farmerSignCell.setBorder(Rectangle.NO_BORDER);
        farmerSignCell.addElement(new Paragraph("\n\n____________________________", PdfFormattingUtil.FONT_TABLE_REGULAR));
        farmerSignCell.addElement(new Paragraph("Farmer's Signature (शेतकऱ्याची सही / अंगठा)", PdfFormattingUtil.FONT_TABLE_BOLD));

        PdfPCell dalalSignCell = new PdfPCell();
        dalalSignCell.setBorder(Rectangle.NO_BORDER);
        dalalSignCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph pSign = new Paragraph("\n\nFor: " + shopName, PdfFormattingUtil.FONT_TABLE_BOLD);
        pSign.setAlignment(Element.ALIGN_RIGHT);
        dalalSignCell.addElement(pSign);
        Paragraph pAuth = new Paragraph("Authorized Signatory (अडत्याची स्वाक्षरी)", PdfFormattingUtil.FONT_TABLE_REGULAR);
        pAuth.setAlignment(Element.ALIGN_RIGHT);
        dalalSignCell.addElement(pAuth);

        signTable.addCell(farmerSignCell);
        signTable.addCell(dalalSignCell);
        document.add(signTable);

        document.close();
    }

    private void addFinancialRow(PdfPTable table, String label, String value, Font labelFont, Font valFont) {
        PdfPCell lCell = new PdfPCell(new Phrase(label, labelFont));
        lCell.setPadding(3f);
        lCell.setBorder(Rectangle.NO_BORDER);

        PdfPCell vCell = new PdfPCell(new Phrase(value, valFont));
        vCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        vCell.setPadding(3f);
        vCell.setBorder(Rectangle.NO_BORDER);

        table.addCell(lCell);
        table.addCell(vCell);
    }
}
