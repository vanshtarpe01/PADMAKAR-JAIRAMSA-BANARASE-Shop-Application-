package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.util.BilingualNameFormatter;
import com.bajimandi.pjb.util.NumberToWordsConverter;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reusable PDF generation template for the Farmer Mandi Settlement Bill.
 * Uses clean A4 layout, white background, crisp dark-green accents, English labels,
 * bilingual Commodity & Category formatting ("English Name (Marathi Name)"),
 * transparent Dalal Commission & Expense breakdown, and prominent Final Net Payable.
 */
public class FarmerBillPdfService {

    private static final Logger LOGGER = Logger.getLogger(FarmerBillPdfService.class.getName());

    private static final Color GREEN_DARK = PdfFormattingUtil.COLOR_PRIMARY_DARK;
    private static final Color GREEN_ACCENT = PdfFormattingUtil.COLOR_PRIMARY;
    private static final Color GREEN_SOFT_BG = PdfFormattingUtil.COLOR_PRIMARY_SOFT;
    private static final Color GREEN_BORDER = PdfFormattingUtil.COLOR_PRIMARY_BORDER;
    private static final Color SLATE_TEXT = PdfFormattingUtil.COLOR_TEXT_MAIN;
    private static final Color SLATE_MUTED = PdfFormattingUtil.COLOR_TEXT_MUTED;
    private static final Color BORDER_SLATE = PdfFormattingUtil.COLOR_BORDER;
    private static final Color ROW_ALT = PdfFormattingUtil.COLOR_ROW_ALT;
    private static final Color WHITE = PdfFormattingUtil.COLOR_WHITE;

    private static final Font FONT_SHOP_TITLE = new Font(PdfFormattingUtil.BOLD_FONT, 19f, Font.BOLD, GREEN_DARK);
    private static final Font FONT_SHOP_META = new Font(PdfFormattingUtil.BASE_FONT, 9.5f, Font.NORMAL, SLATE_MUTED);
    private static final Font FONT_DOC_BADGE = new Font(PdfFormattingUtil.BOLD_FONT, 11.5f, Font.BOLD, WHITE);
    private static final Font FONT_META_LABEL = new Font(PdfFormattingUtil.BOLD_FONT, 9.5f, Font.BOLD, SLATE_MUTED);
    private static final Font FONT_META_VALUE = new Font(PdfFormattingUtil.BOLD_FONT, 10f, Font.BOLD, SLATE_TEXT);
    private static final Font FONT_SECTION_HEAD = new Font(PdfFormattingUtil.BOLD_FONT, 10.5f, Font.BOLD, GREEN_DARK);

    private static final Font FONT_TBL_HEAD = new Font(PdfFormattingUtil.BOLD_FONT, 9f, Font.BOLD, WHITE);
    private static final Font FONT_TBL_CELL = new Font(PdfFormattingUtil.BASE_FONT, 9.5f, Font.NORMAL, SLATE_TEXT);
    private static final Font FONT_TBL_CELL_BOLD = new Font(PdfFormattingUtil.BOLD_FONT, 9.5f, Font.BOLD, SLATE_TEXT);

    private static final Font FONT_SUMMARY_LABEL = new Font(PdfFormattingUtil.BASE_FONT, 9.5f, Font.NORMAL, SLATE_TEXT);
    private static final Font FONT_SUMMARY_BOLD = new Font(PdfFormattingUtil.BOLD_FONT, 10f, Font.BOLD, SLATE_TEXT);
    private static final Font FONT_DEDUCTION_TOTAL = new Font(PdfFormattingUtil.BOLD_FONT, 10f, Font.BOLD, PdfFormattingUtil.COLOR_DANGER);
    private static final Font FONT_NET_LABEL = new Font(PdfFormattingUtil.BOLD_FONT, 12f, Font.BOLD, GREEN_DARK);
    private static final Font FONT_NET_VALUE = new Font(PdfFormattingUtil.BOLD_FONT, 16f, Font.BOLD, GREEN_DARK);

