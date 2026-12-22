package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.CustomerSaleItem;
import com.bajimandi.pjb.model.RateUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerSaleCalculationService Unit Tests")
class CustomerSaleCalculationServiceTest {

    private CustomerSaleCalculationService calcService;

    @BeforeEach
    void setUp() {
        calcService = CustomerSaleCalculationService.getInstance();
    }

    @Test
    @DisplayName("Should correctly calculate line total using Mandi formula (Qty in KG / 10) * Rate")
    void testCalculateLineTotal() {
        // 500 KG at rate 450 per 10 KG = (500 / 10) * 450 = 50 * 450 = 22,500.00
        BigDecimal line1 = calcService.calculateLineTotal(new BigDecimal("500.000"), new BigDecimal("450.00"));
        assertEquals(0, new BigDecimal("22500.00").compareTo(line1));

        // 125.500 KG at rate 320.50 per 10 KG = (12.55) * 320.50 = 4022.275 -> 4022.28
        BigDecimal line2 = calcService.calculateLineTotal(new BigDecimal("125.500"), new BigDecimal("320.50"));
        assertEquals(0, new BigDecimal("4022.28").compareTo(line2));

        // 0 KG or negative rate should return 0.00
        assertEquals(0, BigDecimal.ZERO.compareTo(calcService.calculateLineTotal(BigDecimal.ZERO, new BigDecimal("100.00"))));
        assertEquals(0, BigDecimal.ZERO.compareTo(calcService.calculateLineTotal(new BigDecimal("100.00"), new BigDecimal("-10.00"))));
    }

    @Test
    @DisplayName("Should correctly calculate gross total by summing line totals")
    void testCalculateGrossTotal() {
        CustomerSaleItem item1 = new CustomerSaleItem(1L, "Wheat", new BigDecimal("500.000"), new BigDecimal("300.00")); // 15,000.00
        CustomerSaleItem item2 = new CustomerSaleItem(2L, "Soybean", new BigDecimal("200.000"), new BigDecimal("450.00")); // 9,000.00

        BigDecimal gross = calcService.calculateGrossTotal(List.of(item1, item2));
        assertEquals(0, new BigDecimal("24000.00").compareTo(gross));
    }

    @Test
    @DisplayName("Should correctly calculate net total after discount")
    void testCalculateNetTotal() {
        BigDecimal gross = new BigDecimal("25000.00");
        BigDecimal discount = new BigDecimal("500.00");

        BigDecimal net = calcService.calculateNetTotal(gross, discount);
        assertEquals(0, new BigDecimal("24500.00").compareTo(net));

        // Discount equal to gross -> Net is 0
        assertEquals(0, BigDecimal.ZERO.compareTo(calcService.calculateNetTotal(gross, gross)));

        // Null discount handled as 0
        assertEquals(0, gross.compareTo(calcService.calculateNetTotal(gross, null)));
    }

    @Test
    @DisplayName("Should correctly calculate projected outstanding")
    void testCalculateProjectedOutstanding() {
        BigDecimal currentOutstanding = new BigDecimal("10000.00");
        BigDecimal newSaleNet = new BigDecimal("15000.00");

        BigDecimal projected = calcService.calculateProjectedOutstanding(currentOutstanding, newSaleNet);
        assertEquals(0, new BigDecimal("25000.00").compareTo(projected));
    }

    @Test
    @DisplayName("Should detect credit limit exceeded accurately")
    void testIsCreditLimitExceeded() {
        BigDecimal limit = new BigDecimal("50000.00");

        // Within limit (45,000 <= 50,000)
        assertFalse(calcService.isCreditLimitExceeded(limit, new BigDecimal("45000.00")));

        // Exactly on limit (50,000 <= 50,000)
        assertFalse(calcService.isCreditLimitExceeded(limit, new BigDecimal("50000.00")));

        // Exceeded (50,000.01 > 50,000)
        assertTrue(calcService.isCreditLimitExceeded(limit, new BigDecimal("50000.01")));

        // Null limit = unlimited -> Never exceeded
        assertFalse(calcService.isCreditLimitExceeded(null, new BigDecimal("1000000.00")));
    }

    @Test
    @DisplayName("Should support Per Bag / Crate and Per 1 KG line totals")
    void testPerBagAndPerKgCalculations() {
        BigDecimal perCrate = calcService.calculateLineTotal(10, BigDecimal.ZERO, new BigDecimal("150.00"), RateUnit.PER_BAG);
        assertEquals(0, new BigDecimal("1500.00").compareTo(perCrate));

        BigDecimal perKg = calcService.calculateLineTotal(10, new BigDecimal("200.000"), new BigDecimal("15.00"), RateUnit.PER_KG);
        assertEquals(0, new BigDecimal("3000.00").compareTo(perKg));
    }
}

