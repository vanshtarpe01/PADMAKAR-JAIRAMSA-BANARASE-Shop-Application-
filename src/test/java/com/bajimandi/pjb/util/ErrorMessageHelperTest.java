package com.bajimandi.pjb.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("User-Friendly Error Message Helper Tests")
class ErrorMessageHelperTest {

    @Test
    @DisplayName("Should translate database socket failures into clear owner guidance")
    void testDatabaseConnectionMessage() {
        SQLException ex = new SQLException("Communications link failure", "08S01");
        String friendly = ErrorMessageHelper.toFriendlyMessage(ex, "saving farmer bill");
        assertTrue(friendly.contains("MySQL service is running"));
        assertFalse(friendly.contains("08S01"));
    }

    @Test
    @DisplayName("Should preserve readable validation messages verbatim")
    void testBusinessValidationMessagePreserved() {
        IllegalArgumentException ex = new IllegalArgumentException("Allocation amount cannot exceed remaining bill balance.");
        assertEquals("Allocation amount cannot exceed remaining bill balance.",
                ErrorMessageHelper.toFriendlyMessage(ex, "recording payment"));
    }

    @Test
    @DisplayName("Should translate duplicate and printer failures cleanly")
    void testDuplicateAndPrinterMessages() {
        String dup = ErrorMessageHelper.toFriendlyMessage(new RuntimeException("Duplicate entry 'INV-001'"), "saving invoice");
        assertTrue(dup.toLowerCase().contains("already exists"));

        String printErr = ErrorMessageHelper.toFriendlyMessage(new RuntimeException("No print service found for printer"), "printing bill");
        assertTrue(printErr.toLowerCase().contains("printer"));
        assertTrue(printErr.contains("Save PDF"));
    }
}
