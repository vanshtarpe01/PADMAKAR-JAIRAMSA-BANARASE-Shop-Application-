package com.bajimandi.pjb.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Report Service Validation & Invariant Tests")
class ReportServiceTest {

    private final ReportService reportService = ReportService.getInstance();

    @Test
    @DisplayName("Should validate that fromDate cannot be null when date range is required")
    void testNullFromDateValidation() {
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getFarmerSalesReport(1L, null, null, LocalDate.now());
        });
    }

    @Test
    @DisplayName("Should validate that toDate cannot be null when date range is required")
    void testNullToDateValidation() {
        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getFarmerSalesReport(1L, null, LocalDate.now(), null);
        });
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when fromDate is after toDate")
    void testInvalidDateRange() {
        LocalDate from = LocalDate.of(2026, 11, 20);
        LocalDate to = LocalDate.of(2026, 11, 10);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            reportService.getDailyBusinessSummaries(from, to);
        });
        assertTrue(ex.getMessage().contains("cannot be after"), "Exception message should indicate order violation");
    }

    @Test
    @DisplayName("Should validate date range for monthly summaries")
    void testMonthlyDateRangeValidation() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 1, 1);

        assertThrows(IllegalArgumentException.class, () -> {
            reportService.getMonthlyBusinessSummaries(from, to);
        });
    }
}

