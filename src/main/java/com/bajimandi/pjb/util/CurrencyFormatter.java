package com.bajimandi.pjb.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Standard Indian Rupee currency formatting utility.
 * Formats monetary amounts in standard Indian number format (e.g. ₹ 1,23,456.00 or ₹ 50,000.00).
 * Implements the standard Indian numbering system (Lakhs and Crores grouping).
 */
public final class CurrencyFormatter {

    public static final String RUPEE_SYMBOL = "₹";

    private CurrencyFormatter() {
        // Prevent instantiation
    }

    /**
     * Formats a BigDecimal amount as Indian Rupee string with symbol and 2 decimals.
     * Example: ₹ 1,25,000.50
     *
     * @param amount The monetary amount.
     * @return Formatted currency string, or "₹ 0.00" if null.
     */
    public static String format(BigDecimal amount) {
        if (amount == null) {
            return RUPEE_SYMBOL + " 0.00";
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        boolean isNegative = scaled.signum() < 0;
        BigDecimal absAmount = scaled.abs();

        String plainStr = absAmount.toPlainString();
        int dotIndex = plainStr.indexOf('.');
        String intPart = (dotIndex > 0) ? plainStr.substring(0, dotIndex) : plainStr;
        String decPart = (dotIndex > 0) ? plainStr.substring(dotIndex + 1) : "00";

        String formattedInt = formatIndianGrouping(intPart);
        String formatted = formattedInt + "." + decPart;

        if (isNegative) {
            return "-" + RUPEE_SYMBOL + " " + formatted;
        }
        return RUPEE_SYMBOL + " " + formatted;
    }

    public static String formatRupees(BigDecimal amount) {
        return format(amount);
    }

    /**
     * Formats a double amount as Indian Rupee string with symbol and 2 decimals.
     *
     * @param amount The monetary amount.
     * @return Formatted currency string.
     */
    public static String format(double amount) {
        return format(BigDecimal.valueOf(amount));
    }

    /**
     * Formats an amount without decimal places for compact displays.
     * Example: ₹ 1,25,000
     *
     * @param amount The monetary amount.
     * @return Formatted compact currency string.
     */
    public static String formatCompact(BigDecimal amount) {
        if (amount == null) {
            return RUPEE_SYMBOL + " 0";
        }
        BigDecimal rounded = amount.setScale(0, RoundingMode.HALF_UP);
        boolean isNegative = rounded.signum() < 0;
        BigDecimal absAmount = rounded.abs();

        String formattedInt = formatIndianGrouping(absAmount.toPlainString());

        if (isNegative) {
            return "-" + RUPEE_SYMBOL + " " + formattedInt;
        }
        return RUPEE_SYMBOL + " " + formattedInt;
    }

    /**
     * Formats integer digits according to the Indian grouping system:
     * Last 3 digits grouped, followed by 2-digit groups.
     * E.g. 1000 -> 1,000 | 100000 -> 1,00,000 | 1234567 -> 12,34,567
     */
    public static String formatIndianGrouping(String intStr) {
        if (intStr == null || intStr.isBlank()) {
            return "0";
        }
        String clean = intStr.trim();
        if (clean.length() <= 3) {
            return clean;
        }

        String lastThree = clean.substring(clean.length() - 3);
        String remaining = clean.substring(0, clean.length() - 3);

        StringBuilder sb = new StringBuilder();
        int len = remaining.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 2 == 0) {
                sb.append(',');
            }
            sb.append(remaining.charAt(i));
        }
        sb.append(',').append(lastThree);
        return sb.toString();
    }
}
