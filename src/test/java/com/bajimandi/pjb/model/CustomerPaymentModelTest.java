package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Customer Payment and Udhari Ledger Model Tests")
class CustomerPaymentModelTest {

    @Test
    @DisplayName("CustomerPayment computes allocated amount and unallocated advance correctly")
    void testCustomerPaymentCalculations() {
        CustomerPayment payment = new CustomerPayment();
        payment.setPaymentId(10L);
        payment.setPaymentNumber("CPAY-202611-0010");
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.of(2026, 11, 8));
        payment.setAmount(new BigDecimal("25000.00"));
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("NEFT-889922");
        payment.setNotes("Advance and invoice payment");
        payment.setCustomerName("Sunil Traders");
        payment.setCustomerBusiness("Sunil Trading Co.");
        payment.setCustomerVillage("Malkapur");

        CustomerPaymentAllocation a1 = new CustomerPaymentAllocation(10L, 1L, new BigDecimal("12000.00"));
        CustomerPaymentAllocation a2 = new CustomerPaymentAllocation(10L, 2L, new BigDecimal("8000.00"));
        payment.setAllocations(List.of(a1, a2));

        assertEquals(new BigDecimal("20000.00"), payment.getTotalAllocated());
        assertEquals(new BigDecimal("5000.00"), payment.getUnallocatedAdvance());

