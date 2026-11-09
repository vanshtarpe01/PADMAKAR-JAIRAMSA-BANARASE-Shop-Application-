package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.ExpenseCategory;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates Expense Category master inputs.
 */
public final class ExpenseCategoryValidator {

    private ExpenseCategoryValidator() {
        // Prevent instantiation
    }

    public static ValidationResult validate(ExpenseCategory category) {
        List<String> errors = new ArrayList<>();

        if (category == null) {
            return ValidationResult.failure("Expense category details cannot be null.");
        }

        // Category Name (mandatory)
        if (category.getCategoryName() == null || category.getCategoryName().isBlank()) {
            errors.add("Expense category name is mandatory.");
        } else if (category.getCategoryName().trim().length() > 100) {
            errors.add("Category name cannot exceed 100 characters.");
        }

        // Marathi / Local Name (optional)
        if (category.getMarathiName() != null && category.getMarathiName().trim().length() > 100) {
            errors.add("Marathi / local name cannot exceed 100 characters.");
        }

        // Description (optional)
        if (category.getDescription() != null && category.getDescription().length() > 500) {
            errors.add("Description cannot exceed 500 characters.");
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}

