package com.bajimandi.pjb.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidationResultTest {

    @Test
    @DisplayName("ValidationResult success should report valid and empty errors")
    void testSuccessResult() {
        ValidationResult result = ValidationResult.success();
        assertTrue(result.isValid());
        assertFalse(result.hasErrors());
        assertTrue(result.getErrors().isEmpty());
        assertEquals("", result.getFirstError());
    }

    @Test
    @DisplayName("ValidationResult failure should hold error list and joined string")
    void testFailureResult() {
        ValidationResult result = ValidationResult.failure(List.of("Farmer name is required", "Invalid mobile number"));
        assertFalse(result.isValid());
        assertTrue(result.hasErrors());
        assertEquals(2, result.getErrors().size());
        assertEquals("Farmer name is required", result.getFirstError());
        assertTrue(result.getAllErrorsJoined().contains("Farmer name is required"));
        assertTrue(result.getAllErrorsJoined().contains("Invalid mobile number"));
    }
}

