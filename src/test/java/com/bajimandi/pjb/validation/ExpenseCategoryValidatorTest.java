package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.ExpenseCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ExpenseCategoryValidator Tests")
class ExpenseCategoryValidatorTest {

    @Test
    @DisplayName("ExpenseCategoryValidator should succeed for valid expense category")
    void testValidCategory() {
        ExpenseCategory ec = new ExpenseCategory("Hamali", "हमाली", "Loading and unloading charges", "ACTIVE");
        ValidationResult result = ExpenseCategoryValidator.validate(ec);
        assertTrue(result.isValid(), "Valid category must pass validation");
    }

    @Test
    @DisplayName("ExpenseCategoryValidator should reject null category")
    void testNullCategory() {
        ValidationResult result = ExpenseCategoryValidator.validate(null);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot be null"));
    }

    @Test
    @DisplayName("ExpenseCategoryValidator should reject missing or blank category name")
    void testMissingName() {
        ExpenseCategory ec = new ExpenseCategory("", "हमाली");
        ValidationResult result = ExpenseCategoryValidator.validate(ec);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Expense category name is mandatory"));

        ec.setCategoryName("   ");
        assertFalse(ExpenseCategoryValidator.validate(ec).isValid());
    }

    @Test
    @DisplayName("ExpenseCategoryValidator should reject excessively long category name")
    void testExcessivelyLongName() {
        ExpenseCategory ec = new ExpenseCategory("E".repeat(101), "हमाली");
        ValidationResult result = ExpenseCategoryValidator.validate(ec);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed 100 characters"));
    }

    @Test
    @DisplayName("ExpenseCategoryValidator should reject excessively long Marathi name")
    void testExcessivelyLongMarathiName() {
        ExpenseCategory ec = new ExpenseCategory("Hamali", "म".repeat(101));
        ValidationResult result = ExpenseCategoryValidator.validate(ec);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed 100 characters"));
    }

    @Test
    @DisplayName("ExpenseCategoryValidator should reject excessively long description")
    void testExcessivelyLongDescription() {
        ExpenseCategory ec = new ExpenseCategory("Hamali", "हमाली");
        ec.setDescription("X".repeat(501));

        ValidationResult result = ExpenseCategoryValidator.validate(ec);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed 500 characters"));
    }
}