    private static final Font FONT_WORDS = new Font(PdfFormattingUtil.BASE_FONT, 9.5f, Font.ITALIC, SLATE_TEXT);
    private static final Font FONT_NOTE = new Font(PdfFormattingUtil.BASE_FONT, 8.5f, Font.NORMAL, SLATE_MUTED);
    private static final Font FONT_SIGN = new Font(PdfFormattingUtil.BOLD_FONT, 9.5f, Font.BOLD, SLATE_TEXT);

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
        Document document = new Document(PageSize.A4, 28f, 28f, 28f, 34f);
        PdfWriter writer = PdfWriter.getInstance(document, out);

        String shopName = resolveShopName(settings);
        String docTitle = "Farmer Settlement Bill #" + (bill.getBillNo() != null ? bill.getBillNo() : "");
        writer.setPageEvent(new PdfHeaderFooterPageEvent(docTitle, shopName));

        document.open();
        try {
            // 1. Header Section: Shop Name, Address, Contact, Bill No & Date
            document.add(buildHeaderSection(bill, settings, shopName));

            // 2. Farmer Information Section
            document.add(buildFarmerInfoSection(bill));

            // 3. Produce & Auction Details Table
            Paragraph prodTitle = PdfFormattingUtil.createMixedParagraph("Produce Auction Details", FONT_SECTION_HEAD);
            prodTitle.setSpacingBefore(4f);
            prodTitle.setSpacingAfter(5f);
            document.add(prodTitle);
            document.add(buildCommodityDetailsTable(bill));

            // 4. Financial Summary & Deductions + Amount in Words
            document.add(buildSummaryAndDeductionsSection(bill));

            // 5. Signatures Section
            document.add(buildSignaturesSection(shopName));
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private String resolveShopName(ShopSettings settings) {
        if (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank()) {
            return settings.getShopName().trim();
        }
        return "PADMAKAR JAIRAMSA BANARASE";
    }

    private PdfPTable buildHeaderSection(FarmerBill bill, ShopSettings settings, String shopName) throws DocumentException {
        PdfPTable header = new PdfPTable(2);
        header.setWidthPercentage(100);
        header.setWidths(new float[]{64f, 36f});
        header.setSpacingAfter(10f);

        // Left: Shop Branding
        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(Rectangle.BOTTOM);
        leftCell.setBorderColor(GREEN_ACCENT);
        leftCell.setBorderWidth(2f);
        leftCell.setPaddingBottom(10f);
        leftCell.setPaddingLeft(0f);
        leftCell.setPaddingRight(8f);
        leftCell.setBackgroundColor(WHITE);

        Paragraph pShop = PdfFormattingUtil.createMixedParagraph(shopName.toUpperCase(), FONT_SHOP_TITLE);
        pShop.setSpacingAfter(2f);
        leftCell.addElement(pShop);

        String ownerLine = (settings != null && settings.getOwnerName() != null && !settings.getOwnerName().isBlank())
                ? "Proprietor: " + settings.getOwnerName().trim() + "  |  Mandi Commission Agent & Dalal"
                : "Mandi Commission Agent & Dalal";
        Paragraph pOwner = PdfFormattingUtil.createMixedParagraph(ownerLine, FONT_SHOP_META);
        pOwner.setSpacingAfter(2f);
        leftCell.addElement(pOwner);

        String shopNoRaw = (settings != null && settings.getShopNumber() != null) ? settings.getShopNumber().trim() : "";
        String address = (settings != null && settings.getAddress() != null && !settings.getAddress().isBlank())
                ? settings.getAddress().trim()
                : "APMC Vegetable Market Yard";
        String fullAddress = (!shopNoRaw.isEmpty() && !address.toLowerCase().contains(shopNoRaw.toLowerCase()))
                ? shopNoRaw + ", " + address
                : address;
        Paragraph pAddr = PdfFormattingUtil.createMixedParagraph("Address: " + fullAddress, FONT_SHOP_META);
        pAddr.setSpacingAfter(2f);
        leftCell.addElement(pAddr);

        String contact = (settings != null && settings.getMobile() != null && !settings.getMobile().isBlank())
                ? settings.getMobile().trim()
                : "-";
        Paragraph pMobile = PdfFormattingUtil.createMixedParagraph("Contact Number: " + contact, FONT_SHOP_META);
        leftCell.addElement(pMobile);

        // Right: Document Badge + Bill No & Bill Date
        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(Rectangle.BOTTOM);
        rightCell.setBorderColor(GREEN_ACCENT);
        rightCell.setBorderWidth(2f);
        rightCell.setPaddingBottom(10f);
        rightCell.setPaddingLeft(8f);
        rightCell.setPaddingRight(0f);
        rightCell.setVerticalAlignment(Element.ALIGN_TOP);
        rightCell.setBackgroundColor(WHITE);

        PdfPTable badge = new PdfPTable(1);
        badge.setWidthPercentage(100);
        PdfPCell badgeCell = new PdfPCell(PdfFormattingUtil.createMixedPhrase("FARMER SETTLEMENT BILL", FONT_DOC_BADGE));
        badgeCell.setBackgroundColor(GREEN_DARK);
        badgeCell.setBorder(Rectangle.NO_BORDER);
        badgeCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        badgeCell.setPaddingTop(6f);
        badgeCell.setPaddingBottom(6f);
        badge.addCell(badgeCell);
        rightCell.addElement(badge);

        PdfPTable billMeta = new PdfPTable(2);
        billMeta.setWidthPercentage(100);
        billMeta.setWidths(new float[]{45f, 55f});
        billMeta.setSpacingBefore(6f);

        addCompactMetaRow(billMeta, "Bill Number:", bill.getBillNo() != null ? bill.getBillNo() : "-");
        addCompactMetaRow(billMeta, "Bill Date:", PdfFormattingUtil.formatDate(bill.getBillDate()));
        String statusText = bill.getStatus() != null ? bill.getStatus().toUpperCase() : "FINALIZED";
        addCompactMetaRow(billMeta, "Bill Status:", statusText);

        rightCell.addElement(billMeta);

        header.addCell(leftCell);
        header.addCell(rightCell);
        return header;
    }

    private void addCompactMetaRow(PdfPTable table, String label, String value) {
        PdfPCell l = new PdfPCell(PdfFormattingUtil.createMixedPhrase(label, FONT_META_LABEL));
        l.setBorder(Rectangle.NO_BORDER);
        l.setPaddingTop(2f);
        l.setPaddingBottom(2f);
        l.setHorizontalAlignment(Element.ALIGN_LEFT);

        PdfPCell v = new PdfPCell(PdfFormattingUtil.createMixedPhrase(value, FONT_META_VALUE));
        v.setBorder(Rectangle.NO_BORDER);
        v.setPaddingTop(2f);
        v.setPaddingBottom(2f);
        v.setHorizontalAlignment(Element.ALIGN_RIGHT);

        table.addCell(l);
        table.addCell(v);
    }

    private PdfPTable buildFarmerInfoSection(FarmerBill bill) throws DocumentException {
        PdfPTable card = new PdfPTable(3);
        card.setWidthPercentage(100);
        card.setWidths(new float[]{40f, 32f, 28f});
        card.setSpacingAfter(10f);

        String farmerName = (bill.getFarmerName() != null && !bill.getFarmerName().isBlank())
                ? bill.getFarmerName().trim() : "-";
        String village = (bill.getFarmerVillage() != null && !bill.getFarmerVillage().isBlank())
                ? bill.getFarmerVillage().trim() : "-";
        String mobile = (bill.getFarmerMobile() != null && !bill.getFarmerMobile().isBlank())
                ? bill.getFarmerMobile().trim() : "-";

        card.addCell(createFarmerInfoField("Farmer Name", farmerName));
        card.addCell(createFarmerInfoField("Village", village));
        card.addCell(createFarmerInfoField("Mobile Number", mobile));
        return card;
    }

    private PdfPCell createFarmerInfoField(String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(GREEN_SOFT_BG);
        cell.setBorderColor(GREEN_BORDER);
        cell.setBorderWidth(1f);
        cell.setPaddingTop(7f);
        cell.setPaddingBottom(7f);
        cell.setPaddingLeft(10f);
        cell.setPaddingRight(10f);

        Paragraph pLabel = PdfFormattingUtil.createMixedParagraph(label.toUpperCase(), new Font(PdfFormattingUtil.BOLD_FONT, 8f, Font.BOLD, GREEN_DARK));
        pLabel.setSpacingAfter(2f);
        cell.addElement(pLabel);

        Paragraph pValue = PdfFormattingUtil.createMixedParagraph(value, new Font(PdfFormattingUtil.BOLD_FONT, 10.5f, Font.BOLD, SLATE_TEXT));
        cell.addElement(pValue);
        return cell;
    }

    private PdfPTable buildCommodityDetailsTable(FarmerBill bill) throws DocumentException {
        // Columns: Sr. No., Commodity, Category, Bags, Net Weight (KG), Auction Rate per 10 KG, Total Amount
        PdfPTable table = new PdfPTable(7);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{6.5f, 24.5f, 17.5f, 7f, 14f, 15.5f, 15f});
        table.setSpacingAfter(12f);

        String[] headers = {
                "Sr. No.",
                "Commodity",
                "Category",
                "Bags",
                "Net Weight (KG)",
                "Auction Rate",
                "Total Amount"
        };
        int[] alignments = {
                Element.ALIGN_CENTER,
                Element.ALIGN_LEFT,
                Element.ALIGN_LEFT,
                Element.ALIGN_CENTER,
                Element.ALIGN_RIGHT,
                Element.ALIGN_RIGHT,
                Element.ALIGN_RIGHT
        };

        for (int i = 0; i < headers.length; i++) {
            PdfPCell hc = new PdfPCell(PdfFormattingUtil.createMixedPhrase(headers[i], FONT_TBL_HEAD));
            hc.setBackgroundColor(GREEN_DARK);
            hc.setBorderColor(GREEN_DARK);
            hc.setBorderWidth(1f);
            hc.setHorizontalAlignment(alignments[i]);
            hc.setVerticalAlignment(Element.ALIGN_MIDDLE);
            hc.setPaddingTop(7f);
            hc.setPaddingBottom(7f);
            hc.setPaddingLeft(5f);
            hc.setPaddingRight(5f);
            table.addCell(hc);
        }
        table.setHeaderRows(1);

        List<BillItem> items = bill.getItems();
        if (items == null || items.isEmpty()) {
            PdfPCell emptyCell = new PdfPCell(PdfFormattingUtil.createMixedPhrase("No commodity items recorded on this bill.", FONT_TBL_CELL));
            emptyCell.setColspan(7);
            emptyCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            emptyCell.setPadding(14f);
            emptyCell.setBorderColor(BORDER_SLATE);
            emptyCell.setBackgroundColor(ROW_ALT);
            table.addCell(emptyCell);
        } else {
            int sr = 1;
            int totalBags = 0;
            BigDecimal totalWeight = BigDecimal.ZERO;

            for (BillItem item : items) {
                if (item == null) {
                    continue;
                }
                boolean alt = (sr % 2 == 0);
                Color bg = alt ? ROW_ALT : WHITE;

                String commodityDisplay = BilingualNameFormatter.format(item.getCommodityName(), item.getCommodityLocalName());
                if (commodityDisplay.isEmpty()) {
                    commodityDisplay = "Commodity #" + item.getCommodityId();
                }

                String categoryDisplay = BilingualNameFormatter.format(item.getCategoryName(), item.getCategoryMarathiName());
                if (categoryDisplay.isEmpty()) {
                    categoryDisplay = "-";
                }

                String bagsStr = String.valueOf(item.getBagCount());
                BigDecimal weightVal = item.getNetWeightKg() != null ? item.getNetWeightKg() : BigDecimal.ZERO;
                String weightStr = (item.getRateUnitEnum() == com.bajimandi.pjb.model.RateUnit.PER_BAG
                        && weightVal.compareTo(BigDecimal.ZERO) <= 0)
                        ? "-"
                        : String.format("%.3f", weightVal.doubleValue());
                String rateStr = PdfFormattingUtil.formatRupees(item.getRatePer10kg())
                        + " " + item.getRateUnitEnum().getShortSuffix();
                String totalStr = PdfFormattingUtil.formatRupees(item.getLineTotal());

                table.addCell(createBodyCell(String.valueOf(sr++), Element.ALIGN_CENTER, bg, FONT_TBL_CELL));
                table.addCell(createBodyCell(commodityDisplay, Element.ALIGN_LEFT, bg, FONT_TBL_CELL));
                table.addCell(createBodyCell(categoryDisplay, Element.ALIGN_LEFT, bg, FONT_TBL_CELL));
                table.addCell(createBodyCell(bagsStr, Element.ALIGN_CENTER, bg, FONT_TBL_CELL));
                table.addCell(createBodyCell(weightStr, Element.ALIGN_RIGHT, bg, FONT_TBL_CELL));
                table.addCell(createBodyCell(rateStr, Element.ALIGN_RIGHT, bg, FONT_TBL_CELL));
                table.addCell(createBodyCell(totalStr, Element.ALIGN_RIGHT, bg, FONT_TBL_CELL_BOLD));

                totalBags += item.getBagCount();
                if (item.getNetWeightKg() != null) {
                    totalWeight = totalWeight.add(item.getNetWeightKg());
                }
            }

            // Produce Subtotal Row
            PdfPCell subLabel = createTotalRowCell("Gross Commodity Sales Total", Element.ALIGN_RIGHT, GREEN_SOFT_BG, FONT_TBL_CELL_BOLD);
            subLabel.setColspan(3);
            table.addCell(subLabel);
            table.addCell(createTotalRowCell(String.valueOf(totalBags), Element.ALIGN_CENTER, GREEN_SOFT_BG, FONT_TBL_CELL_BOLD));
            table.addCell(createTotalRowCell(String.format("%.3f", totalWeight.doubleValue()), Element.ALIGN_RIGHT, GREEN_SOFT_BG, FONT_TBL_CELL_BOLD));
            table.addCell(createTotalRowCell("-", Element.ALIGN_CENTER, GREEN_SOFT_BG, FONT_TBL_CELL));
            table.addCell(createTotalRowCell(PdfFormattingUtil.formatRupees(bill.getGrossTotal()), Element.ALIGN_RIGHT, GREEN_SOFT_BG, FONT_TBL_CELL_BOLD));
        }

        return table;
    }

