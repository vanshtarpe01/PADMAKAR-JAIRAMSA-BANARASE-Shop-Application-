package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerSale Domain Models Unit Tests")
class CustomerSaleModelTest {

    @Test
    @DisplayName("CustomerSaleItem should correctly calculate line total")
    void testCustomerSaleItemLineTotal() {
        CustomerSaleItem item = new CustomerSaleItem();
        item.setCommodityId(1L);
        item.setCommodityName("Wheat");
        item.setQuantityKg(new BigDecimal("250.000"));
        item.setRatePer10Kg(new BigDecimal("350.00"));

        // (250 / 10) * 350 = 25 * 350 = 8,750.00
        assertEquals(0, new BigDecimal("8750.00").compareTo(item.getLineTotal()));
        assertEquals("250.000 KG", item.getFormattedQuantity());
        assertEquals("₹ 8,750.00", item.getFormattedLineTotal());
    }

    @Test
    @DisplayName("CustomerSale should calculate dynamic payment statuses from allocations")
    void testDynamicPaymentStatus() {
        CustomerSale sale = new CustomerSale();
        sale.setNetTotal(new BigDecimal("10000.00"));

        // 1. DRAFT status
        sale.setStatus("DRAFT");
        sale.computeDynamicPaymentStatus();
        assertEquals("DRAFT", sale.getPaymentStatus());

        // 2. FINALIZED with 0 payments
        sale.setStatus("FINALIZED");
        sale.setAmountReceived(BigDecimal.ZERO);
        sale.computeDynamicPaymentStatus();
        assertEquals("UNPAID", sale.getPaymentStatus());
        assertTrue(sale.isUnpaid());
        assertEquals(0, new BigDecimal("10000.00").compareTo(sale.getOutstandingAmount()));

        // 3. FINALIZED with partial payment (₹ 4,000 received)
        sale.setAmountReceived(new BigDecimal("4000.00"));
        sale.computeDynamicPaymentStatus();
        assertEquals("PARTIALLY_PAID", sale.getPaymentStatus());
        assertTrue(sale.isPartiallyPaid());
        assertEquals(0, new BigDecimal("6000.00").compareTo(sale.getOutstandingAmount()));

        // 4. FINALIZED with full payment (₹ 10,000 received)
        sale.setAmountReceived(new BigDecimal("10000.00"));
        sale.computeDynamicPaymentStatus();
        assertEquals("FULLY_PAID", sale.getPaymentStatus());
        assertTrue(sale.isFullyPaid());
        assertEquals(0, BigDecimal.ZERO.compareTo(sale.getOutstandingAmount()));

        // 5. CANCELLED
        sale.setStatus("CANCELLED");
        sale.computeDynamicPaymentStatus();
        assertEquals("CANCELLED", sale.getPaymentStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(sale.getOutstandingAmount()));
    }

    @Test
    @DisplayName("CreditCheckResult should properly detect limit exceedance and calculate headroom")
    void testCreditCheckResult() {
        // Customer limit: 50,000. Current: 30,000. New sale: 15,000. Projected: 45,000. Remaining: 5,000.
        CreditCheckResult r1 = new CreditCheckResult(
                new BigDecimal("50000.00"),
                new BigDecimal("30000.00"),
                new BigDecimal("15000.00")
        );
        assertTrue(r1.hasLimit());
        assertFalse(r1.isExceeded());
        assertEquals(0, new BigDecimal("45000.00").compareTo(r1.getProjectedOutstanding()));
        assertEquals(0, new BigDecimal("5000.00").compareTo(r1.getRemainingCredit()));
        assertEquals(0, BigDecimal.ZERO.compareTo(r1.getExcessAmount()));

        // Customer limit: 50,000. Current: 40,000. New sale: 15,000. Projected: 55,000. Excess: 5,000.
        CreditCheckResult r2 = new CreditCheckResult(
                new BigDecimal("50000.00"),
                new BigDecimal("40000.00"),
                new BigDecimal("15000.00")
        );
        assertTrue(r2.hasLimit());
        assertTrue(r2.isExceeded());
        assertEquals(0, new BigDecimal("55000.00").compareTo(r2.getProjectedOutstanding()));
        assertEquals(0, new BigDecimal("5000.00").compareTo(r2.getExcessAmount()));
        assertEquals(0, new BigDecimal("-5000.00").compareTo(r2.getRemainingCredit()));

        // Unlimited credit (null limit)
        CreditCheckResult r3 = new CreditCheckResult(
                null,
                new BigDecimal("50000.00"),
                new BigDecimal("100000.00")
        );
        assertFalse(r3.hasLimit());
        assertFalse(r3.isExceeded());
        assertNull(r3.getRemainingCredit());
        assertEquals("No Limit (मर्यादा नाही)", r3.getFormattedCreditLimit());
    }
}

