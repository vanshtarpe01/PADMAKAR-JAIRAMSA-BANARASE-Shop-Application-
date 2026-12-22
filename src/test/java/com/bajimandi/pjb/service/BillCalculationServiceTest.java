package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.BillExpense;
import com.bajimandi.pjb.model.BillItem;
import com.bajimandi.pjb.model.FarmerBill;
import com.bajimandi.pjb.model.RateUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BillCalculationService Unit Tests")
class BillCalculationServiceTest {

    private BillCalculationService calculationService;

    @BeforeEach
    void setUp() {
        calculationService = new BillCalculationService();
    }

    @Test
    @DisplayName("Line total calculation: (Net Weight in KG / 10) * Rate per 10 KG")
    void testCalculateLineTotalStandard() {
        // Example: 520.500 KG at Rs 450.00 per 10 KG
        // (520.500 / 10) = 52.05 * 450.00 = 23422.50
        BigDecimal weight = new BigDecimal("520.500");
        BigDecimal rate = new BigDecimal("450.00");

        BigDecimal total = calculationService.calculateLineTotal(weight, rate);
        assertEquals(new BigDecimal("23422.50"), total);
    }

    @Test
    @DisplayName("Line total calculation with fractional rounding to scale 2 HALF_UP")
    void testCalculateLineTotalRounding() {
        // 123.456 KG at Rs 321.75 per 10 KG
        // (123.456 / 10) = 12.3456 * 321.75 = 3972.20 Johns rounding
        BigDecimal weight = new BigDecimal("123.456");
        BigDecimal rate = new BigDecimal("321.75");

        BigDecimal total = calculationService.calculateLineTotal(weight, rate);
        assertEquals(new BigDecimal("3972.20"), total);
    }

    @Test
    @DisplayName("Line total returns ZERO when weight or rate is null or non-positive")
    void testCalculateLineTotalZeroOrNegative() {
        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                calculationService.calculateLineTotal(null, new BigDecimal("450.00")));

        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                calculationService.calculateLineTotal(new BigDecimal("500"), null));

        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                calculationService.calculateLineTotal(BigDecimal.ZERO, new BigDecimal("450.00")));

        assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                calculationService.calculateLineTotal(new BigDecimal("-100"), new BigDecimal("450.00")));
    }

    @Test
    @DisplayName("calculateGrossTotal sums all line item totals accurately")
    void testCalculateGrossTotal() {
        BillItem item1 = new BillItem(1L, 10, new BigDecimal("500.000"), new BigDecimal("400.00")); // (50) * 400 = 20000.00
        BillItem item2 = new BillItem(2L, 5, new BigDecimal("250.000"), new BigDecimal("600.00"));  // (25) * 600 = 15000.00

        BigDecimal gross = calculationService.calculateGrossTotal(List.of(item1, item2));
        assertEquals(new BigDecimal("35000.00"), gross);
    }

    @Test
    @DisplayName("calculateExpenseTotal sums all deduction amounts accurately")
    void testCalculateExpenseTotal() {
        BillExpense exp1 = new BillExpense(1L, new BigDecimal("250.00"), "Hamali");
        BillExpense exp2 = new BillExpense(2L, new BigDecimal("120.50"), "Mapai");
        BillExpense exp3 = new BillExpense(3L, new BigDecimal("30.00"), "Vehicle Slip");

        BigDecimal expenses = calculationService.calculateExpenseTotal(List.of(exp1, exp2, exp3));
        assertEquals(new BigDecimal("400.50"), expenses);
    }

    @Test
    @DisplayName("calculateNetPayable subtracts expenses from gross produce total")
    void testCalculateNetPayable() {
        BigDecimal gross = new BigDecimal("35000.00");
        BigDecimal expenses = new BigDecimal("1250.50");

        BigDecimal net = calculationService.calculateNetPayable(gross, expenses);
        assertEquals(new BigDecimal("33749.50"), net);
    }

    @Test
    @DisplayName("recalculateBill updates all items, gross, expense and net payable in place")
    void testRecalculateBillInPlace() {
        FarmerBill bill = new FarmerBill();

        BillItem item1 = new BillItem(1L, 20, new BigDecimal("1000.000"), new BigDecimal("500.00")); // 50000.00
        BillItem item2 = new BillItem(2L, 10, new BigDecimal("500.000"), new BigDecimal("300.00"));  // 15000.00
        bill.setItems(List.of(item1, item2));

        BillExpense exp1 = new BillExpense(1L, new BigDecimal("500.00"), "Hamali");
        BillExpense exp2 = new BillExpense(2L, new BigDecimal("250.00"), "Mapai");
        bill.setExpenses(List.of(exp1, exp2));

        calculationService.recalculateBill(bill);

        assertEquals(new BigDecimal("65000.00"), bill.getGrossTotal());
        assertEquals(new BigDecimal("750.00"), bill.getExpenseTotal());
        assertEquals(new BigDecimal("64250.00"), bill.getNetPayable());
        assertEquals(30, bill.getTotalBags());
        assertEquals(new BigDecimal("1500.000"), bill.getTotalWeightKg());
    }

    @Test
    @DisplayName("Per Bag / Crate and Per 1 KG pricing bases compute accurately alongside Per 10 KG")
    void testMultiBasisRateUnits() {
        // 10 bags/crates at Rs 150.00 per bag = Rs 1500.00 (even with optional 200 KG or 0 KG recorded)
        BigDecimal perBag = calculationService.calculateLineTotal(10, new BigDecimal("200.000"), new BigDecimal("150.00"), RateUnit.PER_BAG);
        assertEquals(new BigDecimal("1500.00"), perBag);
        assertEquals(new BigDecimal("1500.00"),
                calculationService.calculateLineTotal(10, BigDecimal.ZERO, new BigDecimal("150.00"), RateUnit.PER_BAG));

        // 200 KG at Rs 15.00 per 1 KG = Rs 3000.00
        BigDecimal perKg = calculationService.calculateLineTotal(10, new BigDecimal("200.000"), new BigDecimal("15.00"), RateUnit.PER_KG);
        assertEquals(new BigDecimal("3000.00"), perKg);

        FarmerBill bill = new FarmerBill();
        BillItem crateItem = new BillItem();
        crateItem.setCommodityId(1L);
        crateItem.setBagCount(10);
        crateItem.setRateUnit(RateUnit.PER_BAG);
        crateItem.setNetWeightKg(BigDecimal.ZERO);
        crateItem.setRatePer10kg(new BigDecimal("150.00"));

        BillItem perKgItem = new BillItem();
        perKgItem.setCommodityId(2L);
        perKgItem.setBagCount(10);
        perKgItem.setRateUnit(RateUnit.PER_KG);
        perKgItem.setNetWeightKg(new BigDecimal("200.000"));
        perKgItem.setRatePer10kg(new BigDecimal("15.00"));

        bill.setItems(List.of(crateItem, perKgItem));
        bill.setCommissionPercentage(new BigDecimal("2.00"));
        calculationService.recalculateBill(bill);

        assertEquals(new BigDecimal("4500.00"), bill.getGrossTotal());
        assertEquals(new BigDecimal("90.00"), bill.getCommissionAmount());
        assertEquals(new BigDecimal("4410.00"), bill.getNetPayable());
    }
}

