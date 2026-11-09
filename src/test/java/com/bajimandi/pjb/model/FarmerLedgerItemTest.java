package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class FarmerLedgerItemTest {

    @Test
    @DisplayName("FarmerLedgerItem should format amounts and types correctly")
    void testLedgerItemFormatting() {
        LocalDate date = LocalDate.of(2026, 3, 15);
        FarmerLedgerItem billItem = new FarmerLedgerItem(
                date, "BILL", "PJB-001", "Produce Patti: Tomato 50 bags",
                BigDecimal.ZERO, new BigDecimal("25000.00"), new BigDecimal("25000.00")
        );

        assertTrue(billItem.isBill());
        assertFalse(billItem.isPayment());
        assertEquals("15/03/2026", billItem.getFormattedDate());
        assertEquals("-", billItem.getFormattedDebit());
        assertEquals("₹ 25,000.00", billItem.getFormattedCredit());
        assertEquals("₹ 25,000.00", billItem.getFormattedRunningBalance());

        FarmerLedgerItem paymentItem = new FarmerLedgerItem(
                date.plusDays(1), "PAYMENT", "PAY-101", "Payment via CASH",
                new BigDecimal("10000.00"), BigDecimal.ZERO, new BigDecimal("15000.00")
        );

        assertFalse(paymentItem.isBill());
        assertTrue(paymentItem.isPayment());
        assertEquals("₹ 10,000.00", paymentItem.getFormattedDebit());
        assertEquals("-", paymentItem.getFormattedCredit());
        assertEquals("₹ 15,000.00", paymentItem.getFormattedRunningBalance());
    }
}

