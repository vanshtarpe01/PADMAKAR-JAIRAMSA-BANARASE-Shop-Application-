package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.Farmer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class FarmerValidatorTest {

    @Test
    @DisplayName("FarmerValidator should succeed for valid farmer record")
    void testValidFarmer() {
        Farmer farmer = new Farmer("F0001", "Ramesh Tukaram Patil", "Shirpur", "9822334455");
        farmer.setOpeningBalance(new BigDecimal("1000.00"));
        farmer.setCurrentBalance(new BigDecimal("1000.00"));
        farmer.setIfscCode("SBIN0001234");

        ValidationResult result = FarmerValidator.validate(farmer);
        assertTrue(result.isValid(), "Valid farmer should pass validation");
    }

    @Test
    @DisplayName("FarmerValidator should reject missing name or village")
    void testMissingMandatoryFields() {
        Farmer farmer = new Farmer();
        farmer.setName("   ");
        farmer.setVillage("");

        ValidationResult result = FarmerValidator.validate(farmer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Farmer name is mandatory"));
        assertTrue(result.getAllErrorsJoined().contains("Village / location is mandatory"));
    }

    @Test
    @DisplayName("FarmerValidator should reject invalid mobile number")
    void testInvalidMobileNumber() {
        Farmer farmer = new Farmer("F0002", "Suresh Patil", "Dindori", "12345"); // Invalid Indian phone

        ValidationResult result = FarmerValidator.validate(farmer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Mobile number must be a valid 10-digit Indian mobile number"));
    }

    @Test
    @DisplayName("FarmerValidator should reject invalid IFSC code format")
    void testInvalidIfscCode() {
        Farmer farmer = new Farmer("F0003", "Kishor Wagh", "Pimpalgaon", "9822112233");
        farmer.setIfscCode("INVALID_IFSC");

        ValidationResult result = FarmerValidator.validate(farmer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("IFSC code format is invalid"));
    }

    @Test
    @DisplayName("FarmerValidator should reject null balance values")
    void testNullBalances() {
        Farmer farmer = new Farmer("F0004", "Gopal Shinde", "Sinnar", "9822112244");
        farmer.setOpeningBalance(null);
        farmer.setCurrentBalance(null);

        ValidationResult result = FarmerValidator.validate(farmer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Opening balance cannot be null"));
        assertTrue(result.getAllErrorsJoined().contains("Current balance cannot be null"));
    }
}

