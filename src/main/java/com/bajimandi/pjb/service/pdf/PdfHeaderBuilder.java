package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.model.ShopSettings;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;


/**
 * Reusable builder for generating standard Mandi Shop headers, report titles,
 * and party information cards in OpenPDF documents.
 */
public final class PdfHeaderBuilder {

    private PdfHeaderBuilder() {
        // Prevent instantiation
    }

    /**
     * Builds the top branding header block with the Dalal's shop information.
     *
     * @param settings Active ShopSettings.
     * @return PdfPTable with shop identity.
     */
    public static PdfPTable buildShopHeader(ShopSettings settings) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(8f);

        String shopName = (settings != null && settings.getShopName() != null && !settings.getShopName().isBlank())
                ? settings.getShopName()
                : "PADMAKAR JAIRAMSA BANARASE";

        String ownerName = (settings != null && settings.getOwnerName() != null && !settings.getOwnerName().isBlank())
                ? settings.getOwnerName()
                : "Padmakar Jairamsa Banarase";

        String shopNo = (settings != null && settings.getShopNumber() != null && !settings.getShopNumber().isBlank())
                ? "Shop No: " + settings.getShopNumber()
                : "Mandi Commission Agent & Dalal";

        String address = (settings != null && settings.getAddress() != null && !settings.getAddress().isBlank())
                ? settings.getAddress()
                : "Agricultural Produce Market Committee (APMC), Mandi Yard";

        String mobile = (settings != null && settings.getMobile() != null && !settings.getMobile().isBlank())
                ? "Mobile: " + settings.getMobile()
                : "";

        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph pShop = PdfFormattingUtil.createMixedParagraph(shopName, PdfFormattingUtil.FONT_SHOP_NAME);
        pShop.setAlignment(Element.ALIGN_CENTER);
        pShop.setSpacingAfter(2f);
        cell.addElement(pShop);

        Paragraph pSub = PdfFormattingUtil.createMixedParagraph(ownerName + " • " + shopNo, PdfFormattingUtil.FONT_SUBTITLE);
        pSub.setAlignment(Element.ALIGN_CENTER);
        pSub.setSpacingAfter(2f);
        cell.addElement(pSub);

        String addressLine = address + (mobile.isEmpty() ? "" : " • " + mobile);
        Paragraph pAddr = PdfFormattingUtil.createMixedParagraph(addressLine, PdfFormattingUtil.FONT_SUBTITLE);
        pAddr.setAlignment(Element.ALIGN_CENTER);
        pAddr.setSpacingAfter(6f);
        cell.addElement(pAddr);

        table.addCell(cell);
        return table;
    }

    /**
     * Builds a report title banner with date range and criteria subtitle.
     */
    public static PdfPTable buildReportTitleBanner(String title, String subtitle, String dateRangeText) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(10f);

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(PdfFormattingUtil.COLOR_ROW_ALT);
        cell.setBorderColor(PdfFormattingUtil.COLOR_BORDER);
        cell.setBorderWidth(1f);
        cell.setPadding(8f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Paragraph pTitle = new Paragraph(title, PdfFormattingUtil.FONT_TITLE);
        pTitle.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pTitle);

        if (subtitle != null && !subtitle.isBlank()) {
            Paragraph pSub = new Paragraph(subtitle, PdfFormattingUtil.FONT_SUBTITLE);
            pSub.setAlignment(Element.ALIGN_CENTER);
            pSub.setSpacingBefore(2f);
            cell.addElement(pSub);
        }

        if (dateRangeText != null && !dateRangeText.isBlank()) {
            Paragraph pDate = new Paragraph("Period: " + dateRangeText, PdfFormattingUtil.FONT_TABLE_BOLD);
            pDate.setAlignment(Element.ALIGN_CENTER);
            pDate.setSpacingBefore(3f);
            cell.addElement(pDate);
        }

        table.addCell(cell);
        return table;
    }

    /**
     * Builds a two-column party/bill info card table.
     */
    public static PdfPTable buildTwoColumnInfoCard(String leftHeader, String[] leftLines,
                                                   String rightHeader, String[] rightLines) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        try {
            table.setWidths(new float[]{50f, 50f});
        } catch (Exception ignored) {}
        table.setSpacingAfter(10f);

        // Left Cell
        PdfPCell leftCell = createInfoBox(leftHeader, leftLines);
        // Right Cell
        PdfPCell rightCell = createInfoBox(rightHeader, rightLines);

        table.addCell(leftCell);
        table.addCell(rightCell);
        return table;
    }

    private static PdfPCell createInfoBox(String header, String[] lines) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(PdfFormattingUtil.COLOR_ROW_ALT);
        cell.setBorderColor(PdfFormattingUtil.COLOR_BORDER);
        cell.setBorderWidth(0.5f);
        cell.setPadding(6f);

        Paragraph h = PdfFormattingUtil.createMixedParagraph(header, PdfFormattingUtil.FONT_SECTION_HEADER);
        h.setSpacingAfter(4f);
        cell.addElement(h);

        if (lines != null) {
            for (String line : lines) {
                if (line != null && !line.isBlank()) {
                    Paragraph p = PdfFormattingUtil.createMixedParagraph(line, PdfFormattingUtil.FONT_TABLE_REGULAR);
                    p.setLeading(12f);
                    cell.addElement(p);
                }
            }
        }
        return cell;
    }
}

