package com.bajimandi.pjb.service.pdf;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.time.LocalDateTime;

/**
 * OpenPDF page event listener that renders running page numbers (Page X of Y),
 * generation timestamps, and confidential accounting footers.
 */
public class PdfHeaderFooterPageEvent extends PdfPageEventHelper {

    private final String documentTitle;
    private final String shopName;
    private final LocalDateTime generatedTime;
    private PdfTemplate totalPagesTemplate;
    private BaseFont baseFont;

    public PdfHeaderFooterPageEvent(String documentTitle, String shopName) {
        this.documentTitle = documentTitle != null ? documentTitle : "Report";
        this.shopName = shopName != null ? shopName : "Bajimandi Dalal Management System";
        this.generatedTime = LocalDateTime.now();
    }

    @Override
    public void onOpenDocument(PdfWriter writer, Document document) {
        try {
            baseFont = PdfFormattingUtil.FONT_FOOTER.getBaseFont();
            if (baseFont == null) {
                baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            }
            totalPagesTemplate = writer.getDirectContent().createTemplate(30, 16);
        } catch (Exception e) {
            try {
                baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
        if (baseFont == null) {
            return;
        }
        PdfContentByte cb = writer.getDirectContent();
        int pageNumber = writer.getPageNumber();

        // 1. Running Header for pages > 1
        if (pageNumber > 1) {
            // Use mixed Latin + Devanagari rendering so Marathi shop/document names render cleanly
            Phrase leftHeaderPhrase = PdfFormattingUtil.createMixedPhrase(
                    shopName != null ? shopName : "", PdfFormattingUtil.FONT_FOOTER);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, leftHeaderPhrase,
                    document.left(), document.top() + 10, 0);

            Phrase rightHeaderPhrase = PdfFormattingUtil.createMixedPhrase(
                    documentTitle != null ? documentTitle : "", PdfFormattingUtil.FONT_FOOTER);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, rightHeaderPhrase,
                    document.right(), document.top() + 10, 0);

            // Header separator line
            cb.setLineWidth(0.5f);
            cb.setColorStroke(PdfFormattingUtil.COLOR_BORDER_LIGHT);
            cb.moveTo(document.left(), document.top() + 6);
            cb.lineTo(document.right(), document.top() + 6);
            cb.stroke();
        }

        // 2. Footer separator line
        cb.setLineWidth(0.5f);
        cb.setColorStroke(PdfFormattingUtil.COLOR_BORDER_LIGHT);
        cb.moveTo(document.left(), document.bottom() - 10);
        cb.lineTo(document.right(), document.bottom() - 10);
        cb.stroke();

        // 3. Footer text
        cb.beginText();
        cb.setFontAndSize(baseFont, 7.5f);
        cb.setColorFill(PdfFormattingUtil.COLOR_TEXT_MUTED);

        // Left: Timestamp
        String leftFooter = "Generated: " + PdfFormattingUtil.formatDateTime(generatedTime);
        cb.showTextAligned(PdfContentByte.ALIGN_LEFT, leftFooter, document.left(), document.bottom() - 22, 0);

        // Center: Internal classification
        cb.showTextAligned(PdfContentByte.ALIGN_CENTER, "Internal Mandi Dalal Accounting Record",
                (document.left() + document.right()) / 2, document.bottom() - 22, 0);

        // Right: Page number
        String pageText = "Page " + pageNumber + " of ";
        float textWidth = baseFont.getWidthPoint(pageText, 7.5f);
        cb.showTextAligned(PdfContentByte.ALIGN_RIGHT, pageText, document.right() - 12, document.bottom() - 22, 0);
        cb.endText();

        // Total pages template position
        if (totalPagesTemplate != null) {
            cb.addTemplate(totalPagesTemplate, document.right() - 10, document.bottom() - 22);
        }
    }

    @Override
    public void onCloseDocument(PdfWriter writer, Document document) {
        if (totalPagesTemplate != null && baseFont != null) {
            totalPagesTemplate.beginText();
            totalPagesTemplate.setFontAndSize(baseFont, 7.5f);
            totalPagesTemplate.setColorFill(PdfFormattingUtil.COLOR_TEXT_MUTED);
            totalPagesTemplate.showText(String.valueOf(writer.getPageNumber() - 1));
            totalPagesTemplate.endText();
        }
    }
}

