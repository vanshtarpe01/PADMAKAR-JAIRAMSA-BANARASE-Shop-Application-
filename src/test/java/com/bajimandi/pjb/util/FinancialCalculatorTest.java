package com.bajimandi.pjb.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FinancialCalculatorTest {

    @Test
    @DisplayName("Line total calculation: (net_weight_kg / 10) * rate_per_10kg")
    void testProduceLineTotalCalculation() {
        // Example 1: 52.500 kg at ₹240.00 per 10 kg -> 5.25 * 240 = 1260.00
        BigDecimal weight1 = new BigDecimal("52.500");
        BigDecimal rate1 = new BigDecimal("240.00");
        BigDecimal lineTotal1 = FinancialCalculator.calculateProduceLineTotal(weight1, rate1);
        assertEquals(new BigDecimal("1260.00"), lineTotal1);

        // Example 2: 125.000 kg at ₹320.50 per 10 kg -> 12.5 * 320.50 = 4006.25
        BigDecimal weight2 = new BigDecimal("125.000");
        BigDecimal rate2 = new BigDecimal("320.50");
        BigDecimal lineTotal2 = FinancialCalculator.calculateProduceLineTotal(weight2, rate2);
        assertEquals(new BigDecimal("4006.25"), lineTotal2);

        // Zero or negative input handling
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(BigDecimal.ZERO, rate1));
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(weight1, BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(null, rate1));
    }

    @Test
    @DisplayName("Farmer Net Payable: gross_total - expense_total")
    void testNetPayableCalculation() {
        BigDecimal gross = new BigDecimal("15000.00");
        BigDecimal expenses = new BigDecimal("950.00"); // Hamali, Tolai, etc.

        BigDecimal netPayable = FinancialCalculator.calculateNetPayable(gross, expenses);
        assertEquals(new BigDecimal("14050.00"), netPayable);
    }

    @Test
    @DisplayName("Customer Net Total: gross_total - discount_amount")
    void testCustomerNetTotalCalculation() {
        BigDecimal gross = new BigDecimal("8500.00");
        BigDecimal discount = new BigDecimal("120.00");

        BigDecimal netTotal = FinancialCalculator.calculateCustomerNetTotal(gross, discount);
        assertEquals(new BigDecimal("8380.00"), netTotal);
    }

    @Test
    @DisplayName("Unallocated advance calculation: total_amount - allocated_amount")
    void testUnallocatedAdvanceCalculation() {
        BigDecimal payment = new BigDecimal("10000.00");
        BigDecimal allocated = new BigDecimal("7500.00");

        BigDecimal advance = FinancialCalculator.calculateUnallocatedAdvance(payment, allocated);
        assertEquals(new BigDecimal("2500.00"), advance);

        // Fully allocated
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateUnallocatedAdvance(payment, payment));
    }

    @Test
    @DisplayName("Sum of monetary amounts list")
    void testSumAmounts() {
        List<BigDecimal> amounts = List.of(
            new BigDecimal("1200.50"),
            new BigDecimal("350.25"),
            new BigDecimal("449.25")
        );
        BigDecimal total = FinancialCalculator.sum(amounts);
        assertEquals(new BigDecimal("2000.00"), total);
    }
}

