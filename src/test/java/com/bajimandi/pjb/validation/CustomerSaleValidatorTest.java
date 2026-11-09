package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.CustomerSale;
import com.bajimandi.pjb.model.CustomerSaleItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerSaleValidator Unit Tests")
class CustomerSaleValidatorTest {

    @Test
    @DisplayName("Should pass for valid customer sale with items")
    void testValidCustomerSale() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(LocalDate.now());
        sale.setGrossTotal(new BigDecimal("10000.00"));
        sale.setDiscountAmount(new BigDecimal("200.00"));
        sale.setNetTotal(new BigDecimal("9800.00"));

        CustomerSaleItem item = new CustomerSaleItem(10L, "Wheat", new BigDecimal("500.000"), new BigDecimal("200.00"));
        sale.setItems(List.of(item));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertTrue(result.isValid(), "Valid customer sale should pass validation");
    }

    @Test
    @DisplayName("Should reject sale without selected customer")
    void testMissingCustomer() {
        CustomerSale sale = new CustomerSale();
        sale.setSaleDate(LocalDate.now());
        sale.setItems(List.of(new CustomerSaleItem(10L, "Gram", new BigDecimal("100.000"), new BigDecimal("300.00"))));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Customer / Buyer selection is mandatory"));
    }

    @Test
    @DisplayName("Should reject sale without sale date")
    void testMissingSaleDate() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(null);
        sale.setItems(List.of(new CustomerSaleItem(10L, "Gram", new BigDecimal("100.000"), new BigDecimal("300.00"))));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Sale date is mandatory"));
    }

    @Test
    @DisplayName("Should reject sale with empty line items")
    void testEmptyItems() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(LocalDate.now());
        sale.setItems(List.of());

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("At least one commodity sale item is required"));
    }

    @Test
    @DisplayName("Should reject line item with zero or negative quantity in KG")
    void testZeroQuantityKg() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(LocalDate.now());

        CustomerSaleItem item = new CustomerSaleItem(10L, "Soybean", BigDecimal.ZERO, new BigDecimal("400.00"));
        sale.setItems(List.of(item));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Quantity in KG must be greater than zero"));
    }

    @Test
    @DisplayName("Should reject line item with negative rate")
    void testNegativeRate() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(LocalDate.now());

        CustomerSaleItem item = new CustomerSaleItem(10L, "Soybean", new BigDecimal("100.000"), new BigDecimal("-50.00"));
        sale.setItems(List.of(item));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Rate per 10 KG cannot be negative"));
    }

    @Test
    @DisplayName("Should reject negative discount")
    void testNegativeDiscount() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(LocalDate.now());
        sale.setDiscountAmount(new BigDecimal("-100.00"));
        sale.setItems(List.of(new CustomerSaleItem(10L, "Onion", new BigDecimal("100.000"), new BigDecimal("150.00"))));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Discount amount cannot be negative"));
    }

    @Test
    @DisplayName("Should reject discount exceeding gross total")
    void testDiscountExceedingGross() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(1L);
        sale.setSaleDate(LocalDate.now());
        sale.setGrossTotal(new BigDecimal("1000.00"));
        sale.setDiscountAmount(new BigDecimal("1200.00"));
        sale.setItems(List.of(new CustomerSaleItem(10L, "Onion", new BigDecimal("100.000"), new BigDecimal("100.00"))));

        ValidationResult result = CustomerSaleValidator.validate(sale);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed gross total"));
    }
}

