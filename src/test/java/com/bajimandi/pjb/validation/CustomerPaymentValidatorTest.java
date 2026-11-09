package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.CustomerPayment;
import com.bajimandi.pjb.model.CustomerPaymentAllocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerPaymentValidator Unit Tests")
class CustomerPaymentValidatorTest {

    @Test
    @DisplayName("Valid payment without allocations (advance payment) passes validation")
    void testValidPaymentWithoutAllocationsPasses() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("15000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertTrue(result.isValid(), "Expected valid payment without allocations to pass");
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    @DisplayName("Valid payment with valid invoice allocations passes validation")
    void testValidPaymentWithAllocationsPasses() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("20000.00"));
        payment.setPaymentMode("UPI");
        payment.setReferenceNumber("UPI-9876543210");

        CustomerPaymentAllocation alloc1 = new CustomerPaymentAllocation(10L, new BigDecimal("8000.00"));
        CustomerPaymentAllocation alloc2 = new CustomerPaymentAllocation(11L, new BigDecimal("7000.00"));
        payment.setAllocations(List.of(alloc1, alloc2));

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertTrue(result.isValid(), "Expected valid payment with allocations to pass");
    }

    @Test
    @DisplayName("Null payment fails validation")
    void testNullPaymentFails() {
        ValidationResult result = CustomerPaymentValidator.validatePayment(null);
        assertFalse(result.isValid());
        assertTrue(result.getFirstError().toLowerCase().contains("null"));
    }

    @Test
    @DisplayName("Missing customer ID fails validation")
    void testMissingCustomerIdFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("customer")));
    }

    @Test
    @DisplayName("Null payment date fails validation")
    void testNullPaymentDateFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("date")));
    }

    @Test
    @DisplayName("Distant future payment date (> 30 days) fails validation")
    void testDistantFutureDateFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now().plusDays(45));
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("future")));
    }

    @Test
    @DisplayName("Zero or negative payment amount fails validation")
    void testZeroOrNegativeAmountFails() {
        CustomerPayment paymentZero = new CustomerPayment();
        paymentZero.setCustomerId(101L);
        paymentZero.setPaymentDate(LocalDate.now());
        paymentZero.setAmount(BigDecimal.ZERO);
        paymentZero.setPaymentMode("CASH");

        ValidationResult resultZero = CustomerPaymentValidator.validatePayment(paymentZero);
        assertFalse(resultZero.isValid());
        assertTrue(resultZero.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("greater than zero")));

        CustomerPayment paymentNeg = new CustomerPayment();
        paymentNeg.setCustomerId(101L);
        paymentNeg.setPaymentDate(LocalDate.now());
        paymentNeg.setAmount(new BigDecimal("-1500.00"));
        paymentNeg.setPaymentMode("CASH");

        ValidationResult resultNeg = CustomerPaymentValidator.validatePayment(paymentNeg);
        assertFalse(resultNeg.isValid());
    }

    @Test
    @DisplayName("Invalid or blank payment mode fails validation")
    void testInvalidPaymentModeFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("BITCOIN");

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("mode")));

        payment.setPaymentMode("");
        ValidationResult resultEmpty = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(resultEmpty.isValid());
    }

    @Test
    @DisplayName("Supported payment modes (CASH, UPI, BANK) pass validation")
    void testSupportedPaymentModesPass() {
        for (String mode : List.of("CASH", "UPI", "BANK")) {
            CustomerPayment payment = new CustomerPayment();
            payment.setCustomerId(101L);
            payment.setPaymentDate(LocalDate.now());
            payment.setAmount(new BigDecimal("1000.00"));
            payment.setPaymentMode(mode);

            ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
            assertTrue(result.isValid(), "Expected mode " + mode + " to be valid");
        }
    }

    @Test
    @DisplayName("Negative allocation amount fails validation")
    void testNegativeAllocationAmountFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        CustomerPaymentAllocation alloc = new CustomerPaymentAllocation(10L, new BigDecimal("-100.00"));
        payment.setAllocations(List.of(alloc));

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("negative")));
    }

    @Test
    @DisplayName("Allocation with null sale ID fails validation")
    void testAllocationWithNullSaleIdFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        CustomerPaymentAllocation alloc = new CustomerPaymentAllocation(null, new BigDecimal("1000.00"));
        payment.setAllocations(List.of(alloc));

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("sale invoice")));
    }

    @Test
    @DisplayName("Total allocations exceeding payment amount fails validation")
    void testTotalAllocationsExceedingPaymentAmountFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        CustomerPaymentAllocation alloc1 = new CustomerPaymentAllocation(10L, new BigDecimal("3500.00"));
        CustomerPaymentAllocation alloc2 = new CustomerPaymentAllocation(11L, new BigDecimal("2000.00"));
        payment.setAllocations(List.of(alloc1, alloc2)); // Total 5500 > 5000

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("exceed")));
    }

    @Test
    @DisplayName("Duplicate sale ID in allocation list fails validation")
    void testDuplicateSaleIdInAllocationsFails() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        CustomerPaymentAllocation alloc1 = new CustomerPaymentAllocation(10L, new BigDecimal("1500.00"));
        CustomerPaymentAllocation alloc2 = new CustomerPaymentAllocation(10L, new BigDecimal("1500.00"));
        payment.setAllocations(List.of(alloc1, alloc2));

        ValidationResult result = CustomerPaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("duplicate")));
    }

    // --- Reversal Validation Tests ---

    @Test
    @DisplayName("Valid reversal with reason >= 5 characters passes validation")
    void testValidReversalPasses() {
        ValidationResult result = CustomerPaymentValidator.validateReversal(1L, 100L, "Duplicate payment recorded by error");
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Reversal without payment ID fails validation")
    void testReversalNullPaymentIdFails() {
        ValidationResult result = CustomerPaymentValidator.validateReversal(null, 100L, "Payment bounced");
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("payment id")));
    }

    @Test
    @DisplayName("Reversal without user ID fails validation")
    void testReversalNullUserIdFails() {
        ValidationResult result = CustomerPaymentValidator.validateReversal(1L, null, "Payment bounced");
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("user id")));
    }

    @Test
    @DisplayName("Reversal with blank or too short reason (< 5 characters) fails validation")
    void testReversalShortOrBlankReasonFails() {
        ValidationResult blankResult = CustomerPaymentValidator.validateReversal(1L, 100L, "");
        assertFalse(blankResult.isValid());

        ValidationResult shortResult = CustomerPaymentValidator.validateReversal(1L, 100L, "Err");
        assertFalse(shortResult.isValid());
        assertTrue(shortResult.getErrors().stream().anyMatch(e -> e.toLowerCase().contains("5 characters")));
    }
}

