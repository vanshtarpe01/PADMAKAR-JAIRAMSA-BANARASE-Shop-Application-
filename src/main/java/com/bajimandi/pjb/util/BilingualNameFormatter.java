package com.bajimandi.pjb.util;

/**
 * Reusable formatting utility for bilingual Commodity and Category names.
 * Standard display format:
 * - Both present: "English Name (Marathi Name)" -> e.g. "Brinjal (वांगे)"
 * - Marathi empty/null or identical: "English Name" -> e.g. "Brinjal"
 */
public final class BilingualNameFormatter {

    private BilingualNameFormatter() {
        // Utility class
    }

    /**
     * Formats an English and Marathi name pair into standard display format.
     *
     * @param englishName English name (name_en).
     * @param marathiName Marathi name (name_mr), may be null or blank.
     * @return Formatted bilingual display string.
     */
    public static String format(String englishName, String marathiName) {
        String en = (englishName != null) ? englishName.trim() : "";
        String mr = (marathiName != null) ? marathiName.trim() : "";

        if (en.isEmpty() && mr.isEmpty()) {
            return "";
        }
        if (en.isEmpty()) {
            return mr;
        }
        if (mr.isEmpty() || en.equalsIgnoreCase(mr)) {
            return en;
        }
        return en + " (" + mr + ")";
    }
}
