package com.bajimandi.pjb.service;

import com.bajimandi.pjb.service.pdf.PdfFormattingUtil;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfPCell;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PDF Formatting Utility Tests")
class PdfFormattingUtilTest {

    @Test
    @DisplayName("Should format Indian rupees correctly with prefix")
    void testFormatRupees() {
        String formatted = PdfFormattingUtil.formatRupees(new BigDecimal("1234567.50"));
        assertNotNull(formatted);
        assertTrue(formatted.contains("12,34,567.50"), "Should contain Indian grouped digits");
        assertTrue(formatted.startsWith("₹") || formatted.startsWith("Rs. "), "Should have ₹ or Rs. prefix");

        String zero = PdfFormattingUtil.formatRupees(BigDecimal.ZERO);
        assertTrue(zero.contains("0.00"));

        String nullVal = PdfFormattingUtil.formatRupees(null);
        assertTrue(nullVal.contains("0.00"));
    }

    @Test
    @DisplayName("Should format dates and datetimes in DD/MM/YYYY")
    void testFormatDates() {
        LocalDate date = LocalDate.of(2026, 11, 9);
        assertEquals("09/11/2026", PdfFormattingUtil.formatDate(date));
        assertEquals("-", PdfFormattingUtil.formatDate(null));

        LocalDateTime dt = LocalDateTime.of(2026, 11, 9, 14, 30);
        String formattedDt = PdfFormattingUtil.formatDateTime(dt);
        assertTrue(formattedDt.contains("09/11/2026"));
        assertEquals("-", PdfFormattingUtil.formatDateTime(null));
    }

    @Test
    @DisplayName("Should create standard table and amount cells")
    void testCreateCells() {
        PdfPCell textCell = PdfFormattingUtil.createCell("Test Content", Element.ALIGN_LEFT, false);
        assertNotNull(textCell);

        PdfPCell amountCell = PdfFormattingUtil.createAmountCell(new BigDecimal("4500.00"), true);
        assertNotNull(amountCell);
        assertEquals(Element.ALIGN_RIGHT, amountCell.getHorizontalAlignment());

        PdfPCell headerCell = PdfFormattingUtil.createHeaderCell("Header Title", Element.ALIGN_CENTER);
        assertNotNull(headerCell);
    }

    @Test
    @DisplayName("Should provide consistent color palette and font hierarchy")
    void testColorsAndFonts() {
        assertNotNull(PdfFormattingUtil.COLOR_PRIMARY);
        assertNotNull(PdfFormattingUtil.COLOR_DARK_BLUE);
        assertNotNull(PdfFormattingUtil.COLOR_ROW_ALT);
        assertNotNull(PdfFormattingUtil.FONT_TITLE);
        assertNotNull(PdfFormattingUtil.FONT_TABLE_HEADER);
        assertNotNull(PdfFormattingUtil.FONT_TABLE_REGULAR);
    }

    @Test
    @DisplayName("Should embed bundled Noto Sans and Noto Sans Devanagari fonts with OpenType shaping")
    void testBundledUnicodeAndDevanagariShaping() {
        assertTrue(PdfFormattingUtil.isUnicodeSupported(),
                "Both Latin (Noto Sans) and Devanagari (Noto Sans Devanagari) fonts must use IDENTITY_H Unicode encoding");
        assertTrue(PdfFormattingUtil.isDevanagariShapingSupported(),
                "OpenPDF LayoutProcessor must be enabled for proper Marathi conjuncts/matras");

        var phrase = PdfFormattingUtil.createMixedPhrase("Brinjal (वांगे) - ₹ 240.00", PdfFormattingUtil.FONT_TABLE_REGULAR);
        assertNotNull(phrase);
        assertTrue(phrase.size() >= 3, "Mixed English + Marathi + English string should split into Latin and Devanagari chunks");
        assertEquals("Brinjal (वांगे) - ₹ 240.00", phrase.getContent());
    }
}
