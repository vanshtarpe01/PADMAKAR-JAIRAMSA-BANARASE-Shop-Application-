package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class FarmerTest {

    @Test
    @DisplayName("Farmer entity should initialize with safe non-null defaults")
    void testDefaults() {
        Farmer farmer = new Farmer();

        assertNull(farmer.getId());
        assertEquals("ACTIVE", farmer.getStatus());
        assertTrue(farmer.isActive());
        assertEquals(BigDecimal.ZERO, farmer.getOpeningBalance());
        assertEquals(BigDecimal.ZERO, farmer.getCurrentBalance());
        assertEquals(BigDecimal.ZERO, farmer.getTotalPayable());
        assertEquals(BigDecimal.ZERO, farmer.getTotalPaid());
        assertEquals(BigDecimal.ZERO, farmer.getOutstandingBalance());
        assertEquals(BigDecimal.ZERO, farmer.getUnallocatedAdvance());
        assertEquals(0, farmer.getTotalBillsCount());
        assertEquals("F----", farmer.getFarmerCode());
    }

    @Test
    @DisplayName("Farmer code should be auto-derived from ID when not explicitly set")
    void testFarmerCodeAutoDerivation() {
        Farmer farmer = new Farmer();
        farmer.setId(42L);

        assertEquals("F0042", farmer.getFarmerCode());
        assertEquals(42L, farmer.getFarmerId());

        farmer.setFarmerCode("CUST-99");
        assertEquals("CUST-99", farmer.getFarmerCode());
    }

    @Test
    @DisplayName("Status and active flag should remain synchronized")
    void testStatusSynchronization() {
        Farmer farmer = new Farmer();
        assertTrue(farmer.isActive());
        assertEquals("ACTIVE", farmer.getStatus());

        farmer.setActive(false);
        assertFalse(farmer.isActive());
        assertEquals("INACTIVE", farmer.getStatus());

        farmer.setStatus("active");
        assertTrue(farmer.isActive());
        assertEquals("ACTIVE", farmer.getStatus());

        farmer.setStatus("INACTIVE");
        assertFalse(farmer.isActive());
    }

    @Test
    @DisplayName("Formatted currency getters should produce correct Indian Rupee strings")
    void testFormattedCurrency() {
        Farmer farmer = new Farmer();
        farmer.setTotalPayable(new BigDecimal("150000.00"));
        farmer.setTotalPaid(new BigDecimal("50000.00"));
        farmer.setOutstandingBalance(new BigDecimal("100000.00"));

        assertEquals("₹ 1,50,000.00", farmer.getFormattedTotalPayable());
        assertEquals("₹ 50,000.00", farmer.getFormattedTotalPaid());
        assertEquals("₹ 1,00,000.00", farmer.getFormattedOutstandingBalance());
    }

    @Test
    @DisplayName("Equals and hashCode should evaluate by ID")
    void testEqualsAndHashCode() {
        Farmer f1 = new Farmer();
        f1.setId(10L);
        f1.setName("Ramesh");

        Farmer f2 = new Farmer();
        f2.setId(10L);
        f2.setName("Suresh");

        Farmer f3 = new Farmer();
        f3.setId(20L);

        assertEquals(f1, f2);
        assertNotEquals(f1, f3);
        assertEquals(f1.hashCode(), f2.hashCode());
    }
}

