package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.DashboardSummary;
import com.bajimandi.pjb.model.DateFilterOption;
import com.bajimandi.pjb.model.OutstandingSummary;
import com.bajimandi.pjb.model.RecentCustomerSale;
import com.bajimandi.pjb.model.RecentFarmerBill;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Dashboard Domain Models & Financial Precision Tests")
class DashboardModelTest {

    @Test
    @DisplayName("RecentFarmerBill model getters and formatted currency values")
    void testRecentFarmerBillModel() {
        RecentFarmerBill bill = new RecentFarmerBill(
                101L, "BILL-00101", 1L, "Ramesh Shinde",
                LocalDate.of(2026, 11, 7),
                new BigDecimal("18450.50"),
                new BigDecimal("18450.50"),
                "PAID"
        );

        assertEquals(101L, bill.getBillId());
        assertEquals("BILL-00101", bill.getBillNo());
        assertEquals(1L, bill.getFarmerId());
        assertEquals("Ramesh Shinde", bill.getFarmerName());
        assertEquals(LocalDate.of(2026, 11, 7), bill.getBillDate());
        assertEquals(new BigDecimal("18450.50"), bill.getNetPayable());
        assertEquals(new BigDecimal("18450.50"), bill.getAmountPaid());
        assertEquals("PAID", bill.getPaymentStatus());
        assertTrue(bill.getFormattedNetPayable().contains("18,450.50"));
    }

    @Test
    @DisplayName("RecentCustomerSale model getters, formatted values, and overdue calculation")
    void testRecentCustomerSaleModel() {
        RecentCustomerSale sale = new RecentCustomerSale(
                201L, "INV-00088", 5L, "Anand Traders",
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 15),
                new BigDecimal("45200.00"),
                BigDecimal.ZERO,
                "UNPAID"
        );

        assertEquals(201L, sale.getSaleId());
        assertEquals("INV-00088", sale.getInvoiceNo());
        assertEquals(5L, sale.getCustomerId());
        assertEquals("Anand Traders", sale.getCustomerName());
        assertEquals("UNPAID", sale.getPaymentStatus());
        assertTrue(sale.isOverdue(), "Should be overdue when past due date and unpaid");
    }

    @Test
    @DisplayName("OutstandingSummary should store debtor/creditor balances correctly")
    void testOutstandingSummary() {
        OutstandingSummary summary = new OutstandingSummary(
                1L, "Tukaram Patil", "Vadgaon",
                new BigDecimal("50000.00"),
                new BigDecimal("30000.00"),
                new BigDecimal("20000.00"),
                BigDecimal.ZERO,
                "FARMER"
        );

        assertEquals("Tukaram Patil", summary.getName());
        assertEquals("Vadgaon", summary.getVillage());
        assertEquals(new BigDecimal("20000.00"), summary.getOutstandingBalance());
        assertTrue(summary.getFormattedOutstandingBalance().contains("20,000.00"));
    }

    @Test
    @DisplayName("DateFilterOption range calculation should be accurate")
    void testDateFilterOption() {
        LocalDate today = LocalDate.of(2026, 11, 7); // Saturday

        LocalDate[] todayRange = DateFilterOption.TODAY.getDateRange(today);
        assertEquals(today, todayRange[0]);
        assertEquals(today, todayRange[1]);

        LocalDate[] yesterdayRange = DateFilterOption.YESTERDAY.getDateRange(today);
        assertEquals(LocalDate.of(2026, 11, 6), yesterdayRange[0]);
        assertEquals(LocalDate.of(2026, 11, 6), yesterdayRange[1]);

        LocalDate[] monthRange = DateFilterOption.THIS_MONTH.getDateRange(today);
        assertEquals(LocalDate.of(2026, 11, 1), monthRange[0]);
        assertEquals(today, monthRange[1]);
    }

    @Test
    @DisplayName("DashboardSummary defaults to zero balances without nulls")
    void testDashboardSummaryDefaults() {
        DashboardSummary summary = new DashboardSummary();

        assertNotNull(summary.getTotalFarmerPayable());
        assertNotNull(summary.getTotalCustomerReceivable());
        assertNotNull(summary.getPeriodFarmerSales());
        assertNotNull(summary.getPeriodCustomerSales());
        assertNotNull(summary.getPeriodExpenses());
        assertNotNull(summary.getPeriodCustomerCollections());
        assertNotNull(summary.getPeriodFarmerPayments());

        assertEquals(BigDecimal.ZERO, summary.getTotalFarmerPayable());
        assertEquals(BigDecimal.ZERO, summary.getTotalCustomerReceivable());
    }
}
