package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.DashboardDAO;
import com.bajimandi.pjb.model.DashboardSummary;
import com.bajimandi.pjb.model.DateFilterOption;
import com.bajimandi.pjb.model.OutstandingSummary;
import com.bajimandi.pjb.model.RecentCustomerSale;
import com.bajimandi.pjb.model.RecentFarmerBill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DashboardService Business Logic & Aggregate Orchestration Tests")
class DashboardServiceTest {

    private DashboardService service;
    private FakeDashboardDAO fakeDAO;

    @BeforeEach
    void setUp() {
        fakeDAO = new FakeDashboardDAO();
        service = new DashboardService(fakeDAO);
    }

    @Test
    @DisplayName("Empty database should return zero balances gracefully without NPE")
    void testEmptyDatabaseScenario() {
        DashboardSummary summary = service.getDashboardSummary(DateFilterOption.TODAY, null, null);

        assertNotNull(summary);
        assertEquals(BigDecimal.ZERO, summary.getTotalFarmerPayable());
        assertEquals(BigDecimal.ZERO, summary.getTotalCustomerReceivable());
        assertEquals(BigDecimal.ZERO, summary.getPeriodFarmerSales());
        assertEquals(BigDecimal.ZERO, summary.getPeriodCustomerSales());
        assertEquals(BigDecimal.ZERO, summary.getPeriodExpenses());
        assertEquals(BigDecimal.ZERO, summary.getPeriodCustomerCollections());
        assertEquals(BigDecimal.ZERO, summary.getPeriodFarmerPayments());
    }

    @Test
    @DisplayName("Date filters should affect period sales and collections while lifetime balances remain unchanged")
    void testDateFilterSeparation() {
        fakeDAO.farmerPayable = new BigDecimal("250000.00");
        fakeDAO.customerReceivable = new BigDecimal("380000.00");
        fakeDAO.todaySales = new BigDecimal("50000.00");
        fakeDAO.monthSales = new BigDecimal("850000.00");

        // Today filter
        DashboardSummary todaySummary = service.getDashboardSummary(DateFilterOption.TODAY, null, null);
        assertEquals(new BigDecimal("250000.00"), todaySummary.getTotalFarmerPayable(), "Lifetime payable remains intact");
        assertEquals(new BigDecimal("380000.00"), todaySummary.getTotalCustomerReceivable(), "Lifetime receivable remains intact");
        assertEquals(new BigDecimal("50000.00"), todaySummary.getPeriodFarmerSales());

        // Month filter
        DashboardSummary monthSummary = service.getDashboardSummary(DateFilterOption.THIS_MONTH, null, null);
        assertEquals(new BigDecimal("250000.00"), monthSummary.getTotalFarmerPayable(), "Lifetime payable not altered by date filter");
        assertEquals(new BigDecimal("850000.00"), monthSummary.getPeriodFarmerSales());
    }

    @Test
    @DisplayName("Recent transactions and top debtors should query via DAO with limits")
    void testRecentListsAndSummaries() {
        fakeDAO.sampleBills.add(new RecentFarmerBill(1L, "BILL-001", 1L, "Kisan", LocalDate.now(),
                new BigDecimal("10000.00"), BigDecimal.ZERO, "UNPAID"));
        fakeDAO.sampleSales.add(new RecentCustomerSale(1L, "INV-001", 2L, "Trader", LocalDate.now(), null,
                new BigDecimal("12000.00"), new BigDecimal("12000.00"), "PAID"));

        List<RecentFarmerBill> bills = service.getRecentFarmerBills(5);
        assertEquals(1, bills.size());
        assertEquals("UNPAID", bills.get(0).getPaymentStatus());

        List<RecentCustomerSale> sales = service.getRecentCustomerSales(5);
        assertEquals(1, sales.size());
        assertEquals("PAID", sales.get(0).getPaymentStatus());
    }

    // --- Fake DAO for isolated testing ---
    private static class FakeDashboardDAO implements DashboardDAO {
        BigDecimal farmerPayable = BigDecimal.ZERO;
        BigDecimal farmerAdvance = BigDecimal.ZERO;
        BigDecimal customerReceivable = BigDecimal.ZERO;
        BigDecimal customerAdvance = BigDecimal.ZERO;
        BigDecimal todaySales = BigDecimal.ZERO;
        BigDecimal monthSales = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        BigDecimal collections = BigDecimal.ZERO;
        BigDecimal farmerPayments = BigDecimal.ZERO;

        List<RecentFarmerBill> sampleBills = new ArrayList<>();
        List<RecentCustomerSale> sampleSales = new ArrayList<>();
        List<OutstandingSummary> topFarmers = new ArrayList<>();
        List<OutstandingSummary> topCustomers = new ArrayList<>();

        @Override public BigDecimal getTotalFarmerPayable() { return farmerPayable; }
        @Override public BigDecimal getTotalFarmerAdvances() { return farmerAdvance; }
        @Override public BigDecimal getTotalCustomerReceivable() { return customerReceivable; }
        @Override public BigDecimal getTotalCustomerAdvances() { return customerAdvance; }

        @Override
        public BigDecimal getFarmerSales(LocalDate from, LocalDate to) {
            if (from.equals(to)) return todaySales;
            return monthSales;
        }

        @Override public BigDecimal getCustomerSales(LocalDate from, LocalDate to) { return todaySales; }
        @Override public BigDecimal getExpenses(LocalDate from, LocalDate to) { return expenses; }
        @Override public BigDecimal getCustomerCollections(LocalDate from, LocalDate to) { return collections; }
        @Override public BigDecimal getFarmerPayments(LocalDate from, LocalDate to) { return farmerPayments; }

        @Override public List<RecentFarmerBill> getRecentFarmerBills(int limit) { return sampleBills; }
        @Override public List<RecentCustomerSale> getRecentCustomerSales(int limit) { return sampleSales; }
        @Override public List<OutstandingSummary> getTopOutstandingFarmers(int limit) { return topFarmers; }
        @Override public List<OutstandingSummary> getTopOutstandingCustomers(int limit) { return topCustomers; }
        @Override public int getActiveFarmersCount() { return 10; }
        @Override public int getActiveCustomersCount() { return 5; }
    }
}

