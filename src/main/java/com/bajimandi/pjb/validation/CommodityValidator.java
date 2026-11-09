package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.Commodity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates Commodity / Produce master inputs.
 */
public final class CommodityValidator {

    private CommodityValidator() {
        // Prevent instantiation
    }

    public static ValidationResult validate(Commodity commodity) {
        List<String> errors = new ArrayList<>();

        if (commodity == null) {
            return ValidationResult.failure("Commodity details cannot be null.");
        }

        // Commodity Name (mandatory)
        if (commodity.getName() == null || commodity.getName().isBlank()) {
            errors.add("Commodity / Produce name is mandatory.");
        } else if (commodity.getName().trim().length() > 100) {
            errors.add("Commodity name cannot exceed 100 characters.");
        }

        // Local / Marathi Name (optional)
        if (commodity.getLocalName() != null && commodity.getLocalName().trim().length() > 100) {
            errors.add("Local language name cannot exceed 100 characters.");
        }

        // Unit of Measure (mandatory)
        if (commodity.getUnit() == null || commodity.getUnit().isBlank()) {
            errors.add("Unit of measure must be specified (e.g. KG, BAG, CRATE, QUINTAL).");
        }

        // Description (optional)
        if (commodity.getDescription() != null && commodity.getDescription().length() > 500) {
            errors.add("Description cannot exceed 500 characters.");
        }

        // Default Rate (legacy optional check)
        if (commodity.getDefaultRate() != null && commodity.getDefaultRate().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Default rate cannot be negative.");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}
