package com.bajimandi.pjb.model;

/**
 * Standard Units of Measure for mandi produce transactions.
 */
public enum UnitOfMeasure {
    BAG("Bag", "Bag"),
    CRATE("Crate", "Crate"),
    QUINTAL("Quintal", "Quintal (100 Kg)"),
    KG("Kilogram", "Kilogram"),
    NAG("Piece / Bundle", "Piece / Bundle");

    private final String englishName;
    private final String localName;

    UnitOfMeasure(String englishName, String localName) {
        this.englishName = englishName;
        this.localName = localName;
    }

    public String getEnglishName() {
        return englishName;
    }

    public String getLocalName() {
        return localName;
    }

    public String getFullLabel() {
        return englishName + " (" + localName + ")";
    }

    public static UnitOfMeasure fromString(String unitStr) {
        if (unitStr == null || unitStr.isBlank()) {
            return BAG;
        }
        try {
            return UnitOfMeasure.valueOf(unitStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return BAG;
        }
    }
}

