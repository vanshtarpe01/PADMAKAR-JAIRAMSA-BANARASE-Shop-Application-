package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.CustomerPayment;
import com.bajimandi.pjb.model.CustomerPaymentAllocation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates internal customer payment records, manual invoice allocations, and payment reversals.
 */
public final class CustomerPaymentValidator {

    private static final Set<String> VALID_PAYMENT_MODES = Set.of("CASH", "UPI", "BANK");

    private CustomerPaymentValidator() {
        // Prevent instantiation
    }

    /**
     * Validates payment header inputs and manual invoice allocations.
     *
     * @param payment The customer payment to validate.
     * @return ValidationResult containing any accumulated errors.
     */
    public static ValidationResult validatePayment(CustomerPayment payment) {
        List<String> errors = new ArrayList<>();

        if (payment == null) {
            return ValidationResult.failure("Customer payment details cannot be null.");
        }

        if (payment.getCustomerId() == null || payment.getCustomerId() <= 0) {
            errors.add("Please select a valid registered customer.");
        }

        if (payment.getPaymentDate() == null) {
            errors.add("Payment date is mandatory.");
        } else if (payment.getPaymentDate().isAfter(LocalDate.now().plusDays(30))) {
            errors.add("Payment date cannot be in the distant future.");
        }

        if (payment.getAmount() == null || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add("Payment amount must be greater than zero.");
        }

        if (payment.getPaymentMode() == null || !VALID_PAYMENT_MODES.contains(payment.getPaymentMode().toUpperCase())) {
            errors.add("Invalid payment mode. Supported modes: CASH, UPI, BANK.");
        }

        if (payment.getReferenceNumber() != null && payment.getReferenceNumber().length() > 100) {
            errors.add("Reference number cannot exceed 100 characters.");
        }

        if (payment.getNotes() != null && payment.getNotes().length() > 1000) {
            errors.add("Internal notes cannot exceed 1000 characters.");
        }

        // Validate allocations if provided
        if (payment.getAllocations() != null && !payment.getAllocations().isEmpty()) {
            ValidationResult allocResult = validateAllocations(payment.getAmount(), payment.getAllocations());
            if (!allocResult.isValid()) {
                errors.addAll(allocResult.getErrors());
            }
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }

    /**
     * Validates that allocations are non-negative, do not exceed total payment amount,
     * and contain no duplicate invoice references.
     *
     * @param paymentAmount Total received payment amount.
     * @param allocations   List of manual invoice allocations.
     * @return ValidationResult.
     */
    public static ValidationResult validateAllocations(BigDecimal paymentAmount, List<CustomerPaymentAllocation> allocations) {
        List<String> errors = new ArrayList<>();

        if (paymentAmount == null || paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return ValidationResult.failure("Payment amount must be greater than zero to allocate to invoices.");
        }

        if (allocations == null || allocations.isEmpty()) {
            // Unallocated payment is completely valid (interpreted as customer advance)
            return ValidationResult.success();
        }

        BigDecimal totalAllocated = BigDecimal.ZERO;
        Set<Long> seenSaleIds = new HashSet<>();

        for (CustomerPaymentAllocation alloc : allocations) {
            if (alloc == null) continue;

            if (alloc.getAllocatedAmount() == null || alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) < 0) {
                String inv = alloc.getInvoiceNo() != null ? " for Invoice #" + alloc.getInvoiceNo() : "";
                errors.add("Allocated amount" + inv + " cannot be negative.");
                continue;
            }

            if (alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
                if (alloc.getSaleId() == null || alloc.getSaleId() <= 0) {
                    errors.add("Invalid sale invoice reference in allocation.");
                } else if (!seenSaleIds.add(alloc.getSaleId())) {
                    String inv = alloc.getInvoiceNo() != null ? " #" + alloc.getInvoiceNo() : " ID " + alloc.getSaleId();
                    errors.add("Duplicate allocation entry for Invoice" + inv + ".");
                }

                totalAllocated = totalAllocated.add(alloc.getAllocatedAmount());
            }
        }

        if (totalAllocated.compareTo(paymentAmount) > 0) {
            errors.add(String.format("Total allocated amount (₹ %.2f) cannot exceed payment amount (₹ %.2f).",
                    totalAllocated.doubleValue(), paymentAmount.doubleValue()));
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }

    /**
     * Validates payment reversal request.
     *
     * @param paymentId Target payment ID.
     * @param userId    User requesting reversal.
     * @param reason    Mandatory reversal explanation.
     * @return ValidationResult.
     */
    public static ValidationResult validateReversal(Long paymentId, Long userId, String reason) {
        List<String> errors = new ArrayList<>();

        if (paymentId == null || paymentId <= 0) {
            errors.add("Valid payment ID is required for reversal.");
        }

        if (userId == null || userId <= 0) {
            errors.add("User identification is required for reversal audit.");
        }

        if (reason == null || reason.trim().length() < 5) {
            errors.add("A meaningful reversal reason is required (minimum 5 characters).");
        } else if (reason.trim().length() > 500) {
            errors.add("Reversal reason cannot exceed 500 characters.");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}

