package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.*;

import java.awt.Color;
import java.io.File;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.logging.Logger;

/**
 * Shared styling, font configuration, color definitions, and table cell builders
 * for OpenPDF report generation.
 * Supports Unicode rendering via Windows system TrueType fonts with seamless Helvetica fallback.
 */
public final class PdfFormattingUtil {

    private static final Logger LOGGER = Logger.getLogger(PdfFormattingUtil.class.getName());

    // --- Color Palette ---
    public static final Color COLOR_PRIMARY = new Color(15, 118, 110);      // Mandi Teal (#0f766e)
    public static final Color COLOR_DARK_BLUE = new Color(30, 41, 59);      // Slate 800 (#1e293b)
    public static final Color COLOR_TEXT_MAIN = new Color(15, 23, 42);      // Slate 900 (#0f172a)
    public static final Color COLOR_TEXT_MUTED = new Color(100, 116, 139);  // Slate 500 (#64748b)
    public static final Color COLOR_BORDER = new Color(203, 213, 225);      // Slate 300 (#cbd5e1)
    public static final Color COLOR_BORDER_LIGHT = new Color(226, 232, 240);// Slate 200 (#e2e8f0)
    public static final Color COLOR_ROW_ALT = new Color(248, 250, 252);     // Slate 50 (#f8fafc)
    public static final Color COLOR_SUCCESS = new Color(22, 101, 52);       // Green 800 (#166534)
    public static final Color COLOR_SUCCESS_BG = new Color(240, 253, 244);  // Green 50 (#f0fdf4)
    public static final Color COLOR_WARNING = new Color(133, 77, 14);       // Yellow 800 (#854d0e)
    public static final Color COLOR_WARNING_BG = new Color(254, 252, 232);  // Yellow 50 (#fefce8)
    public static final Color COLOR_DANGER = new Color(153, 27, 27);        // Red 800 (#991b1b)
    public static final Color COLOR_DANGER_BG = new Color(254, 242, 242);   // Red 50 (#fef2f2)
    public static final Color COLOR_WHITE = Color.WHITE;

    private static final BaseFont BASE_FONT = initializeBaseFont();
    private static final boolean IS_UNICODE_SUPPORTED = checkUnicodeSupported();

