package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.Customer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerValidator Unit Tests")
class CustomerValidatorTest {

    @Test
    @DisplayName("Should succeed for valid customer with all fields populated")
    void testValidCustomer() {
        Customer customer = new Customer("C0001", "Santosh Jagtap", "Jagtap Vegetables", "9890123456");
        customer.setVillage("Deulgaon Raja");
        customer.setAddress("Shop 4, Mandi Yard");
        customer.setCreditLimit(new BigDecimal("50000.00"));
        customer.setOpeningBalance(new BigDecimal("5000.00"));
        customer.setOpeningBalanceDate(LocalDate.now().minusDays(10));

        ValidationResult result = CustomerValidator.validate(customer);
        assertTrue(result.isValid(), "Valid customer should pass validation");
    }

    @Test
    @DisplayName("Should succeed for minimal customer with only mandatory name")
    void testMinimalCustomer() {
        Customer customer = new Customer();
        customer.setName("Ganesh Traders");

        ValidationResult result = CustomerValidator.validate(customer);
        assertTrue(result.isValid(), "Minimal customer with name should pass validation");
    }

    @Test
    @DisplayName("Should succeed with null or blank mobile number (optional)")
    void testOptionalMobile() {
        Customer customer1 = new Customer();
        customer1.setName("Ramesh Patil");
        customer1.setMobile(null);
        assertTrue(CustomerValidator.validate(customer1).isValid());

        Customer customer2 = new Customer();
        customer2.setName("Suresh Patil");
        customer2.setMobile("   ");
        assertTrue(CustomerValidator.validate(customer2).isValid());
    }

    @Test
    @DisplayName("Should accept valid formatted mobile numbers with spaces or dashes")
    void testFormattedMobileNumber() {
        Customer customer = new Customer();
        customer.setName("Anil Shinde");
        customer.setMobile("98901-23456");

        ValidationResult result = CustomerValidator.validate(customer);
        assertTrue(result.isValid(), "Cleaned 10-digit mobile number should be valid");
    }

    @Test
    @DisplayName("Should reject missing or blank customer name")
    void testMissingName() {
        Customer customer = new Customer();
        customer.setName("   ");

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Customer / Buyer name is mandatory"));
    }

    @Test
    @DisplayName("Should reject customer name exceeding 150 characters")
    void testNameTooLong() {
        Customer customer = new Customer();
        customer.setName("A".repeat(151));

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("cannot exceed 150 characters"));
    }

    @Test
    @DisplayName("Should reject business name exceeding 150 characters")
    void testBusinessNameTooLong() {
        Customer customer = new Customer();
        customer.setName("Valid Name");
        customer.setBusinessName("B".repeat(151));

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Business / Firm name cannot exceed 150 characters"));
    }

    @Test
    @DisplayName("Should reject village exceeding 100 characters")
    void testVillageTooLong() {
        Customer customer = new Customer();
        customer.setName("Valid Name");
        customer.setVillage("V".repeat(101));

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Village / Town name cannot exceed 100 characters"));
    }

    @Test
    @DisplayName("Should reject invalid mobile number formats")
    void testInvalidMobileNumbers() {
        Customer customer = new Customer();
        customer.setName("Vikas Chavan");

        customer.setMobile("09876"); // Too short
        assertFalse(CustomerValidator.validate(customer).isValid());

        customer.setMobile("1234567890"); // Starts with 1
        assertFalse(CustomerValidator.validate(customer).isValid());

        customer.setMobile("98901234567"); // Too long (11 digits)
        assertFalse(CustomerValidator.validate(customer).isValid());

        customer.setMobile("ABC9890123"); // Alpha characters
        assertFalse(CustomerValidator.validate(customer).isValid());
    }

    @Test
    @DisplayName("Should allow null credit limit (interpreted as no configured limit)")
    void testNullCreditLimit() {
        Customer customer = new Customer();
        customer.setName("Dattatray Kadam");
        customer.setCreditLimit(null);

        ValidationResult result = CustomerValidator.validate(customer);
        assertTrue(result.isValid(), "Null credit limit represents unlimited credit and is valid");
    }

    @Test
    @DisplayName("Should allow zero credit limit (strict cash buyer)")
    void testZeroCreditLimit() {
        Customer customer = new Customer();
        customer.setName("Strict Cash Buyer");
        customer.setCreditLimit(BigDecimal.ZERO);

        ValidationResult result = CustomerValidator.validate(customer);
        assertTrue(result.isValid(), "Zero credit limit is valid");
    }

    @Test
    @DisplayName("Should reject negative credit limit")
    void testNegativeCreditLimit() {
        Customer customer = new Customer();
        customer.setName("Anand More");
        customer.setCreditLimit(new BigDecimal("-100.00"));

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Credit limit cannot be negative"));
    }

    @Test
    @DisplayName("Should allow zero or positive opening balance")
    void testValidOpeningBalance() {
        Customer customer = new Customer();
        customer.setName("Kishor Deshmukh");
        customer.setOpeningBalance(new BigDecimal("12500.50"));

        ValidationResult result = CustomerValidator.validate(customer);
        assertTrue(result.isValid(), "Positive opening balance should be accepted");

        customer.setOpeningBalance(BigDecimal.ZERO);
        assertTrue(CustomerValidator.validate(customer).isValid(), "Zero opening balance should be accepted");
    }

    @Test
    @DisplayName("Should reject negative opening balance (advances must not be recorded as negative)")
    void testNegativeOpeningBalance() {
        Customer customer = new Customer();
        customer.setName("Sunil Gaikwad");
        customer.setOpeningBalance(new BigDecimal("-5000.00"));

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Opening balance cannot be negative"));
    }

    @Test
    @DisplayName("Should reject future opening balance date")
    void testFutureOpeningBalanceDate() {
        Customer customer = new Customer();
        customer.setName("Pravin Pawar");
        customer.setOpeningBalance(new BigDecimal("1000.00"));
        customer.setOpeningBalanceDate(LocalDate.now().plusDays(1));

        ValidationResult result = CustomerValidator.validate(customer);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Opening balance date cannot be in the future"));
    }

    @Test
    @DisplayName("Should accept past or today opening balance date")
    void testPastOpeningBalanceDate() {
        Customer customer = new Customer();
        customer.setName("Pravin Pawar");
        customer.setOpeningBalance(new BigDecimal("1000.00"));

        customer.setOpeningBalanceDate(LocalDate.now());
        assertTrue(CustomerValidator.validate(customer).isValid());

        customer.setOpeningBalanceDate(LocalDate.now().minusMonths(6));
        assertTrue(CustomerValidator.validate(customer).isValid());
    }

    @Test
    @DisplayName("Should reject null customer object")
    void testNullCustomer() {
        ValidationResult result = CustomerValidator.validate(null);
        assertFalse(result.isValid());
        assertTrue(result.getAllErrorsJoined().contains("Customer details cannot be null"));
    }
}
