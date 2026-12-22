package com.bajimandi.pjb.service.pdf;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.math.BigDecimal;

/**
 * Fluent builder for creating uniform, bordered, and page-break-safe PdfPTables.
 */
public class PdfTableBuilder {

    private final PdfPTable table;
    private final int columnCount;
    private int currentRowIndex = 0;

    public PdfTableBuilder(float[] columnWidths) {
        this.columnCount = columnWidths.length;
        this.table = new PdfPTable(columnWidths);
        this.table.setWidthPercentage(100);
        this.table.setSpacingBefore(4f);
        this.table.setSpacingAfter(8f);
    }

    public static PdfTableBuilder create(float... columnWidths) {
        return new PdfTableBuilder(columnWidths);
    }

    public PdfTableBuilder addHeaders(String... headerTitles) {
        for (String title : headerTitles) {
            table.addCell(PdfFormattingUtil.createHeaderCell(title, Element.ALIGN_CENTER));
        }
        table.setHeaderRows(1);
        return this;
    }

    public PdfTableBuilder addHeadersWithAlignments(String[] titles, int[] alignments) {
        for (int i = 0; i < titles.length; i++) {
            int align = (alignments != null && i < alignments.length) ? alignments[i] : Element.ALIGN_CENTER;
            table.addCell(PdfFormattingUtil.createHeaderCell(titles[i], align));
        }
        table.setHeaderRows(1);
        return this;
    }

    public PdfTableBuilder addRow(String... values) {
        boolean alt = (currentRowIndex % 2 == 1);
        for (String val : values) {
            table.addCell(PdfFormattingUtil.createCell(val, Element.ALIGN_LEFT, alt));
        }
        currentRowIndex++;
        return this;
    }

    public PdfTableBuilder addCustomRow(PdfPCell... cells) {
        for (PdfPCell cell : cells) {
            table.addCell(cell);
        }
        currentRowIndex++;
        return this;
    }

    public PdfTableBuilder addEmptyNotice(String notice) {
        PdfPCell cell = new PdfPCell(PdfFormattingUtil.createMixedPhrase(notice, PdfFormattingUtil.FONT_SUBTITLE));
        cell.setColspan(columnCount);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(12f);
        cell.setBackgroundColor(PdfFormattingUtil.COLOR_ROW_ALT);
        cell.setBorderColor(PdfFormattingUtil.COLOR_BORDER_LIGHT);
        table.addCell(cell);
        return this;
    }

    public PdfTableBuilder addSummaryRow(String label, int labelColspan, BigDecimal amount) {
        PdfPCell labelCell = PdfFormattingUtil.createTotalCell(label, PdfFormattingUtil.FONT_TABLE_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
        labelCell.setColspan(labelColspan);
        table.addCell(labelCell);

        PdfPCell valueCell = PdfFormattingUtil.createTotalCell(PdfFormattingUtil.formatRupees(amount), PdfFormattingUtil.FONT_TABLE_AMOUNT_BOLD, Element.ALIGN_RIGHT, PdfFormattingUtil.COLOR_ROW_ALT);
        int remColspan = columnCount - labelColspan;
        if (remColspan > 1) {
            valueCell.setColspan(remColspan);
        }
        table.addCell(valueCell);
        return this;
    }

    public boolean isAlternate() {
        return currentRowIndex % 2 == 1;
    }

    public void incrementRow() {
        currentRowIndex++;
    }

    public PdfPTable build() {
        return table;
    }
}