    // --- Font Hierarchy ---
    public static final Font FONT_TITLE = new Font(BASE_FONT, 16, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_SHOP_NAME = new Font(BASE_FONT, 18, Font.BOLD, COLOR_PRIMARY);
    public static final Font FONT_SUBTITLE = new Font(BASE_FONT, 10, Font.NORMAL, COLOR_TEXT_MUTED);
    public static final Font FONT_SECTION_HEADER = new Font(BASE_FONT, 11, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_TABLE_HEADER = new Font(BASE_FONT, 9, Font.BOLD, COLOR_WHITE);
    public static final Font FONT_TABLE_REGULAR = new Font(BASE_FONT, 8.5f, Font.NORMAL, COLOR_TEXT_MAIN);
    public static final Font FONT_TABLE_BOLD = new Font(BASE_FONT, 8.5f, Font.BOLD, COLOR_TEXT_MAIN);
    public static final Font FONT_TABLE_AMOUNT = new Font(BASE_FONT, 8.5f, Font.NORMAL, COLOR_TEXT_MAIN);
    public static final Font FONT_TABLE_AMOUNT_BOLD = new Font(BASE_FONT, 9, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_SUMMARY_LABEL = new Font(BASE_FONT, 9, Font.NORMAL, COLOR_TEXT_MAIN);
    public static final Font FONT_SUMMARY_VALUE = new Font(BASE_FONT, 10, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_NET_PAYABLE_LABEL = new Font(BASE_FONT, 11, Font.BOLD, COLOR_SUCCESS);
    public static final Font FONT_NET_PAYABLE_VALUE = new Font(BASE_FONT, 13, Font.BOLD, COLOR_SUCCESS);
    public static final Font FONT_WORDS = new Font(BASE_FONT, 8.5f, Font.ITALIC, COLOR_DARK_BLUE);
    public static final Font FONT_FOOTER = new Font(BASE_FONT, 7.5f, Font.NORMAL, COLOR_TEXT_MUTED);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a");

    private PdfFormattingUtil() {
        // Prevent instantiation
    }

    private static BaseFont initializeBaseFont() {
        // Check Windows Fonts for TrueType Unicode fonts (Arial or Mangal)
        String[] fontPaths = {
                "C:/Windows/Fonts/arial.ttf",
                "C:/Windows/Fonts/mangal.ttf",
                "C:/Windows/Fonts/Nirmala.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
        };

        for (String path : fontPaths) {
            try {
                File file = new File(path);
                if (file.exists() && file.canRead()) {
                    LOGGER.info("Using TrueType Unicode font for PDF: " + path);
                    return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                }
            } catch (Exception e) {
                LOGGER.fine("Could not load font at " + path + ": " + e.getMessage());
            }
        }

        LOGGER.warning("TrueType fonts not found. Falling back to Standard Type 1 Helvetica font.");
        try {
            return BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize PDF fallback font", e);
        }
    }

    private static boolean checkUnicodeSupported() {
        return BASE_FONT != null && BaseFont.IDENTITY_H.equalsIgnoreCase(BASE_FONT.getEncoding());
    }

    public static boolean isUnicodeSupported() {
        return IS_UNICODE_SUPPORTED;
    }

    // --- Currency & Number Formatting ---

    public static String getCurrencyPrefix() {
        return IS_UNICODE_SUPPORTED ? "₹ " : "Rs. ";
    }

    public static String formatRupees(BigDecimal amount) {
        if (amount == null) {
            return getCurrencyPrefix() + "0.00";
        }
        String formatted = CurrencyFormatter.format(amount);
        if (IS_UNICODE_SUPPORTED) {
            return formatted;
        } else {
            return formatted.replace("₹", "Rs.");
        }
    }

    public static String formatQuantity(BigDecimal qty, String unit) {
        if (qty == null) return "0.000 " + (unit != null ? unit : "KG");
        DecimalFormat df = new DecimalFormat("#,##0.000");
        return df.format(qty.doubleValue()) + " " + (unit != null ? unit : "KG");
    }

    public static String formatDate(LocalDate date) {
        return (date != null) ? date.format(DATE_FMT) : "-";
    }

    public static String formatDateTime(LocalDateTime dateTime) {
        return (dateTime != null) ? dateTime.format(DATE_TIME_FMT) : "-";
    }

    // --- Table Cell Factory Helpers ---

    public static PdfPCell createHeaderCell(String text, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, FONT_TABLE_HEADER));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(COLOR_PRIMARY);
        cell.setPaddingTop(5f);
        cell.setPaddingBottom(5f);
        cell.setPaddingLeft(4f);
        cell.setPaddingRight(4f);
        cell.setBorderColor(COLOR_PRIMARY);
        cell.setBorderWidth(1f);
        return cell;
    }

    public static PdfPCell createCell(String text, int alignment, boolean alternate) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", FONT_TABLE_REGULAR));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(alternate ? COLOR_ROW_ALT : COLOR_WHITE);
        cell.setPaddingTop(4f);
        cell.setPaddingBottom(4f);
        cell.setPaddingLeft(4f);
        cell.setPaddingRight(4f);
        cell.setBorderColor(COLOR_BORDER_LIGHT);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    public static PdfPCell createBoldCell(String text, int alignment, boolean alternate) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", FONT_TABLE_BOLD));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(alternate ? COLOR_ROW_ALT : COLOR_WHITE);
        cell.setPaddingTop(4f);
        cell.setPaddingBottom(4f);
        cell.setPaddingLeft(4f);
        cell.setPaddingRight(4f);
        cell.setBorderColor(COLOR_BORDER_LIGHT);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    public static PdfPCell createAmountCell(BigDecimal amount, boolean alternate) {
        return createCell(formatRupees(amount), Element.ALIGN_RIGHT, alternate);
    }

    public static PdfPCell createAmountBoldCell(BigDecimal amount, boolean alternate) {
        PdfPCell cell = new PdfPCell(new Phrase(formatRupees(amount), FONT_TABLE_AMOUNT_BOLD));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(alternate ? COLOR_ROW_ALT : COLOR_WHITE);
        cell.setPaddingTop(4f);
        cell.setPaddingBottom(4f);
        cell.setPaddingLeft(4f);
        cell.setPaddingRight(4f);
        cell.setBorderColor(COLOR_BORDER_LIGHT);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    public static PdfPCell createTotalCell(String text, Font font, int alignment, Color bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(bgColor != null ? bgColor : COLOR_ROW_ALT);
        cell.setPaddingTop(5f);
        cell.setPaddingBottom(5f);
        cell.setPaddingLeft(4f);
        cell.setPaddingRight(4f);
        cell.setBorderColor(COLOR_BORDER);
        cell.setBorderWidthTop(1f);
        cell.setBorderWidthBottom(1.5f);
        cell.setBorderWidthLeft(0.5f);
        cell.setBorderWidthRight(0.5f);
        return cell;
    }

    public static PdfPCell createEmptyBorderedCell(Color bgColor) {
        PdfPCell cell = new PdfPCell(new Phrase(""));
        cell.setBackgroundColor(bgColor);
        cell.setBorder(Rectangle.NO_BORDER);
        return cell;
    }
}

