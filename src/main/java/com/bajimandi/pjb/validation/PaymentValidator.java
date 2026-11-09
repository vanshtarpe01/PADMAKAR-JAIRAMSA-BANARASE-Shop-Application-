package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.FarmerPayment;
import com.bajimandi.pjb.model.PaymentAllocation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates farmer payment header details and manual bill allocation constraints.
 */
public final class PaymentValidator {

    private static final Set<String> VALID_PAYMENT_MODES = Set.of("CASH", "UPI", "BANK");

    private PaymentValidator() {
        // Prevent instantiation
    }

    /**
     * Validates payment header inputs.
     *
     * @param payment The farmer payment to validate.
     * @return ValidationResult containing any accumulated errors.
     */
    public static ValidationResult validatePayment(FarmerPayment payment) {
        List<String> errors = new ArrayList<>();

        if (payment == null) {
            return ValidationResult.failure("Payment details cannot be null.");
        }

        if (payment.getFarmerId() == null || payment.getFarmerId() <= 0) {
            errors.add("Please select a valid registered farmer.");
        }

        if (payment.getPaymentDate() == null) {
            errors.add("Payment date is mandatory.");
        } else if (payment.getPaymentDate().isAfter(java.time.LocalDate.now().plusDays(30))) {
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

        // Validate allocations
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
     * and have no duplicate bill references.
     *
     * @param paymentAmount Total disbursed payment amount.
     * @param allocations   List of bill allocations.
     * @return ValidationResult.
     */
    public static ValidationResult validateAllocations(BigDecimal paymentAmount, List<PaymentAllocation> allocations) {
        List<String> errors = new ArrayList<>();

        if (paymentAmount == null || paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return ValidationResult.failure("Payment amount must be greater than zero to allocate to bills.");
        }

        if (allocations == null || allocations.isEmpty()) {
            // Unallocated payment is allowed (interpreted as 100% advance)
            return ValidationResult.success();
        }

        BigDecimal totalAllocated = BigDecimal.ZERO;
        Set<Long> seenBillIds = new HashSet<>();

        for (PaymentAllocation alloc : allocations) {
            if (alloc == null) continue;

            if (alloc.getAllocatedAmount() == null || alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) < 0) {
                errors.add("Allocated amount for Bill #" + alloc.getBillNo() + " cannot be negative.");
                continue;
            }

            if (alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
                if (alloc.getBillId() == null || alloc.getBillId() <= 0) {
                    errors.add("Invalid bill reference in allocation.");
                } else if (!seenBillIds.add(alloc.getBillId())) {
                    errors.add("Duplicate allocation entry for Bill #" + alloc.getBillNo() + ".");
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
}

