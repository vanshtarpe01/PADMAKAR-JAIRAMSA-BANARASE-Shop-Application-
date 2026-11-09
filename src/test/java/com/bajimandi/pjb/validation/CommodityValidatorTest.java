package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.model.UnitOfMeasure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CommodityValidatorTest {

    @Test
    @DisplayName("CommodityValidator should succeed for valid produce record")
    void testValidCommodity() {
        Commodity c = new Commodity("Tomato", "टोमॅटो", UnitOfMeasure.CRATE, new BigDecimal("350.00"));
        c.setDescription("Fresh farm produce");

        ValidationResult result = CommodityValidator.validate(c);
        assertTrue(result.isValid(), "Valid commodity should pass validation");
    }

    @Test
    @DisplayName("CommodityValidator should reject null commodity")
    void testNullCommodity() {
        ValidationResult result = CommodityValidator.validate(null);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot be null"));
    }

    @Test
    @DisplayName("CommodityValidator should reject missing or blank commodity name")
    void testMissingName() {
        Commodity c = new Commodity("", "कांदा", UnitOfMeasure.BAG, new BigDecimal("1200.00"));

        ValidationResult result = CommodityValidator.validate(c);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Commodity / Produce name is mandatory"));

        c.setName("   ");
        assertFalse(CommodityValidator.validate(c).isValid());
    }

    @Test
    @DisplayName("CommodityValidator should reject excessively long commodity name")
    void testExcessivelyLongName() {
        Commodity c = new Commodity("A".repeat(101), "कांदा", "KG", "ACTIVE");
        ValidationResult result = CommodityValidator.validate(c);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed 100 characters"));
    }

    @Test
    @DisplayName("CommodityValidator should reject excessively long Marathi name")
    void testExcessivelyLongMarathiName() {
        Commodity c = new Commodity("Wheat", "म".repeat(101), "KG", "ACTIVE");
        ValidationResult result = CommodityValidator.validate(c);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed 100 characters"));
    }

    @Test
    @DisplayName("CommodityValidator should reject missing unit of measure")
    void testMissingUnit() {
        Commodity c = new Commodity();
        c.setName("Wheat");
        c.setUnit(null);

        ValidationResult result = CommodityValidator.validate(c);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Unit of measure must be specified"));
    }

    @Test
    @DisplayName("CommodityValidator should reject excessively long description")
    void testExcessivelyLongDescription() {
        Commodity c = new Commodity("Wheat", "गहू", "KG", "ACTIVE");
        c.setDescription("D".repeat(501));

        ValidationResult result = CommodityValidator.validate(c);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Description cannot exceed 500 characters"));
    }

    @Test
    @DisplayName("CommodityValidator should reject negative default rate")
    void testNegativeRate() {
        Commodity c = new Commodity("Potato", "बटाटा", UnitOfMeasure.BAG, new BigDecimal("-50.00"));

        ValidationResult result = CommodityValidator.validate(c);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Default rate cannot be negative"));
    }
}