    private PdfPTable buildSummaryAndDeductionsSection(FarmerBill bill) throws DocumentException {
        PdfPTable container = new PdfPTable(2);
        container.setWidthPercentage(100);
        container.setWidths(new float[]{47f, 53f});
        container.setSpacingAfter(14f);

        // --- Left Box: Net Payable in Words & Bill Notes ---
        PdfPCell leftBox = new PdfPCell();
        leftBox.setBackgroundColor(WHITE);
        leftBox.setBorderColor(BORDER_SLATE);
        leftBox.setBorderWidth(1f);
        leftBox.setPadding(10f);
        leftBox.setVerticalAlignment(Element.ALIGN_TOP);

        Paragraph wordsHead = PdfFormattingUtil.createMixedParagraph("NET PAYABLE AMOUNT IN WORDS", new Font(PdfFormattingUtil.BOLD_FONT, 8.5f, Font.BOLD, GREEN_DARK));
        wordsHead.setSpacingAfter(4f);
        leftBox.addElement(wordsHead);

        BigDecimal netPayable = bill.getNetPayable() != null ? bill.getNetPayable() : BigDecimal.ZERO;
        String words = NumberToWordsConverter.convertToIndianCurrencyWords(netPayable);
        Paragraph pWords = PdfFormattingUtil.createMixedParagraph(words, FONT_WORDS);
        pWords.setSpacingAfter(10f);
        leftBox.addElement(pWords);

        // Expense notes breakdown if any individual rows have remarks
        List<String> expenseNotes = collectExpenseRemarks(bill.getExpenses());
        if (!expenseNotes.isEmpty()) {
            Paragraph expNotesHead = PdfFormattingUtil.createMixedParagraph("DEDUCTION NOTES", new Font(PdfFormattingUtil.BOLD_FONT, 8.5f, Font.BOLD, SLATE_MUTED));
            expNotesHead.setSpacingAfter(2f);
            leftBox.addElement(expNotesHead);
            for (String note : expenseNotes) {
                Paragraph pExpNote = PdfFormattingUtil.createMixedParagraph("• " + note, FONT_NOTE);
                leftBox.addElement(pExpNote);
            }
        }

        if (bill.getNotes() != null && !bill.getNotes().isBlank()) {
            Paragraph billNotesHead = PdfFormattingUtil.createMixedParagraph("BILL REMARKS", new Font(PdfFormattingUtil.BOLD_FONT, 8.5f, Font.BOLD, SLATE_MUTED));
            billNotesHead.setSpacingBefore(6f);
            billNotesHead.setSpacingAfter(2f);
            leftBox.addElement(billNotesHead);
            leftBox.addElement(PdfFormattingUtil.createMixedParagraph(bill.getNotes().trim(), FONT_NOTE));
        }

        Paragraph termsHead = PdfFormattingUtil.createMixedParagraph("SETTLEMENT NOTICE", new Font(PdfFormattingUtil.BOLD_FONT, 8.5f, Font.BOLD, SLATE_MUTED));
        termsHead.setSpacingBefore(8f);
        termsHead.setSpacingAfter(2f);
        leftBox.addElement(termsHead);
        leftBox.addElement(PdfFormattingUtil.createMixedParagraph(
                "Settled as per APMC Mandi auction norms. Please verify produce weights and rates immediately. Empty bags, crates, and baskets are non-returnable unless agreed separately.",
                FONT_NOTE));

        // --- Right Box: Financial Summary Table ---
        PdfPCell rightBox = new PdfPCell();
        rightBox.setBackgroundColor(WHITE);
        rightBox.setBorderColor(GREEN_ACCENT);
        rightBox.setBorderWidth(1f);
        rightBox.setPadding(0f);

        PdfPTable finTable = new PdfPTable(2);
        finTable.setWidthPercentage(100);
        finTable.setWidths(new float[]{60f, 40f});

        // Header strip for Financial Summary
        PdfPCell sumHead = new PdfPCell(PdfFormattingUtil.createMixedPhrase("FINANCIAL SUMMARY & DEDUCTIONS", FONT_TBL_HEAD));
        sumHead.setColspan(2);
        sumHead.setBackgroundColor(GREEN_DARK);
        sumHead.setBorder(Rectangle.NO_BORDER);
        sumHead.setPaddingTop(6f);
        sumHead.setPaddingBottom(6f);
        sumHead.setPaddingLeft(8f);
        finTable.addCell(sumHead);

        BigDecimal grossTotal = bill.getGrossTotal() != null ? bill.getGrossTotal() : BigDecimal.ZERO;
        BigDecimal commPct = bill.getCommissionPercentage() != null ? bill.getCommissionPercentage() : BigDecimal.ZERO;
        BigDecimal commAmt = bill.getCommissionAmount() != null ? bill.getCommissionAmount() : BigDecimal.ZERO;

        // Categorize itemized expenses cleanly
        ExpenseBuckets buckets = bucketizeExpenses(bill.getExpenses());

        BigDecimal totalDeductions = bill.getExpenseTotal() != null
                ? bill.getExpenseTotal()
                : commAmt.add(buckets.totalOther()).setScale(2, RoundingMode.HALF_UP);

        // 1. Gross Commodity Sales
        addSummaryRow(finTable, "Gross Commodity Sales", PdfFormattingUtil.formatRupees(grossTotal), FONT_SUMMARY_BOLD, FONT_SUMMARY_BOLD, GREEN_SOFT_BG);

        // 2. Dalal Commission (%) and Amount
        String pctStr = commPct.stripTrailingZeros().toPlainString() + "%";
        addSummaryRow(finTable, "Dalal Commission (%)", pctStr, FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, WHITE);
        addSummaryRow(finTable, "Commission Amount (" + pctStr + ")", PdfFormattingUtil.formatRupees(commAmt), FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, ROW_ALT);

        // 3. Standard Mandi Deductions
        addSummaryRow(finTable, "Hamali", PdfFormattingUtil.formatRupees(buckets.hamali), FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, WHITE);
        addSummaryRow(finTable, "Vehicle Rent", PdfFormattingUtil.formatRupees(buckets.vehicleRent), FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, ROW_ALT);
        addSummaryRow(finTable, "Mapai", PdfFormattingUtil.formatRupees(buckets.mapai), FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, WHITE);
        addSummaryRow(finTable, "Vehicle Slip", PdfFormattingUtil.formatRupees(buckets.vehicleSlip), FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, ROW_ALT);
        addSummaryRow(finTable, "Other Expenses", PdfFormattingUtil.formatRupees(buckets.otherExpenses), FONT_SUMMARY_LABEL, FONT_SUMMARY_LABEL, WHITE);

        // 4. Total Deductions
        addSummaryRow(finTable, "Total Deductions", "- " + PdfFormattingUtil.formatRupees(totalDeductions), FONT_DEDUCTION_TOTAL, FONT_DEDUCTION_TOTAL, PdfFormattingUtil.COLOR_DANGER_BG);

        // 5. Final Net Payable (Most Prominent Figure)
        PdfPCell netLabelCell = new PdfPCell(PdfFormattingUtil.createMixedPhrase("FINAL NET PAYABLE", FONT_NET_LABEL));
        netLabelCell.setBackgroundColor(GREEN_SOFT_BG);
        netLabelCell.setBorder(Rectangle.TOP);
        netLabelCell.setBorderColor(GREEN_DARK);
        netLabelCell.setBorderWidthTop(2f);
        netLabelCell.setPaddingTop(9f);
        netLabelCell.setPaddingBottom(9f);
        netLabelCell.setPaddingLeft(8f);
        netLabelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        PdfPCell netValCell = new PdfPCell(PdfFormattingUtil.createMixedPhrase(PdfFormattingUtil.formatRupees(netPayable), FONT_NET_VALUE));
        netValCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        netValCell.setBackgroundColor(GREEN_SOFT_BG);
        netValCell.setBorder(Rectangle.TOP);
        netValCell.setBorderColor(GREEN_DARK);
        netValCell.setBorderWidthTop(2f);
        netValCell.setPaddingTop(9f);
        netValCell.setPaddingBottom(9f);
        netValCell.setPaddingRight(8f);
        netValCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        finTable.addCell(netLabelCell);
        finTable.addCell(netValCell);

        rightBox.addElement(finTable);

        container.addCell(leftBox);
        container.addCell(rightBox);
        return container;
    }

