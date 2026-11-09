package com.bajimandi.pjb.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Utility for converting numeric amounts into Indian English words.
 * Formats currency values into Indian accounting format (Crores, Lakhs, Thousands, Hundreds, Rupees, and Paise).
 *
 * Example:
 * 34,500.50 -> "Thirty-Four Thousand Five Hundred Rupees and Fifty Paise Only"
 * 1,25,000.00 -> "One Lakh Twenty-Five Thousand Rupees Only"
 */
public final class NumberToWordsConverter {

    private static final String[] UNITS = {
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
    };

    private static final String[] TENS = {
            "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    };

    private NumberToWordsConverter() {
        // Prevent instantiation
    }

    /**
     * Converts a monetary amount to Indian English words.
     *
     * @param amount The amount in BigDecimal.
     * @return Formatted words (e.g. "One Lakh Fifty Thousand Rupees Only").
     */
    public static String convertToIndianCurrencyWords(BigDecimal amount) {
        if (amount == null) {
            return "Zero Rupees Only";
        }

        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP).abs();
        long wholePart = scaled.longValue();
        int paise = scaled.remainder(BigDecimal.ONE).multiply(new BigDecimal(100)).intValue();

        if (wholePart == 0 && paise == 0) {
            return "Zero Rupees Only";
        }

        StringBuilder sb = new StringBuilder();

        if (wholePart > 0) {
            sb.append(convertWholeNumberToIndianWords(wholePart)).append(" Rupees");
        }

        if (paise > 0) {
            if (wholePart > 0) {
                sb.append(" and ");
            }
            sb.append(convertLessThanOneThousand(paise)).append(" Paise");
        }

        sb.append(" Only");

        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            sb.insert(0, "Minus ");
        }

        return sb.toString();
    }

    private static String convertWholeNumberToIndianWords(long number) {
        if (number == 0) {
            return "Zero";
        }

        StringBuilder result = new StringBuilder();

        // Crores (10,000,000)
        long crores = number / 10000000;
        number %= 10000000;
        if (crores > 0) {
            result.append(convertWholeNumberToIndianWords(crores)).append(" Crore ");
        }

        // Lakhs (100,000)
        long lakhs = number / 100000;
        number %= 100000;
        if (lakhs > 0) {
            result.append(convertWholeNumberToIndianWords(lakhs)).append(" Lakh ");
        }

        // Thousands (1,000)
        long thousands = number / 1000;
        number %= 1000;
        if (thousands > 0) {
            result.append(convertWholeNumberToIndianWords(thousands)).append(" Thousand ");
        }

        // Hundreds (100)
        long hundreds = number / 100;
        number %= 100;
        if (hundreds > 0) {
            result.append(convertLessThanOneThousand((int) hundreds)).append(" Hundred ");
        }

        // Remaining 1-99
        if (number > 0) {
            result.append(convertLessThanOneThousand((int) number)).append(" ");
        }

        return result.toString().trim();
    }

    private static String convertLessThanOneThousand(int number) {
        if (number == 0) {
            return "";
        }

        StringBuilder sb = new StringBuilder();

        if (number >= 100) {
            sb.append(UNITS[number / 100]).append(" Hundred ");
            number %= 100;
        }

        if (number >= 20) {
            sb.append(TENS[number / 10]);
            if (number % 10 > 0) {
                sb.append("-").append(UNITS[number % 10]);
            }
        } else if (number > 0) {
            sb.append(UNITS[number]);
        }

        return sb.toString().trim();
    }
}

