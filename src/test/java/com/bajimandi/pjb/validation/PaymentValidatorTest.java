package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.FarmerPayment;
import com.bajimandi.pjb.model.PaymentAllocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaymentValidator Unit Tests")
class PaymentValidatorTest {

    @Test
    @DisplayName("Valid payment without allocations passes")
    void testValidPaymentAdvancePasses() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = PaymentValidator.validatePayment(payment);
        assertTrue(result.isValid(), "Expected valid payment to pass");
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    @DisplayName("Valid payment with valid bill allocations passes")
    void testValidPaymentWithAllocationsPasses() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("10000.00"));
        payment.setPaymentMode("UPI");
        payment.setReferenceNumber("UPI-1234567890");

        PaymentAllocation alloc1 = new PaymentAllocation(1L, new BigDecimal("4000.00"));
        PaymentAllocation alloc2 = new PaymentAllocation(2L, new BigDecimal("6000.00"));
        payment.setAllocations(List.of(alloc1, alloc2));

        ValidationResult result = PaymentValidator.validatePayment(payment);
        assertTrue(result.isValid(), "Expected valid allocations to pass");
    }

    @Test
    @DisplayName("Null payment fails")
    void testNullPaymentFails() {
        ValidationResult result = PaymentValidator.validatePayment(null);
        assertFalse(result.isValid());
        assertTrue(result.getFirstError().contains("null"));
    }

    @Test
    @DisplayName("Missing farmer fails")
    void testMissingFarmerFails() {
        FarmerPayment payment = new FarmerPayment();
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("1000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = PaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("farmer")));
    }

    @Test
    @DisplayName("Null date fails")
    void testNullDateFails() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setAmount(new BigDecimal("1000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = PaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("date")));
    }

    @Test
    @DisplayName("Distant future payment date fails")
    void testDistantFutureDateFails() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now().plusDays(60));
        payment.setAmount(new BigDecimal("1000.00"));
        payment.setPaymentMode("CASH");

        ValidationResult result = PaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("distant future")));
    }

    @Test
    @DisplayName("Zero or negative payment amount fails")
    void testZeroOrNegativeAmountFails() {
        FarmerPayment paymentZero = new FarmerPayment();
        paymentZero.setFarmerId(10L);
        paymentZero.setPaymentDate(LocalDate.now());
        paymentZero.setAmount(BigDecimal.ZERO);
        paymentZero.setPaymentMode("CASH");

        ValidationResult resZero = PaymentValidator.validatePayment(paymentZero);
        assertFalse(resZero.isValid());

        FarmerPayment paymentNeg = new FarmerPayment();
        paymentNeg.setFarmerId(10L);
        paymentNeg.setPaymentDate(LocalDate.now());
        paymentNeg.setAmount(new BigDecimal("-500.00"));
        paymentNeg.setPaymentMode("CASH");

        ValidationResult resNeg = PaymentValidator.validatePayment(paymentNeg);
        assertFalse(resNeg.isValid());
    }

    @Test
    @DisplayName("Invalid payment mode fails")
    void testInvalidPaymentModeFails() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("1000.00"));
        payment.setPaymentMode("BITCOIN");

        ValidationResult result = PaymentValidator.validatePayment(payment);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Supported modes: CASH, UPI, BANK")));
    }

    @Test
    @DisplayName("Negative allocation amount fails")
    void testNegativeAllocationFails() {
        PaymentAllocation alloc = new PaymentAllocation(1L, new BigDecimal("-200.00"));
        ValidationResult result = PaymentValidator.validateAllocations(new BigDecimal("1000.00"), List.of(alloc));
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("cannot be negative")));
    }

    @Test
    @DisplayName("Duplicate bill allocation fails")
    void testDuplicateBillAllocationFails() {
        PaymentAllocation alloc1 = new PaymentAllocation(5L, new BigDecimal("300.00"));
        PaymentAllocation alloc2 = new PaymentAllocation(5L, new BigDecimal("200.00"));

        ValidationResult result = PaymentValidator.validateAllocations(new BigDecimal("1000.00"), List.of(alloc1, alloc2));
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Duplicate allocation")));
    }

    @Test
    @DisplayName("Total allocations exceeding payment amount fails")
    void testTotalAllocationsExceedPaymentAmountFails() {
        PaymentAllocation alloc1 = new PaymentAllocation(1L, new BigDecimal("6000.00"));
        PaymentAllocation alloc2 = new PaymentAllocation(2L, new BigDecimal("5000.00"));

        ValidationResult result = PaymentValidator.validateAllocations(new BigDecimal("10000.00"), List.of(alloc1, alloc2));
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("cannot exceed payment amount")));
    }

    @Test
    @DisplayName("Allocations exactly equal to payment amount passes")
    void testExactAllocationsPass() {
        PaymentAllocation alloc1 = new PaymentAllocation(1L, new BigDecimal("6000.00"));
        PaymentAllocation alloc2 = new PaymentAllocation(2L, new BigDecimal("4000.00"));

        ValidationResult result = PaymentValidator.validateAllocations(new BigDecimal("10000.00"), List.of(alloc1, alloc2));
        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("Partial allocations pass with remaining amount as advance")
    void testPartialAllocationsPass() {
        PaymentAllocation alloc1 = new PaymentAllocation(1L, new BigDecimal("3000.00"));

        ValidationResult result = PaymentValidator.validateAllocations(new BigDecimal("10000.00"), List.of(alloc1));
        assertTrue(result.isValid());
    }
}

