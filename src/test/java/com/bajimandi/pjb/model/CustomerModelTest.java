package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Customer Model and Financial Summary Unit Tests")
class CustomerModelTest {

    @Test
    @DisplayName("Customer ID should correctly format to C%04d standard")
    void testCustomerCodeFormatting() {
        Customer c1 = new Customer();
        c1.setId(1L);
        assertEquals("C0001", c1.getCustomerCode());

        Customer c2 = new Customer();
        c2.setId(42L);
        assertEquals("C0042", c2.getCustomerCode());

        Customer c3 = new Customer();
        c3.setId(1234L);
        assertEquals("C1234", c3.getCustomerCode());

        Customer cNull = new Customer();
        assertEquals("C----", cNull.getCustomerCode());
    }

    @Test
    @DisplayName("Customer status and active flag helper methods should be consistent")
    void testCustomerStatusAndActive() {
        Customer customer = new Customer();
        customer.setStatus("ACTIVE");
        assertTrue(customer.isActive());

        customer.setActive(false);
        assertEquals("INACTIVE", customer.getStatus());
        assertFalse(customer.isActive());

        customer.setActive(true);
        assertEquals("ACTIVE", customer.getStatus());
        assertTrue(customer.isActive());
    }

    @Test
    @DisplayName("Customer financial summary should strictly apply Mandi accounting formulas")
    void testFinancialSummaryFormulas() {
        Long customerId = 101L;
        String name = "Shree Ganesh Traders";
        BigDecimal openingBal = new BigDecimal("5000.00");
        LocalDate openingDate = LocalDate.of(2026, 1, 1);
        BigDecimal totalSales = new BigDecimal("45000.00");
        int salesCount = 5;
        BigDecimal totalReceipts = new BigDecimal("30000.00");
        BigDecimal allocatedReceipts = new BigDecimal("25000.00");
        BigDecimal creditLimit = new BigDecimal("50000.00");

        CustomerFinancialSummary summary = new CustomerFinancialSummary(
                customerId, name, openingBal, openingDate, totalSales, salesCount,
                totalReceipts, allocatedReceipts, creditLimit
        );

        // Outstanding = 5,000 (opening) + 45,000 (sales) - 25,000 (allocated receipts) = 25,000.00
        assertEquals(0, new BigDecimal("25000.00").compareTo(summary.getOutstandingBalance()));

        // Customer Advance = 30,000 (total receipts) - 25,000 (allocated) = 5,000.00 (segregated)
        assertEquals(0, new BigDecimal("5000.00").compareTo(summary.getCustomerAdvance()));
        assertTrue(summary.hasAdvance());
        assertTrue(summary.hasOutstandingDebt());

        // Available Credit = 50,000 (limit) - 25,000 (outstanding) = 25,000.00
        assertTrue(summary.hasCreditLimit());
        assertEquals(0, new BigDecimal("25000.00").compareTo(summary.getAvailableCredit()));
        assertFalse(summary.isCreditExceeded());
    }

    @Test
    @DisplayName("Financial summary should detect when credit limit is exceeded")
    void testFinancialSummaryCreditExceeded() {
        CustomerFinancialSummary summary = new CustomerFinancialSummary(
                102L, "Overdrawn Buyer",
                new BigDecimal("10000.00"), LocalDate.now(),
                new BigDecimal("50000.00"), 4,
                BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("40000.00") // limit is 40,000
        );

        // Outstanding = 10,000 + 50,000 - 0 = 60,000
        assertEquals(0, new BigDecimal("60000.00").compareTo(summary.getOutstandingBalance()));
        assertTrue(summary.isCreditExceeded());
        // Available credit = 40,000 - 60,000 = -20,000.00
        assertEquals(0, new BigDecimal("-20000.00").compareTo(summary.getAvailableCredit()));
    }

    @Test
    @DisplayName("Financial summary should handle unlimited credit (null limit)")
    void testFinancialSummaryUnlimitedCredit() {
        CustomerFinancialSummary summary = new CustomerFinancialSummary(
                103L, "Unlimited Buyer",
                BigDecimal.ZERO, null,
                new BigDecimal("15000.00"), 2,
                BigDecimal.ZERO, BigDecimal.ZERO,
                null // null credit limit
        );

        assertFalse(summary.hasCreditLimit());
        assertNull(summary.getAvailableCredit());
        assertFalse(summary.isCreditExceeded());
        assertEquals("No Limit (मर्यादा नाही)", summary.getFormattedCreditLimit());
        assertEquals("Unlimited (अमर्यादित)", summary.getFormattedAvailableCredit());
    }

    @Test
    @DisplayName("Customer model credit calculations should mirror summary logic")
    void testCustomerCreditMethods() {
        Customer customer = new Customer();
        customer.setId(5L);
        customer.setName("Kishor Kadam");
        customer.setCreditLimit(new BigDecimal("20000.00"));
        customer.setCurrentOutstanding(new BigDecimal("15000.00"));

        assertTrue(customer.hasCreditLimit());
        assertEquals(0, new BigDecimal("5000.00").compareTo(customer.getAvailableCredit()));
        assertFalse(customer.isCreditExceeded());

        customer.setCurrentOutstanding(new BigDecimal("25000.00"));
        assertTrue(customer.isCreditExceeded());
        assertEquals(0, new BigDecimal("-5000.00").compareTo(customer.getAvailableCredit()));

        customer.setCreditLimit(null);
        assertFalse(customer.hasCreditLimit());
        assertNull(customer.getAvailableCredit());
        assertFalse(customer.isCreditExceeded());
    }

    @Test
    @DisplayName("CustomerActivityItem should correctly identify sale and receipt types")
    void testCustomerActivityItem() {
        CustomerActivityItem saleItem = new CustomerActivityItem(
                1L, LocalDate.of(2026, 3, 10), "SALE", "INV-0012", "Wheat & Soybeans",
                new BigDecimal("12450.00"), "FINALIZED"
        );
        assertTrue(saleItem.isSale());
        assertFalse(saleItem.isReceipt());
        assertEquals("INV-0012", saleItem.getReferenceNumber());
        assertEquals(0, new BigDecimal("12450.00").compareTo(saleItem.getAmount()));

        CustomerActivityItem receiptItem = new CustomerActivityItem(
                2L, LocalDate.of(2026, 3, 11), "RECEIPT", "CR-0004", "Cash Payment",
                new BigDecimal("10000.00"), "VALID"
        );
        assertTrue(receiptItem.isReceipt());
        assertFalse(receiptItem.isSale());
        assertEquals("CR-0004", receiptItem.getReferenceNumber());
    }
}

