package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.CustomerSale;
import com.bajimandi.pjb.model.CustomerSaleItem;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates Customer Sale entities and line items according to Phase 11 business rules:
 * - At least one valid commodity item is required.
 * - Customer selection is mandatory.
 * - Sale date is mandatory.
 * - Quantity in KG must be greater than zero (> 0).
 * - Rate per 10 KG must be non-negative (>= 0).
 * - Discount must be non-negative (>= 0) and cannot exceed Gross Total.
 * - Net Total cannot be negative (>= 0).
 */
public final class CustomerSaleValidator {

    private CustomerSaleValidator() {
        // Prevent instantiation
    }

    public static ValidationResult validate(CustomerSale sale) {
        List<String> errors = new ArrayList<>();

        if (sale == null) {
            return ValidationResult.failure("Customer sale record cannot be null.");
        }

        // 1. Customer Selection
        if (sale.getCustomerId() == null) {
            errors.add("Customer / Buyer selection is mandatory.");
        }

        // 2. Sale Date
        if (sale.getSaleDate() == null) {
            errors.add("Sale date is mandatory.");
        }

        // 3. Line Items Presence
        List<CustomerSaleItem> items = sale.getItems();
        if (items == null || items.isEmpty()) {
            errors.add("At least one commodity sale item is required.");
        } else {
            for (int i = 0; i < items.size(); i++) {
                CustomerSaleItem item = items.get(i);
                int rowNum = i + 1;

                if (item == null) {
                    errors.add("Sale item row " + rowNum + " is invalid.");
                    continue;
                }

                if (item.getCommodityId() == null) {
                    errors.add("Row " + rowNum + ": Commodity must be selected.");
                }

                if (item.getQuantityKg() == null || item.getQuantityKg().compareTo(BigDecimal.ZERO) <= 0) {
                    errors.add("Row " + rowNum + ": Quantity in KG must be greater than zero.");
                }

                if (item.getRatePer10Kg() == null || item.getRatePer10Kg().compareTo(BigDecimal.ZERO) < 0) {
                    errors.add("Row " + rowNum + ": Rate per 10 KG cannot be negative.");
                }
            }
        }

        // 4. Discount Amount
        if (sale.getDiscountAmount() != null) {
            if (sale.getDiscountAmount().compareTo(BigDecimal.ZERO) < 0) {
                errors.add("Discount amount cannot be negative.");
            }
            if (sale.getGrossTotal() != null && sale.getDiscountAmount().compareTo(sale.getGrossTotal()) > 0) {
                errors.add("Discount amount (₹ " + sale.getDiscountAmount() + ") cannot exceed gross total (₹ " + sale.getGrossTotal() + ").");
            }
        }

        // 5. Net Total
        if (sale.getNetTotal() != null && sale.getNetTotal().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Net total cannot be negative.");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}

