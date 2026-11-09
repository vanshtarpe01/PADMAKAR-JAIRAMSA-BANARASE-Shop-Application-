package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.Customer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Validates Customer inputs and business constraints.
 * Adheres to Phase 10 rules:
 * - Customer name is required.
 * - Mobile number is optional, but validated for format when provided.
 * - Credit limit is optional; null or blank indicates no limit; must be >= 0 when provided.
 * - Opening balance must be non-negative (>= 0).
 * - Non-unique mobile numbers are allowed (multiple customers can share a phone).
 */
public final class CustomerValidator {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^[6-9]\\d{9}$");

    private CustomerValidator() {
        // Prevent instantiation
    }

    public static ValidationResult validate(Customer customer) {
        List<String> errors = new ArrayList<>();

        if (customer == null) {
            return ValidationResult.failure("Customer details cannot be null.");
        }

        // 1. Customer Name (Required, max 150)
        if (customer.getName() == null || customer.getName().isBlank()) {
            errors.add("Customer / Buyer name is mandatory.");
        } else if (customer.getName().trim().length() > 150) {
            errors.add("Customer name cannot exceed 150 characters.");
        }

        // 2. Business Name (Optional, max 150)
        if (customer.getBusinessName() != null && customer.getBusinessName().trim().length() > 150) {
            errors.add("Business / Firm name cannot exceed 150 characters.");
        }

        // 3. Village (Optional, max 100)
        if (customer.getVillage() != null && customer.getVillage().trim().length() > 100) {
            errors.add("Village / Town name cannot exceed 100 characters.");
        }

        // 4. Mobile Number (Optional, but validated if present)
        if (customer.getMobile() != null && !customer.getMobile().isBlank()) {
            String phone = customer.getMobile().trim().replaceAll("[\\s-]", "");
            if (!PHONE_PATTERN.matcher(phone).matches()) {
                errors.add("Mobile number must be a valid 10-digit Indian mobile number (starting with 6, 7, 8, or 9).");
            }
        }

        // 5. Credit Limit (Optional; null = no configured limit; >= 0 if provided)
        if (customer.getCreditLimit() != null && customer.getCreditLimit().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Credit limit cannot be negative.");
        }

        // 6. Opening Balance (Non-negative >= 0.00)
        if (customer.getOpeningBalance() != null && customer.getOpeningBalance().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Opening balance cannot be negative. Record customer advances separately.");
        }

        // 7. Opening Balance Date (Optional, cannot be in future)
        if (customer.getOpeningBalanceDate() != null && customer.getOpeningBalanceDate().isAfter(LocalDate.now())) {
            errors.add("Opening balance date cannot be in the future.");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}
