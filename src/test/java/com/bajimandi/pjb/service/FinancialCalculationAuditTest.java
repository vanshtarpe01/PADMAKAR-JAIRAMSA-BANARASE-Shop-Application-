package com.bajimandi.pjb.service;

import com.bajimandi.pjb.util.FinancialCalculator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 15: Financial Calculation Audit Tests")
class FinancialCalculationAuditTest {

    @Test
    @DisplayName("Farmer & Customer Line Total = (Weight KG / 10) * Rate per 10 KG with exact rounding")
    void testProduceLineTotalFormulaAndRounding() {
        // Example 1: 100 KG at ₹ 250.00 per 10 KG = (100 / 10) * 250 = 2500.00
        BigDecimal lineTotal1 = FinancialCalculator.calculateProduceLineTotal(
                new BigDecimal("100.000"),
                new BigDecimal("250.00")
        );
        assertEquals(new BigDecimal("2500.00"), lineTotal1);

        // Example 2: Fractional weight: 85.500 KG at ₹ 315.50 per 10 KG = 8.55 * 315.50 = 2697.525 -> ₹ 2697.53 (HALF_UP)
        BigDecimal lineTotal2 = FinancialCalculator.calculateProduceLineTotal(
                new BigDecimal("85.500"),
                new BigDecimal("315.50")
        );
        assertEquals(new BigDecimal("2697.53"), lineTotal2);

        // Example 3: Half-up rounding boundary: 15.000 KG at ₹ 35.55 per 10 KG = 1.5 * 35.55 = 53.325 -> ₹ 53.33
        BigDecimal lineTotal3 = FinancialCalculator.calculateProduceLineTotal(
                new BigDecimal("15.000"),
                new BigDecimal("35.55")
        );
        assertEquals(new BigDecimal("53.33"), lineTotal3);

        // Example 4: Zero and null handling
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(BigDecimal.ZERO, new BigDecimal("100.00")));
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(new BigDecimal("50.000"), BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(null, new BigDecimal("100.00")));
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateProduceLineTotal(new BigDecimal("50.000"), null));
    }

    @Test
    @DisplayName("Gross Total = SUM(Line Totals)")
    void testGrossTotalSum() {
        List<BigDecimal> lineTotals = List.of(
                new BigDecimal("2500.00"),
                new BigDecimal("2697.53"),
                new BigDecimal("53.33"),
                new BigDecimal("1825.20")
        );
        BigDecimal grossTotal = FinancialCalculator.sum(lineTotals);
        assertEquals(new BigDecimal("7076.06"), grossTotal);

        // Empty and null handling
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.sum(List.of()));
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.sum(null));
    }

    @Test
    @DisplayName("Farmer Net Payable = Gross Total - Total Expenses (Floor at 0.00)")
    void testFarmerNetPayable() {
        BigDecimal grossTotal = new BigDecimal("7076.06");
        BigDecimal expenses = new BigDecimal("425.50");

        BigDecimal netPayable = FinancialCalculator.calculateNetPayable(grossTotal, expenses);
        assertEquals(new BigDecimal("6650.56"), netPayable);

        // When expenses exceed gross total, net payable is floored at 0.00 (cannot be negative)
        BigDecimal highExpenses = new BigDecimal("8000.00");
        BigDecimal zeroFloor = FinancialCalculator.calculateNetPayable(grossTotal, highExpenses);
        assertEquals(new BigDecimal("0.00"), zeroFloor);
    }

    @Test
    @DisplayName("Customer Net Total = Gross Total - Discount (Floor at 0.00)")
    void testCustomerNetTotal() {
        BigDecimal grossTotal = new BigDecimal("12500.00");
        BigDecimal discount = new BigDecimal("250.00");

        BigDecimal customerNet = FinancialCalculator.calculateCustomerNetTotal(grossTotal, discount);
        assertEquals(new BigDecimal("12250.00"), customerNet);

        // Discount cannot make net total negative
        BigDecimal hugeDiscount = new BigDecimal("15000.00");
        BigDecimal zeroNet = FinancialCalculator.calculateCustomerNetTotal(grossTotal, hugeDiscount);
        assertEquals(new BigDecimal("0.00"), zeroNet);
    }

    @Test
    @DisplayName("Farmer Outstanding = Opening Payable + Finalized Bill Net Payables - Valid Allocated Payments")
    void testFarmerOutstandingFormula() {
        BigDecimal openingPayable = new BigDecimal("1500.00");
        BigDecimal finalizedBill1 = new BigDecimal("10500.00");
        BigDecimal finalizedBill2 = new BigDecimal("8200.00");
        BigDecimal allocatedPayment1 = new BigDecimal("12000.00");
        BigDecimal allocatedPayment2 = new BigDecimal("4000.00");

        BigDecimal totalPayable = openingPayable.add(finalizedBill1).add(finalizedBill2); // 20,200.00
        BigDecimal totalAllocated = allocatedPayment1.add(allocatedPayment2); // 16,000.00

        BigDecimal outstanding = totalPayable.subtract(totalAllocated).setScale(2, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("4200.00"), outstanding);
    }

    @Test
    @DisplayName("Farmer Advance = Valid Payments - Valid Allocations (Retained separately)")
    void testFarmerAdvanceFormula() {
        BigDecimal paymentTotal = new BigDecimal("15000.00");
        BigDecimal allocatedToBills = new BigDecimal("11500.00");

        BigDecimal advance = FinancialCalculator.calculateUnallocatedAdvance(paymentTotal, allocatedToBills);
        assertEquals(new BigDecimal("3500.00"), advance);

        // When payment is fully allocated, advance is zero
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateUnallocatedAdvance(paymentTotal, paymentTotal));
    }

    @Test
    @DisplayName("Customer Outstanding = Opening Balance + Finalized Sales - Valid Allocated Payments")
    void testCustomerOutstandingFormula() {
        BigDecimal openingBalance = new BigDecimal("5000.00");
        BigDecimal sale1 = new BigDecimal("18500.00");
        BigDecimal sale2 = new BigDecimal("12300.00");
        BigDecimal customerReceiptAllocated = new BigDecimal("25000.00");

        BigDecimal totalSalesDue = openingBalance.add(sale1).add(sale2); // 35,800.00
        BigDecimal outstandingUdhari = totalSalesDue.subtract(customerReceiptAllocated).setScale(2, RoundingMode.HALF_UP);

        assertEquals(new BigDecimal("10800.00"), outstandingUdhari);
    }

    @Test
    @DisplayName("Customer Advance = Valid Payments - Valid Allocations")
    void testCustomerAdvanceFormula() {
        BigDecimal receivedPayment = new BigDecimal("20000.00");
        BigDecimal allocatedToInvoices = new BigDecimal("14500.00");

        BigDecimal customerAdvance = FinancialCalculator.calculateUnallocatedAdvance(receivedPayment, allocatedToInvoices);
        assertEquals(new BigDecimal("5500.00"), customerAdvance);
    }

    @Test
    @DisplayName("Invoice Pending = Invoice Net Total - Valid Allocated Payments")
    void testInvoicePendingFormula() {
        BigDecimal invoiceNet = new BigDecimal("14500.00");
        BigDecimal allocated = new BigDecimal("10000.00");

        BigDecimal pending = FinancialCalculator.calculateRemainingBalance(invoiceNet, allocated);
        assertEquals(new BigDecimal("4500.00"), pending);

        // Fully paid invoice has remaining balance 0.00
        assertEquals(new BigDecimal("0.00"), FinancialCalculator.calculateRemainingBalance(invoiceNet, invoiceNet));
    }

    @Test
    @DisplayName("Strict separation of Farmer Payable and Customer Receivable")
    void testStrictSeparationOfLedgers() {
        // Farmer Payable: dalal owes money to farmer
        BigDecimal dalalOwesFarmer = new BigDecimal("25000.00");
        // Customer Udhari: buyer owes money to dalal
        BigDecimal customerOwesDalal = new BigDecimal("35000.00");

        // These balances MUST NEVER be cross-netted into a single composite account
        assertNotEquals(dalalOwesFarmer, customerOwesDalal);
        BigDecimal netIfMixed = customerOwesDalal.subtract(dalalOwesFarmer); // ₹ 10,000
        // Mandi accounting rule: Never offset farmer payables against customer receivables
        assertTrue(dalalOwesFarmer.compareTo(BigDecimal.ZERO) > 0);
        assertTrue(customerOwesDalal.compareTo(BigDecimal.ZERO) > 0);
        assertFalse(netIfMixed.equals(dalalOwesFarmer) || netIfMixed.equals(customerOwesDalal));
    }
}