    private PdfPTable buildSignaturesSection(String shopName) throws DocumentException {
        PdfPTable signTable = new PdfPTable(2);
        signTable.setWidthPercentage(100);
        signTable.setWidths(new float[]{50f, 50f});
        signTable.setSpacingBefore(18f);

        PdfPCell farmerCell = new PdfPCell();
        farmerCell.setBorder(Rectangle.NO_BORDER);
        farmerCell.setPaddingTop(14f);
        farmerCell.addElement(PdfFormattingUtil.createMixedParagraph("____________________________________", FONT_TBL_CELL));
        farmerCell.addElement(PdfFormattingUtil.createMixedParagraph("Farmer / Seller Signature", FONT_SIGN));

        PdfPCell dalalCell = new PdfPCell();
        dalalCell.setBorder(Rectangle.NO_BORDER);
        dalalCell.setPaddingTop(14f);
        Paragraph pLine = PdfFormattingUtil.createMixedParagraph("____________________________________", FONT_TBL_CELL);
        pLine.setAlignment(Element.ALIGN_RIGHT);
        dalalCell.addElement(pLine);

        Paragraph pFor = PdfFormattingUtil.createMixedParagraph("For: " + shopName, FONT_SIGN);
        pFor.setAlignment(Element.ALIGN_RIGHT);
        dalalCell.addElement(pFor);

        Paragraph pAuth = PdfFormattingUtil.createMixedParagraph("Authorized Signatory", FONT_NOTE);
        pAuth.setAlignment(Element.ALIGN_RIGHT);
        dalalCell.addElement(pAuth);

        signTable.addCell(farmerCell);
        signTable.addCell(dalalCell);
        return signTable;
    }

