package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Commodity Model Unit Tests")
class CommodityTest {

    @Test
    @DisplayName("Should create commodity with default values and verify getters/setters")
    void testCommodityCreation() {
        Commodity c = new Commodity("Wheat", "गहू", "KG", "ACTIVE");
        c.setId(5L);
        c.setDescription("Sharbati wheat variety");
        c.setCreatedAt(LocalDateTime.of(2026, 11, 7, 10, 30));

        assertEquals(5L, c.getId());
        assertEquals(5L, c.getCommodityId());
        assertEquals("C0005", c.getFormattedCode());
        assertEquals("Wheat", c.getName());
        assertEquals("Wheat", c.getCommodityName());
        assertEquals("गहू", c.getMarathiName());
        assertEquals("गहू", c.getLocalName());
        assertEquals("KG", c.getUnit());
        assertEquals("KG", c.getDefaultUnit().name());
        assertEquals("Sharbati wheat variety", c.getDescription());
        assertEquals("ACTIVE", c.getStatus());
        assertTrue(c.isActive());
        assertEquals("07/11/2026", c.getFormattedCreatedAt());
    }

    @Test
    @DisplayName("Inactive status should reflect in isActive()")
    void testInactiveStatus() {
        Commodity c = new Commodity();
        c.setStatus("INACTIVE");
        assertFalse(c.isActive());

        c.setStatus("ACTIVE");
        assertTrue(c.isActive());
    }

    @Test
    @DisplayName("FormattedCode should return placeholder if ID is null")
    void testFormattedCodeNullId() {
        Commodity c = new Commodity();
        assertEquals("C----", c.getFormattedCode());
    }

    @Test
    @DisplayName("Legacy constructors and rate helpers should maintain backward compatibility")
    void testLegacyCompatibility() {
        Commodity legacy = new Commodity("Gram", "हरभरा", UnitOfMeasure.BAG, new BigDecimal("4500.00"));
        assertEquals("Gram", legacy.getName());
        assertEquals("हरभरा", legacy.getLocalName());
        assertEquals("BAG", legacy.getUnit());
        assertEquals(new BigDecimal("4500.00"), legacy.getDefaultRate());
    }
}

