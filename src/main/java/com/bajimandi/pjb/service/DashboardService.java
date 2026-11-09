package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.DashboardDAO;
import com.bajimandi.pjb.dao.DashboardDAOImpl;
import com.bajimandi.pjb.model.DashboardSummary;
import com.bajimandi.pjb.model.DateFilterOption;
import com.bajimandi.pjb.model.OutstandingSummary;
import com.bajimandi.pjb.model.RecentCustomerSale;
import com.bajimandi.pjb.model.RecentFarmerBill;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Logger;

/**
 * Service orchestrating financial aggregates, ledger summaries, and period metrics for the dashboard.
 */
public class DashboardService {

    private static final Logger LOGGER = Logger.getLogger(DashboardService.class.getName());
    private static final DashboardService INSTANCE = new DashboardService();

    private final DashboardDAO dashboardDAO;

    public DashboardService() {
        this(new DashboardDAOImpl());
    }

    public DashboardService(DashboardDAO dashboardDAO) {
        this.dashboardDAO = dashboardDAO;
    }

    public static DashboardService getInstance() {
        return INSTANCE;
    }

    /**
     * Compiles complete dashboard summary metrics according to the selected date filter interval.
     *
     * @param filterOption Selected period interval (e.g. TODAY, THIS_WEEK).
     * @param customFrom   Custom range start (if CUSTOM filter is selected).
     * @param customTo     Custom range end (if CUSTOM filter is selected).
     * @return DashboardSummary containing lifetime balances and period metrics.
     */
    public DashboardSummary getDashboardSummary(DateFilterOption filterOption, LocalDate customFrom, LocalDate customTo) {
        DateFilterOption opt = (filterOption != null) ? filterOption : DateFilterOption.TODAY;
        LocalDate start;
        LocalDate end;

        if (opt == DateFilterOption.CUSTOM && customFrom != null && customTo != null) {
            start = customFrom;
            end = customTo;
        } else {
            LocalDate[] range = opt.getDateRange(LocalDate.now());
            start = range[0];
            end = range[1];
        }

        DashboardSummary summary = new DashboardSummary();
        summary.setFilterOption(opt);
        summary.setStartDate(start);
        summary.setEndDate(end);

        // 1. Lifetime cumulative balances (NOT reduced by date filter)
        summary.setTotalFarmerPayable(dashboardDAO.getTotalFarmerPayable());
        summary.setTotalFarmerAdvances(dashboardDAO.getTotalFarmerAdvances());
        summary.setTotalCustomerReceivable(dashboardDAO.getTotalCustomerReceivable());
        summary.setTotalCustomerAdvances(dashboardDAO.getTotalCustomerAdvances());

        // 2. Period date-filtered metrics
        summary.setPeriodFarmerSales(dashboardDAO.getFarmerSales(start, end));
        summary.setPeriodCustomerSales(dashboardDAO.getCustomerSales(start, end));
        summary.setPeriodExpenses(dashboardDAO.getExpenses(start, end));
        summary.setPeriodCustomerCollections(dashboardDAO.getCustomerCollections(start, end));
        summary.setPeriodFarmerPayments(dashboardDAO.getFarmerPayments(start, end));

        // 3. Entity counts
        summary.setActiveFarmersCount(dashboardDAO.getActiveFarmersCount());
        summary.setActiveCustomersCount(dashboardDAO.getActiveCustomersCount());

        LOGGER.fine("Compiled dashboard summary for range: " + start + " to " + end);
        return summary;
    }

    public List<RecentFarmerBill> getRecentFarmerBills(int limit) {
        return dashboardDAO.getRecentFarmerBills(limit);
    }

    public List<RecentCustomerSale> getRecentCustomerSales(int limit) {
        return dashboardDAO.getRecentCustomerSales(limit);
    }

    public List<OutstandingSummary> getTopOutstandingFarmers(int limit) {
        return dashboardDAO.getTopOutstandingFarmers(limit);
    }

    public List<OutstandingSummary> getTopOutstandingCustomers(int limit) {
        return dashboardDAO.getTopOutstandingCustomers(limit);
    }
}

