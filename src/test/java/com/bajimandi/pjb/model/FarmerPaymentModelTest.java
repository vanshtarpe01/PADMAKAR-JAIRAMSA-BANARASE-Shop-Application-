package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Farmer Payment and Ledger Models Unit Tests")
class FarmerPaymentModelTest {

    @Test
    @DisplayName("FarmerPayment computes allocated amount and unallocated advance correctly")
    void testFarmerPaymentCalculations() {
        FarmerPayment payment = new FarmerPayment();
        payment.setPaymentId(15L);
        payment.setFarmerId(101L);
        payment.setPaymentDate(LocalDate.of(2026, 11, 8));
        payment.setAmount(new BigDecimal("15000.00"));
        payment.setPaymentMode("CASH");

        PaymentAllocation alloc1 = new PaymentAllocation(1L, 15L, 201L, new BigDecimal("6000.00"));
        PaymentAllocation alloc2 = new PaymentAllocation(2L, 15L, 202L, new BigDecimal("4500.00"));
        payment.setAllocations(List.of(alloc1, alloc2));

        assertEquals(new BigDecimal("10500.00"), payment.getAllocatedAmount());
        assertEquals(new BigDecimal("4500.00"), payment.getUnallocatedAdvance());

        assertEquals("PAY-00015", payment.getPaymentNumber());
        assertEquals("08/11/2026", payment.getFormattedDate());
        assertTrue(payment.getFormattedAmount().contains("15,000.00"));
        assertTrue(payment.getFormattedAllocatedAmount().contains("10,500.00"));
        assertTrue(payment.getFormattedUnallocatedAdvance().contains("4,500.00"));
    }

    @Test
    @DisplayName("FarmerPayment with no allocations is 100% advance")
    void testFarmerPaymentZeroAllocationsAdvance() {
        FarmerPayment payment = new FarmerPayment();
        payment.setPaymentId(20L);
        payment.setAmount(new BigDecimal("8000.00"));
        payment.setAllocations(List.of());

        assertEquals(0, payment.getAllocatedAmount().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("8000.00"), payment.getUnallocatedAdvance());
    }

    @Test
    @DisplayName("FarmerPayment uses SQL totalAllocatedSummary when detail allocation list is omitted in search")
    void testFarmerPaymentSummaryAllocationFallback() {
        FarmerPayment payment = new FarmerPayment();
        payment.setPaymentId(21L);
        payment.setAmount(new BigDecimal("8000.00"));
        payment.setTotalAllocatedSummary(new BigDecimal("7657.00"));

        assertEquals(new BigDecimal("7657.00"), payment.getAllocatedAmount());
        assertEquals(new BigDecimal("343.00"), payment.getUnallocatedAdvance());
    }

    @Test
    @DisplayName("PaymentAllocation formatted strings and helpers")
    void testPaymentAllocationModel() {
        PaymentAllocation alloc = new PaymentAllocation();
        alloc.setAllocationId(1L);
        alloc.setPaymentId(5L);
        alloc.setBillId(10L);
        alloc.setAllocatedAmount(new BigDecimal("2500.50"));
        alloc.setBillNumber("BILL-00010");
        alloc.setBillDate(LocalDate.of(2026, 11, 5));
        alloc.setBillNetPayable(new BigDecimal("5000.00"));

        assertEquals("BILL-00010", alloc.getBillNumber());
        assertEquals("05/11/2026", alloc.getFormattedBillDate());
        assertTrue(alloc.getFormattedAllocatedAmount().contains("2,500.50"));
        assertTrue(alloc.getFormattedBillNetPayable().contains("5,000.00"));
    }

    @Test
    @DisplayName("EligibleBillItem calculates remaining outstanding correctly")
    void testEligibleBillItem() {
        EligibleBillItem item = new EligibleBillItem(
                10L,
                "BILL-00010",
                LocalDate.of(2026, 11, 1),
                new BigDecimal("12000.00"),
                new BigDecimal("5000.00")
        );

        assertEquals(new BigDecimal("7000.00"), item.getRemainingOutstanding());
        assertTrue(item.isPartiallyPaid());
        assertFalse(item.isFullyPaid());

        // Allocate remaining
        item.setAmountToAllocate(new BigDecimal("7000.00"));
        assertEquals(new BigDecimal("7000.00"), item.getAmountToAllocate());
    }

    @Test
    @DisplayName("FarmerLedgerEntry model debit, credit and balance formatting")
    void testFarmerLedgerEntry() {
        FarmerLedgerEntry entry = new FarmerLedgerEntry();
        entry.setDate(LocalDate.of(2026, 11, 3));
        entry.setTransactionType("BILL");
        entry.setReferenceNumber("BILL-00045");
        entry.setDescription("Produce sale - 20 bags Soyabean");
        entry.setDebit(new BigDecimal("35000.00"));
        entry.setCredit(BigDecimal.ZERO);
        entry.setRunningBalance(new BigDecimal("35000.00"));

        assertEquals("03/11/2026", entry.getFormattedDate());
        assertTrue(entry.getFormattedDebit().contains("35,000.00"));
        assertTrue(entry.getFormattedRunningBalance().contains("35,000.00"));
    }

    @Test
    @DisplayName("FarmerLedgerStatement totals and formatting")
    void testFarmerLedgerStatement() {
        FarmerLedgerStatement statement = new FarmerLedgerStatement();
        statement.setFarmerId(101L);
        statement.setOpeningBalance(new BigDecimal("5000.00"));
        statement.setPeriodBills(new BigDecimal("20000.00"));
        statement.setPeriodPayments(new BigDecimal("15000.00"));
        statement.setClosingBalance(new BigDecimal("10000.00"));
        statement.setFarmerAdvance(new BigDecimal("2000.00"));

        assertTrue(statement.getFormattedOpeningBalance().contains("5,000.00"));
        assertTrue(statement.getFormattedPeriodBills().contains("20,000.00"));
        assertTrue(statement.getFormattedPeriodPayments().contains("15,000.00"));
        assertTrue(statement.getFormattedClosingBalance().contains("10,000.00"));
        assertTrue(statement.getFormattedFarmerAdvance().contains("2,000.00"));
    }
}

