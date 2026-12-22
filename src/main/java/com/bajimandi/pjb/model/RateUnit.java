package com.bajimandi.pjb.model;

/**
 * Defines how a commodity line item's rate is applied to compute its line total.
 * - PER_10_KG: (Net Weight KG / 10) * Rate  [Default mandi auction unit]
 * - PER_BAG:   Bags/Crates * Rate           [Direct per-bag / per-crate rate]
 * - PER_KG:    Net Weight KG * Rate         [Per 1 KG rate]
 */
public enum RateUnit {

    PER_10_KG("PER_10_KG", "Per 10 KG", "/ 10 KG"),
    PER_BAG("PER_BAG", "Per Bag / Crate", "/ Bag"),
    PER_KG("PER_KG", "Per 1 KG", "/ KG");

    private final String code;
    private final String displayLabel;
    private final String shortSuffix;

    RateUnit(String code, String displayLabel, String shortSuffix) {
        this.code = code;
        this.displayLabel = displayLabel;
        this.shortSuffix = shortSuffix;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public String getShortSuffix() {
        return shortSuffix;
    }

    /**
     * Safely resolves a stored database code (defaulting to PER_10_KG for historical rows).
     */
    public static RateUnit fromCode(String code) {
        if (code == null || code.isBlank()) {
            return PER_10_KG;
        }
        String normalized = code.trim().toUpperCase();
        for (RateUnit unit : values()) {
            if (unit.code.equals(normalized)) {
                return unit;
            }
        }
        return PER_10_KG;
    }

    @Override
    public String toString() {
        return displayLabel;
    }
}