        assertEquals("CPAY-202611-0010", payment.getPaymentNumber());
        assertEquals("08/11/2026", payment.getFormattedDate());
        assertTrue(payment.getFormattedAmount().contains("25,000.00"));
        assertTrue(payment.getFormattedAllocatedAmount().contains("20,000.00"));
        assertTrue(payment.getFormattedUnallocatedAdvance().contains("5,000.00"));
        assertTrue(payment.isActive());
        assertFalse(payment.isReversed());
    }

    @Test
    @DisplayName("CustomerPayment with no allocations is 100% advance")
    void testCustomerPaymentZeroAllocationsAdvance() {
        CustomerPayment payment = new CustomerPayment();
        payment.setPaymentId(5L);
        payment.setAmount(new BigDecimal("15000.00"));
        payment.setAllocations(List.of());

        assertEquals(0, payment.getTotalAllocated().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("15000.00"), payment.getUnallocatedAdvance());
        assertTrue(payment.getFormattedUnallocatedAdvance().contains("15,000.00"));
    }

    @Test
    @DisplayName("CustomerPayment uses SQL totalAllocatedSummary when detail allocation list is not eagerly loaded")
    void testCustomerPaymentSummaryAllocationFallback() {
        CustomerPayment payment = new CustomerPayment();
        payment.setPaymentId(9L);
        payment.setAmount(new BigDecimal("10000.00"));
        payment.setTotalAllocatedSummary(new BigDecimal("6500.00"));

        assertEquals(new BigDecimal("6500.00"), payment.getTotalAllocated());
        assertEquals(new BigDecimal("3500.00"), payment.getUnallocatedAdvance());
    }

    @Test
    @DisplayName("CustomerPayment active and reversed status helpers")
    void testCustomerPaymentReversalStatus() {
        CustomerPayment payment = new CustomerPayment();
        payment.setPaymentId(15L);
        payment.setStatus("ACTIVE");
        assertTrue(payment.isActive());
        assertFalse(payment.isReversed());

        payment.setStatus("REVERSED");
        payment.setReversedAt(LocalDateTime.of(2026, 11, 8, 14, 30));
        payment.setReversalReason("Cheque returned unpaid");
        payment.setReversedBy(1L);

        assertFalse(payment.isActive());
        assertTrue(payment.isReversed());
        assertEquals("Cheque returned unpaid", payment.getReversalReason());
        assertEquals(1L, payment.getReversedBy());
        assertNotNull(payment.getReversedAt());
    }

    @Test
    @DisplayName("CustomerPaymentAllocation remaining balance calculation and helpers")
    void testCustomerPaymentAllocationModel() {
        CustomerPaymentAllocation alloc = new CustomerPaymentAllocation();
        alloc.setAllocationId(1L);
        alloc.setReceiptId(10L);
        alloc.setSaleId(100L);
        alloc.setAllocatedAmount(new BigDecimal("4000.00"));
        alloc.setInvoiceNo("SINV-202611-0001");
        alloc.setSaleDate(LocalDate.of(2026, 11, 5));
        alloc.setInvoiceNetTotal(new BigDecimal("10000.00"));
        alloc.setInvoiceAlreadyAllocated(new BigDecimal("2000.00"));

        // Net (10000) - Already (2000) = 8000 remaining on invoice
        assertEquals(new BigDecimal("8000.00"), alloc.getRemainingBalance());
        assertEquals("SINV-202611-0001", alloc.getInvoiceNo());
        assertEquals("05/11/2026", alloc.getFormattedSaleDate());
        assertTrue(alloc.getFormattedAllocatedAmount().contains("4,000.00"));
        assertTrue(alloc.getFormattedInvoiceNetTotal().contains("10,000.00"));
        assertTrue(alloc.getFormattedRemainingBalance().contains("8,000.00"));
    }

    @Test
    @DisplayName("EligibleSaleInvoiceItem pending amount and status checks")
    void testEligibleSaleInvoiceItem() {
        EligibleSaleInvoiceItem item = new EligibleSaleInvoiceItem(
                50L,
                "SINV-202611-0050",
                LocalDate.of(2026, 11, 2),
                new BigDecimal("15000.00"),
                new BigDecimal("5000.00")
        );

        assertEquals(new BigDecimal("10000.00"), item.getPendingAmount());
        assertTrue(item.isPartiallyPaid());
        assertFalse(item.isFullyPaid());

        // Allocate remaining
        item.setAmountToAllocate(new BigDecimal("10000.00"));
        assertEquals(new BigDecimal("10000.00"), item.getAmountToAllocate());

        // Unpaid invoice
        EligibleSaleInvoiceItem unpaid = new EligibleSaleInvoiceItem(
                51L,
                "SINV-202611-0051",
                LocalDate.of(2026, 11, 3),
                new BigDecimal("8000.00"),
                BigDecimal.ZERO
        );
        assertEquals(new BigDecimal("8000.00"), unpaid.getPendingAmount());
        assertFalse(unpaid.isPartiallyPaid());
        assertFalse(unpaid.isFullyPaid());
    }

    @Test
    @DisplayName("CustomerLedgerEntry type helpers and formatting")
    void testCustomerLedgerEntry() {
        CustomerLedgerEntry saleEntry = new CustomerLedgerEntry(
                1L, LocalDate.of(2026, 11, 1), "SALE", "SINV-001",
                "Customer Sale Invoice", new BigDecimal("12500.00"), BigDecimal.ZERO,
                LocalDateTime.of(2026, 11, 1, 10, 0)
        );
        saleEntry.setRunningBalance(new BigDecimal("12500.00"));

        assertTrue(saleEntry.isSale());
        assertFalse(saleEntry.isPayment());
        assertFalse(saleEntry.isOpeningBalance());
        assertTrue(saleEntry.getFormattedDebit().contains("12,500.00"));
        assertEquals("-", saleEntry.getFormattedCredit());
        assertTrue(saleEntry.getFormattedRunningBalance().contains("12,500.00"));

        CustomerLedgerEntry payEntry = new CustomerLedgerEntry(
                2L, LocalDate.of(2026, 11, 2), "PAYMENT", "CPAY-001",
                "Payment via UPI", BigDecimal.ZERO, new BigDecimal("10000.00"),
                LocalDateTime.of(2026, 11, 2, 11, 0)
        );
        payEntry.setRunningBalance(new BigDecimal("2500.00"));

        assertFalse(payEntry.isSale());
        assertTrue(payEntry.isPayment());
        assertFalse(payEntry.isOpeningBalance());
        assertEquals("-", payEntry.getFormattedDebit());
        assertTrue(payEntry.getFormattedCredit().contains("10,000.00"));
        assertTrue(payEntry.getFormattedRunningBalance().contains("2,500.00"));

        CustomerLedgerEntry obEntry = new CustomerLedgerEntry(
                0L, LocalDate.of(2026, 11, 1), "OPENING_BALANCE", "OB-001",
                "Opening Balance", new BigDecimal("5000.00"), BigDecimal.ZERO, null
        );
        assertTrue(obEntry.isOpeningBalance());
    }

    @Test
    @DisplayName("CustomerLedgerStatement aggregates and formatters")
    void testCustomerLedgerStatement() {
        CustomerLedgerStatement statement = new CustomerLedgerStatement();
        statement.setCustomerId(101L);
        statement.setCustomerName("Deepak Traders");
        statement.setCustomerBusiness("Deepak Agro Agencies");
        statement.setOpeningOutstanding(new BigDecimal("10000.00"));
        statement.setPeriodSalesTotal(new BigDecimal("50000.00"));
        statement.setPeriodAllocatedTotal(new BigDecimal("40000.00"));
        statement.setPeriodPaymentsReceivedTotal(new BigDecimal("45000.00"));
        statement.setClosingOutstandingUdhari(new BigDecimal("20000.00")); // 10000 + 50000 - 40000
        statement.setTotalCustomerAdvance(new BigDecimal("5000.00"));

        assertTrue(statement.getFormattedOpeningOutstanding().contains("10,000.00"));
        assertTrue(statement.getFormattedPeriodSales().contains("50,000.00"));
        assertTrue(statement.getFormattedPeriodAllocated().contains("40,000.00"));
        assertTrue(statement.getFormattedPeriodPaymentsReceived().contains("45,000.00"));
        assertTrue(statement.getFormattedClosingOutstanding().contains("20,000.00"));
        assertTrue(statement.getFormattedTotalCustomerAdvance().contains("5,000.00"));
    }
}