    private void addSummaryRow(PdfPTable table, String label, String value, Font labelFont, Font valFont, Color bg) {
        PdfPCell l = new PdfPCell(PdfFormattingUtil.createMixedPhrase(label, labelFont));
        l.setBackgroundColor(bg);
        l.setBorder(Rectangle.BOTTOM);
        l.setBorderColor(PdfFormattingUtil.COLOR_BORDER_LIGHT);
        l.setBorderWidthBottom(0.5f);
        l.setPaddingTop(5f);
        l.setPaddingBottom(5f);
        l.setPaddingLeft(8f);
        l.setPaddingRight(4f);
        l.setVerticalAlignment(Element.ALIGN_MIDDLE);

        PdfPCell v = new PdfPCell(PdfFormattingUtil.createMixedPhrase(value, valFont));
        v.setBackgroundColor(bg);
        v.setHorizontalAlignment(Element.ALIGN_RIGHT);
        v.setBorder(Rectangle.BOTTOM);
        v.setBorderColor(PdfFormattingUtil.COLOR_BORDER_LIGHT);
        v.setBorderWidthBottom(0.5f);
        v.setPaddingTop(5f);
        v.setPaddingBottom(5f);
        v.setPaddingLeft(4f);
        v.setPaddingRight(8f);
        v.setVerticalAlignment(Element.ALIGN_MIDDLE);

        table.addCell(l);
        table.addCell(v);
    }

