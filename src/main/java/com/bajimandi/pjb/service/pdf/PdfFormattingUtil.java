package com.bajimandi.pjb.service.pdf;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.*;

import java.awt.Color;
import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URL;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Logger;

/**
 * Shared styling, font configuration, color definitions, and table cell builders
 * for OpenPDF report and bill generation.
 *
 * Uses bundled Noto Sans (Latin + ₹) and Noto Sans Devanagari (Marathi) TrueType fonts
 * embedded via IDENTITY_H with OpenType LayoutProcessor shaping for flawless
 * mixed English + Marathi rendering (e.g., "Brinjal (वांगे)").
 */
public final class PdfFormattingUtil {

    private static final Logger LOGGER = Logger.getLogger(PdfFormattingUtil.class.getName());

    static {
        try {
            if (!LayoutProcessor.isEnabled()) {
                LayoutProcessor.enableKernLiga();
            }
        } catch (Throwable t) {
            LOGGER.fine("LayoutProcessor initialization note: " + t.getMessage());
        }
    }

    // --- Color Palette (Professional Mandi Green & Clean Slate) ---
    public static final Color COLOR_PRIMARY = new Color(21, 128, 61);       // Rich Mandi Green (#15803d)
    public static final Color COLOR_PRIMARY_DARK = new Color(20, 83, 45);   // Deep Forest Green (#14532d)
    public static final Color COLOR_PRIMARY_SOFT = new Color(240, 253, 244);// Soft Mint Tint (#f0fdf4)
    public static final Color COLOR_PRIMARY_BORDER = new Color(187, 247, 208);// Soft Green Border (#bbf7d0)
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

    // --- Font Initialization (Latin + Devanagari Embedded TrueType) ---
    public static final BaseFont BASE_FONT = loadBundledFont(
            "/fonts/NotoSans-Regular.ttf",
            new String[]{"C:/Windows/Fonts/segoeui.ttf", "C:/Windows/Fonts/arial.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"},
            BaseFont.HELVETICA,
            "NotoSans-Regular"
    );

    public static final BaseFont BOLD_FONT = loadBundledFont(
            "/fonts/NotoSans-Bold.ttf",
            new String[]{"C:/Windows/Fonts/segoeuib.ttf", "C:/Windows/Fonts/arialbd.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"},
            BaseFont.HELVETICA_BOLD,
            "NotoSans-Bold"
    );

    public static final BaseFont DEVANAGARI_BASE_FONT = loadBundledFont(
            "/fonts/NotoSansDevanagari-Regular.ttf",
            new String[]{"C:/Windows/Fonts/mangal.ttf"},
            BaseFont.HELVETICA,
            "NotoSansDevanagari-Regular"
    );

    public static final BaseFont DEVANAGARI_BOLD_FONT = loadBundledFont(
            "/fonts/NotoSansDevanagari-Bold.ttf",
            new String[]{"C:/Windows/Fonts/mangalb.ttf"},
            BaseFont.HELVETICA_BOLD,
            "NotoSansDevanagari-Bold"
    );

    private static final boolean IS_UNICODE_SUPPORTED = checkUnicodeSupported();

