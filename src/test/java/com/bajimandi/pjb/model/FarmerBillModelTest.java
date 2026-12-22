package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FarmerBill Model Unit Tests")
class FarmerBillModelTest {

    @Test
    @DisplayName("BillItem getters, setters and line total calculation")
    void testBillItem() {
        BillItem item = new BillItem();
        item.setBillItemId(100L);
        item.setCommodityId(5L);
        item.setCommodityName("Soybean");
        item.setCommodityLocalName("सोयाबीन");
        item.setBagCount(25);
        item.setNetWeightKg(new BigDecimal("1250.750"));
        item.setRatePer10kg(new BigDecimal("480.00"));

        assertEquals(100L, item.getId());
        assertEquals("Soybean", item.getCommodityName());
        assertEquals("सोयाबीन", item.getCommodityLocalName());
        assertEquals(25, item.getBagCount());
        assertEquals(new BigDecimal("1250.750"), item.getNetWeightKg());
        assertEquals(new BigDecimal("480.00"), item.getRatePer10kg());

        // (1250.750 / 10) * 480 = 125.075 * 480 = 60036.00
        assertEquals(new BigDecimal("60036.00"), item.getLineTotal());
        assertTrue(item.getFormattedLineTotal().contains("60,036.00"));
    }

    @Test
    @DisplayName("BillExpense getters, setters and currency formatting")
    void testBillExpense() {
        BillExpense expense = new BillExpense();
        expense.setBillExpenseId(200L);
        expense.setExpenseCategoryId(3L);
        expense.setCategoryName("Hamali");
        expense.setCategoryMarathiName("हमाली");
        expense.setAmount(new BigDecimal("250.50"));
        expense.setDescription("Loading charges");

        assertEquals(200L, expense.getId());
        assertEquals(3L, expense.getExpenseCategoryId());
        assertEquals("Hamali", expense.getCategoryName());
        assertEquals("हमाली", expense.getCategoryMarathiName());
        assertEquals(new BigDecimal("250.50"), expense.getAmount());
        assertEquals("Loading charges", expense.getDescription());
        assertTrue(expense.getFormattedAmount().contains("250.50"));
    }

    @Test
    @DisplayName("FarmerBill aggregations, status helpers and formatting")
    void testFarmerBill() {
        FarmerBill bill = new FarmerBill();
        bill.setId(10L);
        bill.setBillNo("PJB-202611-0001");
        bill.setFarmerId(1L);
        bill.setFarmerName("Ramesh Patil");
        bill.setFarmerVillage("Pimpalgaon");
        bill.setBillDate(LocalDate.of(2026, 11, 8));
        bill.setStatus("FINALIZED");
        bill.setFinalizedAt(LocalDateTime.now());

        BillItem item1 = new BillItem(1L, 10, new BigDecimal("500.000"), new BigDecimal("400.00")); // 20,000.00
        BillItem item2 = new BillItem(2L, 5, new BigDecimal("250.000"), new BigDecimal("600.00"));  // 15,000.00
        bill.setItems(List.of(item1, item2));

        BillExpense exp = new BillExpense(1L, new BigDecimal("500.00"), "Hamali");
        bill.setExpenses(List.of(exp));

        bill.setGrossTotal(new BigDecimal("35000.00"));
        bill.setExpenseTotal(new BigDecimal("500.00"));
        bill.setNetPayable(new BigDecimal("34500.00"));

        assertTrue(bill.isFinalized());
        assertFalse(bill.isDraft());
        assertFalse(bill.isCancelled());

        assertEquals(15, bill.getTotalBags());
        assertEquals(new BigDecimal("750.000"), bill.getTotalWeightKg());

        assertEquals("08/11/2026", bill.getFormattedBillDate());
        assertTrue(bill.getFormattedGrossTotal().contains("35,000.00"));
        assertTrue(bill.getFormattedExpenseTotal().contains("500.00"));
        assertTrue(bill.getFormattedNetPayable().contains("34,500.00"));
    }

    @Test
    @DisplayName("FarmerBill summary bags and weight fallback when line items are unloaded")
    void testFarmerBillSummaryFallback() {
        FarmerBill bill = new FarmerBill();
        bill.setTotalBagsSummary(18);
        bill.setTotalWeightSummary(new BigDecimal("425.250"));

        assertEquals(18, bill.getTotalBags());
        assertEquals(new BigDecimal("425.250"), bill.getTotalWeightKg());
    }
}

