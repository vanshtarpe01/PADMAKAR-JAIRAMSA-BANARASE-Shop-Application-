package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.Farmer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Validates Farmer (produce supplier) inputs.
 */
public final class FarmerValidator {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");
    private static final Pattern IFSC_PATTERN = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");

    private FarmerValidator() {
        // Prevent instantiation
    }

    public static ValidationResult validate(Farmer farmer) {
        List<String> errors = new ArrayList<>();

        if (farmer == null) {
            return ValidationResult.failure("Farmer details cannot be null.");
        }

        // Farmer Name (mandatory)
        if (farmer.getName() == null || farmer.getName().isBlank()) {
            errors.add("Farmer name is mandatory.");
        } else if (farmer.getName().trim().length() > 150) {
            errors.add("Farmer name cannot exceed 150 characters.");
        }

        // Village / Location (mandatory)
        if (farmer.getVillage() == null || farmer.getVillage().isBlank()) {
            errors.add("Village / location is mandatory.");
        } else if (farmer.getVillage().trim().length() > 100) {
            errors.add("Village name cannot exceed 100 characters.");
        }

        // Mobile Number (optional, but validated if present)
        if (farmer.getMobileNumber() != null && !farmer.getMobileNumber().isBlank()) {
            String phone = farmer.getMobileNumber().trim();
            if (phone.startsWith("+91")) {
                phone = phone.substring(3).trim();
            }
            if (!PHONE_PATTERN.matcher(phone).matches()) {
                errors.add("Mobile number must be a valid 10-digit Indian mobile number (starting with 6, 7, 8, or 9).");
            }
        }

        // Alternate Number (optional)
        if (farmer.getAlternateNumber() != null && !farmer.getAlternateNumber().isBlank()) {
            String altPhone = farmer.getAlternateNumber().trim();
            if (altPhone.startsWith("+91")) {
                altPhone = altPhone.substring(3).trim();
            }
            if (!PHONE_PATTERN.matcher(altPhone).matches()) {
                errors.add("Alternate mobile number must be a valid 10-digit Indian mobile number.");
            }
        }

        // Address (optional)
        if (farmer.getAddress() != null && farmer.getAddress().length() > 500) {
            errors.add("Address cannot exceed 500 characters.");
        }

        // Notes (optional)
        if (farmer.getNotes() != null && farmer.getNotes().length() > 1000) {
            errors.add("Notes cannot exceed 1000 characters.");
        }

        // Opening Balance (retained for backward compatibility)
        if (farmer.getOpeningBalance() == null) {
            errors.add("Opening balance cannot be null (use 0.00 if none).");
        }

        // Current Balance (retained for backward compatibility)
        if (farmer.getCurrentBalance() == null) {
            errors.add("Current balance cannot be null.");
        }

        // IFSC Code (optional, but validated if present)
        if (farmer.getIfscCode() != null && !farmer.getIfscCode().isBlank()) {
            String ifsc = farmer.getIfscCode().trim().toUpperCase();
            if (!IFSC_PATTERN.matcher(ifsc).matches()) {
                errors.add("IFSC code format is invalid (expected 11 alphanumeric characters, e.g. SBIN0001234).");
            }
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}