    // --- Font Hierarchy ---
    public static final Font FONT_TITLE = new Font(BOLD_FONT, 16, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_SHOP_NAME = new Font(BOLD_FONT, 18, Font.BOLD, COLOR_PRIMARY_DARK);
    public static final Font FONT_SUBTITLE = new Font(BASE_FONT, 10, Font.NORMAL, COLOR_TEXT_MUTED);
    public static final Font FONT_SECTION_HEADER = new Font(BOLD_FONT, 11, Font.BOLD, COLOR_PRIMARY_DARK);
    public static final Font FONT_TABLE_HEADER = new Font(BOLD_FONT, 9.5f, Font.BOLD, COLOR_WHITE);
    public static final Font FONT_TABLE_REGULAR = new Font(BASE_FONT, 9f, Font.NORMAL, COLOR_TEXT_MAIN);
    public static final Font FONT_TABLE_BOLD = new Font(BOLD_FONT, 9f, Font.BOLD, COLOR_TEXT_MAIN);
    public static final Font FONT_TABLE_AMOUNT = new Font(BASE_FONT, 9f, Font.NORMAL, COLOR_TEXT_MAIN);
    public static final Font FONT_TABLE_AMOUNT_BOLD = new Font(BOLD_FONT, 9.5f, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_SUMMARY_LABEL = new Font(BASE_FONT, 9.5f, Font.NORMAL, COLOR_TEXT_MAIN);
    public static final Font FONT_SUMMARY_VALUE = new Font(BOLD_FONT, 10f, Font.BOLD, COLOR_DARK_BLUE);
    public static final Font FONT_NET_PAYABLE_LABEL = new Font(BOLD_FONT, 11.5f, Font.BOLD, COLOR_PRIMARY_DARK);
    public static final Font FONT_NET_PAYABLE_VALUE = new Font(BOLD_FONT, 15f, Font.BOLD, COLOR_PRIMARY_DARK);
    public static final Font FONT_WORDS = new Font(BASE_FONT, 9f, Font.ITALIC, COLOR_DARK_BLUE);
    public static final Font FONT_FOOTER = new Font(BASE_FONT, 8f, Font.NORMAL, COLOR_TEXT_MUTED);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a");

    private PdfFormattingUtil() {
        // Prevent instantiation
    }

    private static BaseFont loadBundledFont(String resourcePath, String[] systemFallbacks, String lastFallbackName, String label) {
        // 1. Try URL-based loading first so OpenPDF LayoutProcessor registers AWT font for OpenType Devanagari shaping
        try {
            URL url = PdfFormattingUtil.class.getResource(resourcePath);
            if (url != null) {
                BaseFont bf = BaseFont.createFont(url.toExternalForm(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                LOGGER.info("Loaded bundled font via URL for OpenType shaping: " + label);
                return bf;
            }
        } catch (Exception e) {
            LOGGER.fine("URL font load failed for " + label + ", trying byte stream: " + e.getMessage());
        }

        // 2. Fallback to stream bytes
        try (InputStream in = PdfFormattingUtil.class.getResourceAsStream(resourcePath)) {
            if (in != null) {
                byte[] fontBytes = in.readAllBytes();
                BaseFont bf = BaseFont.createFont(label + ".ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, fontBytes, null);
                LOGGER.info("Loaded bundled font from stream: " + label);
                return bf;
            }
        } catch (Exception e) {
            LOGGER.warning("Could not load bundled font " + label + ": " + e.getMessage());
        }

        // 3. System fallback paths
        if (systemFallbacks != null) {
            for (String path : systemFallbacks) {
                try {
                    File file = new File(path);
                    if (file.exists() && file.canRead()) {
                        LOGGER.info("Using system TrueType fallback font for " + label + ": " + path);
                        return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                    }
                } catch (Exception ignored) {
                }
            }
        }

        // 4. Built-in fallback
        try {
            return BaseFont.createFont(lastFallbackName, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize PDF fallback font for " + label, e);
        }
    }

    private static boolean checkUnicodeSupported() {
        boolean latinUnicode = BASE_FONT != null && BaseFont.IDENTITY_H.equalsIgnoreCase(BASE_FONT.getEncoding());
        boolean devUnicode = DEVANAGARI_BASE_FONT != null && BaseFont.IDENTITY_H.equalsIgnoreCase(DEVANAGARI_BASE_FONT.getEncoding());
        return latinUnicode && devUnicode;
    }

    public static boolean isUnicodeSupported() {
        return IS_UNICODE_SUPPORTED;
    }

    public static boolean isDevanagariShapingSupported() {
        return LayoutProcessor.isEnabled() && DEVANAGARI_BASE_FONT != null;
    }

    /**
     * Builds a mixed-script OpenPDF Phrase supporting both English (Noto Sans) and
     * Marathi Devanagari (Noto Sans Devanagari) in the same string, e.g. "Brinjal (वांगे)".
     * Preserves size, style, and color from the provided template Font.
     */
    public static Phrase createMixedPhrase(String text, Font templateFont) {
        if (text == null || text.isEmpty()) {
            return new Phrase("", templateFont);
        }

        Font baseFontObj = (templateFont != null) ? templateFont : FONT_TABLE_REGULAR;
        float size = baseFontObj.getSize() > 0 ? baseFontObj.getSize() : 9f;
        int style = baseFontObj.getStyle() == Font.UNDEFINED ? Font.NORMAL : baseFontObj.getStyle();
        Color color = baseFontObj.getColor() != null ? baseFontObj.getColor() : COLOR_TEXT_MAIN;

        boolean isBold = (style & Font.BOLD) != 0 || (baseFontObj.getBaseFont() == BOLD_FONT);
        BaseFont targetLatinBase = isBold ? BOLD_FONT : BASE_FONT;
        BaseFont targetDevBase = isBold ? DEVANAGARI_BOLD_FONT : DEVANAGARI_BASE_FONT;

        Font latinFont = new Font(targetLatinBase, size, style, color);
        Font devFont = new Font(targetDevBase, size, style, color);

        Phrase phrase = new Phrase();
        StringBuilder run = new StringBuilder();
        boolean currentIsDev = isDevanagariChar(text.charAt(0));

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            boolean charIsDev;
            if (isDevanagariChar(ch)) {
                charIsDev = true;
            } else if (ch == '\u200C' || ch == '\u200D' || (currentIsDev && ch == ' ' && i + 1 < text.length() && isDevanagariChar(text.charAt(i + 1)))) {
                // Keep zero-width joiners and inter-word spaces within Devanagari runs so shaping stays intact
                charIsDev = true;
            } else {
                charIsDev = false;
            }

            if (charIsDev != currentIsDev && run.length() > 0) {
                phrase.add(new Chunk(run.toString(), currentIsDev ? devFont : latinFont));
                run.setLength(0);
            }
            currentIsDev = charIsDev;
            run.append(ch);
        }

        if (run.length() > 0) {
            phrase.add(new Chunk(run.toString(), currentIsDev ? devFont : latinFont));
        }

        return phrase;
    }

    public static Paragraph createMixedParagraph(String text, Font templateFont) {
        Paragraph p = new Paragraph();
        p.add(createMixedPhrase(text, templateFont));
        return p;
    }

    private static boolean isDevanagariChar(char ch) {
        return (ch >= '\u0900' && ch <= '\u097F') || (ch >= '\uA8E0' && ch <= '\uA8FF');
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
        PdfPCell cell = new PdfPCell(createMixedPhrase(text, FONT_TABLE_HEADER));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(COLOR_PRIMARY);
        cell.setPaddingTop(6f);
        cell.setPaddingBottom(6f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
        cell.setBorderColor(COLOR_PRIMARY);
        cell.setBorderWidth(1f);
        return cell;
    }

    public static PdfPCell createCell(String text, int alignment, boolean alternate) {
        PdfPCell cell = new PdfPCell(createMixedPhrase(text != null ? text : "", FONT_TABLE_REGULAR));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(alternate ? COLOR_ROW_ALT : COLOR_WHITE);
        cell.setPaddingTop(5f);
        cell.setPaddingBottom(5f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
        cell.setBorderColor(COLOR_BORDER_LIGHT);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    public static PdfPCell createBoldCell(String text, int alignment, boolean alternate) {
        PdfPCell cell = new PdfPCell(createMixedPhrase(text != null ? text : "", FONT_TABLE_BOLD));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(alternate ? COLOR_ROW_ALT : COLOR_WHITE);
        cell.setPaddingTop(5f);
        cell.setPaddingBottom(5f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
        cell.setBorderColor(COLOR_BORDER_LIGHT);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    public static PdfPCell createAmountCell(BigDecimal amount, boolean alternate) {
        return createCell(formatRupees(amount), Element.ALIGN_RIGHT, alternate);
    }

    public static PdfPCell createAmountBoldCell(BigDecimal amount, boolean alternate) {
        PdfPCell cell = new PdfPCell(createMixedPhrase(formatRupees(amount), FONT_TABLE_AMOUNT_BOLD));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(alternate ? COLOR_ROW_ALT : COLOR_WHITE);
        cell.setPaddingTop(5f);
        cell.setPaddingBottom(5f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
        cell.setBorderColor(COLOR_BORDER_LIGHT);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    public static PdfPCell createTotalCell(String text, Font font, int alignment, Color bgColor) {
        PdfPCell cell = new PdfPCell(createMixedPhrase(text, font));
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(bgColor != null ? bgColor : COLOR_ROW_ALT);
        cell.setPaddingTop(6f);
        cell.setPaddingBottom(6f);
        cell.setPaddingLeft(5f);
        cell.setPaddingRight(5f);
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
