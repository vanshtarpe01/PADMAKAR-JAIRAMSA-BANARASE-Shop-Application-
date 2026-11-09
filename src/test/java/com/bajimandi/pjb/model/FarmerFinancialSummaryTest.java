package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class FarmerFinancialSummaryTest {

    @Test
    @DisplayName("Empty financial summary should have all zero values")
    void testEmptySummary() {
        FarmerFinancialSummary summary = FarmerFinancialSummary.empty();

        assertEquals(BigDecimal.ZERO, summary.getTotalBillsAmount());
        assertEquals(0, summary.getFinalizedBillsCount());
        assertEquals(BigDecimal.ZERO, summary.getTotalPaymentsAmount());
        assertEquals(BigDecimal.ZERO, summary.getTotalAllocatedAmount());
        assertEquals(BigDecimal.ZERO, summary.getOutstandingPayable());
        assertEquals(BigDecimal.ZERO, summary.getUnallocatedAdvance());
        assertFalse(summary.hasOutstandingDebt());
        assertFalse(summary.hasUnallocatedAdvance());
        assertFalse(summary.hasUnresolvedBalance());
    }

    @Test
    @DisplayName("Payable calculated when bills exceed payments")
    void testPayableCalculation() {
        // Bills: 15,000, Payments: 10,000 -> Payable: 5,000, Advance: 0
        FarmerFinancialSummary summary = new FarmerFinancialSummary(
                new BigDecimal("15000.00"), 3, new BigDecimal("10000.00"), new BigDecimal("10000.00")
        );

        assertEquals(new BigDecimal("15000.00"), summary.getTotalBillsAmount());
        assertEquals(3, summary.getFinalizedBillsCount());
        assertEquals(new BigDecimal("10000.00"), summary.getTotalPaymentsAmount());
        assertEquals(new BigDecimal("5000.00"), summary.getOutstandingPayable());
        assertEquals(0, summary.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
        assertTrue(summary.hasOutstandingDebt());
        assertFalse(summary.hasUnallocatedAdvance());
        assertTrue(summary.hasUnresolvedBalance());
    }

    @Test
    @DisplayName("Advance calculated when payments exceed bills")
    void testAdvanceCalculation() {
        // Bills: 5,000, Payments: 12,000 -> Payable: 0, Advance: 7,000
        FarmerFinancialSummary summary = new FarmerFinancialSummary(
                new BigDecimal("5000.00"), 1, new BigDecimal("12000.00"), new BigDecimal("5000.00")
        );

        assertEquals(new BigDecimal("5000.00"), summary.getTotalBillsAmount());
        assertEquals(new BigDecimal("12000.00"), summary.getTotalPaymentsAmount());
        assertEquals(0, summary.getOutstandingPayable().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("7000.00"), summary.getUnallocatedAdvance());
        assertFalse(summary.hasOutstandingDebt());
        assertTrue(summary.hasUnallocatedAdvance());
        assertTrue(summary.hasUnresolvedBalance());
    }

    @Test
    @DisplayName("Equal bills and payments should result in resolved zero balance")
    void testSettledBalance() {
        FarmerFinancialSummary summary = new FarmerFinancialSummary(
                new BigDecimal("20000.00"), 4, new BigDecimal("20000.00"), new BigDecimal("20000.00")
        );

        assertEquals(0, summary.getOutstandingPayable().compareTo(BigDecimal.ZERO));
        assertEquals(0, summary.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
        assertFalse(summary.hasOutstandingDebt());
        assertFalse(summary.hasUnallocatedAdvance());
        assertFalse(summary.hasUnresolvedBalance());
    }
}

