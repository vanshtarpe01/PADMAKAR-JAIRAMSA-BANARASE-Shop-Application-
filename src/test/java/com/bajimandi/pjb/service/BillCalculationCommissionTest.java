package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.BillExpense;
import com.bajimandi.pjb.model.BillItem;
import com.bajimandi.pjb.model.FarmerBill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Dalal Commission Calculation & Business Logic Tests")
class BillCalculationCommissionTest {

    private BillCalculationService calculationService;

    @BeforeEach
    void setUp() {
        calculationService = new BillCalculationService();
    }

    @Test
    @DisplayName("Should correctly compute commission from gross produce total and percentage")
    void testCommissionCalculation() {
        // Gross = ₹ 10,000.00
        BigDecimal gross = new BigDecimal("10000.00");

        // 2% Commission = ₹ 200.00
        BigDecimal comm2Pct = calculationService.calculateCommission(gross, new BigDecimal("2.00"));
        assertEquals(new BigDecimal("200.00"), comm2Pct);

        // 1.5% Commission = ₹ 150.00
        BigDecimal comm1_5Pct = calculationService.calculateCommission(gross, new BigDecimal("1.50"));
        assertEquals(new BigDecimal("150.00"), comm1_5Pct);

        // Custom 2.25% Commission = ₹ 225.00
        BigDecimal commCustom = calculationService.calculateCommission(gross, new BigDecimal("2.25"));
        assertEquals(new BigDecimal("225.00"), commCustom);

        // 0% Commission = ₹ 0.00
        BigDecimal commZero = calculationService.calculateCommission(gross, BigDecimal.ZERO);
        assertEquals(new BigDecimal("0.00"), commZero);
    }

    @Test
    @DisplayName("Should recalculate FarmerBill: Gross, Commission, Total Deductions, and Net Payable")
    void testRecalculateBillWithCommission() {
        FarmerBill bill = new FarmerBill();
        bill.setCommissionPercentage(new BigDecimal("2.00")); // 2%

        // 2 Lots:
        // Lot 1: 20 bags, 500 KG @ 240/10kg = (500/10)*240 = ₹ 12,000.00
        BillItem item1 = new BillItem(1L, 20, new BigDecimal("500.00"), new BigDecimal("240.00"));
        item1.setCategoryName("Gavrani");

        // Lot 2: 10 bags, 250 KG @ 200/10kg = (250/10)*200 = ₹ 5,000.00
        BillItem item2 = new BillItem(1L, 10, new BigDecimal("250.00"), new BigDecimal("200.00"));
        item2.setCategoryName("Hybrid");

        List<BillItem> items = new ArrayList<>();
        items.add(item1);
        items.add(item2);
        bill.setItems(items);

        // Expenses:
        // Hamali: ₹ 300.00
        // Motor Bhade: ₹ 450.00
        List<BillExpense> expenses = new ArrayList<>();
        expenses.add(new BillExpense(1L, new BigDecimal("300.00"), "Hamali"));
        expenses.add(new BillExpense(2L, new BigDecimal("450.00"), "Transport"));
        bill.setExpenses(expenses);

        // Recalculate bill
        calculationService.recalculateBill(bill);

        // 1. Gross Produce Total = 12000 + 5000 = ₹ 17,000.00
        assertEquals(new BigDecimal("17000.00"), bill.getGrossTotal());

        // 2. Commission Amount = 17000 * 2 / 100 = ₹ 340.00
        assertEquals(new BigDecimal("340.00"), bill.getCommissionAmount());

        // 3. Other Expenses = 300 + 450 = ₹ 750.00
        assertEquals(new BigDecimal("750.00"), bill.getOtherExpensesTotal());

        // 4. Total Deductions = Other Expenses (750) + Commission (340) = ₹ 1,090.00
        assertEquals(new BigDecimal("1090.00"), bill.getExpenseTotal());

        // 5. Net Payable = Gross (17000) - Total Deductions (1090) = ₹ 15,910.00
        assertEquals(new BigDecimal("15910.00"), bill.getNetPayable());
    }

    @Test
    @DisplayName("Commission must be deducted exactly once and never duplicated")
    void testCommissionDeductedOnce() {
        FarmerBill bill = new FarmerBill();
        bill.setCommissionPercentage(new BigDecimal("3.00")); // 3%

        // Gross = ₹ 5,000.00
        BillItem item = new BillItem(1L, 5, new BigDecimal("100.00"), new BigDecimal("500.00"));
        bill.setItems(List.of(item));

        // Expenses = ₹ 200.00
        BillExpense exp = new BillExpense(1L, new BigDecimal("200.00"), "Hamali");
        bill.setExpenses(List.of(exp));

        calculationService.recalculateBill(bill);

        // Gross = 5000
        assertEquals(new BigDecimal("5000.00"), bill.getGrossTotal());
        // Commission = 150
        assertEquals(new BigDecimal("150.00"), bill.getCommissionAmount());
        // Total Deductions = 200 + 150 = 350
        assertEquals(new BigDecimal("350.00"), bill.getExpenseTotal());
        // Net = 5000 - 350 = 4650
        assertEquals(new BigDecimal("4650.00"), bill.getNetPayable());

        // Call recalculate a second time to ensure idempotency
        calculationService.recalculateBill(bill);
        assertEquals(new BigDecimal("350.00"), bill.getExpenseTotal());
        assertEquals(new BigDecimal("4650.00"), bill.getNetPayable());
    }
}