    private PdfPCell createBodyCell(String text, int alignment, Color bg, Font font) {
        PdfPCell cell = new PdfPCell(PdfFormattingUtil.createMixedPhrase(text != null ? text : "", font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(bg);
        cell.setBorderColor(BORDER_SLATE);
        cell.setBorderWidth(0.5f);
        cell.setPaddingTop(6f);
        cell.setPaddingBottom(6f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
        return cell;
    }

    private PdfPCell createTotalRowCell(String text, int alignment, Color bg, Font font) {
        PdfPCell cell = new PdfPCell(PdfFormattingUtil.createMixedPhrase(text != null ? text : "", font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(bg);
        cell.setBorderColor(GREEN_ACCENT);
        cell.setBorderWidthTop(1f);
        cell.setBorderWidthBottom(1.2f);
        cell.setBorderWidthLeft(0.5f);
        cell.setBorderWidthRight(0.5f);
        cell.setPaddingTop(6f);
        cell.setPaddingBottom(6f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
        return cell;
    }

    private List<String> collectExpenseRemarks(List<BillExpense> expenses) {
        List<String> notes = new ArrayList<>();
        if (expenses == null) return notes;
        for (BillExpense exp : expenses) {
            if (exp != null && exp.getDescription() != null && !exp.getDescription().isBlank()) {
                String cat = exp.getCategoryName() != null ? exp.getCategoryName() : "Expense";
                notes.add(cat + ": " + exp.getDescription().trim() + " (" + PdfFormattingUtil.formatRupees(exp.getAmount()) + ")");
            }
        }
        return notes;
    }

    private ExpenseBuckets bucketizeExpenses(List<BillExpense> expenses) {
        ExpenseBuckets b = new ExpenseBuckets();
        if (expenses == null) return b;

        for (BillExpense exp : expenses) {
            if (exp == null || exp.getAmount() == null) continue;
            BigDecimal amt = exp.getAmount();
            String name = (exp.getCategoryName() != null ? exp.getCategoryName() : "").toLowerCase();
            String marathi = (exp.getCategoryMarathiName() != null ? exp.getCategoryMarathiName() : "").toLowerCase();

            if (name.contains("hamali") || marathi.contains("हमाली")) {
                b.hamali = b.hamali.add(amt);
            } else if (name.contains("rent") || name.contains("freight") || name.contains("bhade")
                    || marathi.contains("भाडे") || marathi.contains("वाहतूक")) {
                b.vehicleRent = b.vehicleRent.add(amt);
            } else if (name.contains("mapai") || name.contains("weigh") || name.contains("tolai")
                    || marathi.contains("मपाई") || marathi.contains("मापाई") || marathi.contains("तोल")) {
                b.mapai = b.mapai.add(amt);
            } else if (name.contains("slip") || name.contains("chitthi") || name.contains("cess")
                    || marathi.contains("चिठ्ठी") || marathi.contains("पावती")) {
                b.vehicleSlip = b.vehicleSlip.add(amt);
            } else {
                b.otherExpenses = b.otherExpenses.add(amt);
            }
        }
        return b;
    }

    private static final class ExpenseBuckets {
        BigDecimal hamali = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal vehicleRent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal mapai = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal vehicleSlip = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal otherExpenses = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalOther() {
            return hamali.add(vehicleRent).add(mapai).add(vehicleSlip).add(otherExpenses)
                    .setScale(2, RoundingMode.HALF_UP);
        }
    }
}
