package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ExpenseCategory Model Unit Tests")
class ExpenseCategoryTest {

    @Test
    @DisplayName("Should create expense category and verify dual getters/setters")
    void testExpenseCategoryCreation() {
        ExpenseCategory ec = new ExpenseCategory("Hamali", "हमाली", "Loading/Unloading", "ACTIVE");
        ec.setId(2L);
        ec.setCreatedAt(LocalDateTime.of(2026, 11, 7, 11, 0));

        assertEquals(2L, ec.getId());
        assertEquals(2L, ec.getExpenseCategoryId());
        assertEquals("E0002", ec.getFormattedCode());
        assertEquals("Hamali", ec.getCategoryName());
        assertEquals("Hamali", ec.getName());
        assertEquals("हमाली", ec.getMarathiName());
        assertEquals("हमाली", ec.getLocalName());
        assertEquals("Loading/Unloading", ec.getDescription());
        assertEquals("ACTIVE", ec.getStatus());
        assertTrue(ec.isActive());
        assertEquals("07/11/2026", ec.getFormattedCreatedAt());
    }

    @Test
    @DisplayName("Inactive status should reflect in isActive()")
    void testInactiveStatus() {
        ExpenseCategory ec = new ExpenseCategory();
        ec.setStatus("INACTIVE");
        assertFalse(ec.isActive());

        ec.setStatus("ACTIVE");
        assertTrue(ec.isActive());
    }

    @Test
    @DisplayName("FormattedCode should return placeholder if ID is null")
    void testFormattedCodeNullId() {
        ExpenseCategory ec = new ExpenseCategory();
        assertEquals("E----", ec.getFormattedCode());
    }
}

