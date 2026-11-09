package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.OutstandingSummary;
import com.bajimandi.pjb.model.RecentCustomerSale;
import com.bajimandi.pjb.model.RecentFarmerBill;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Data Access Object interface for aggregated financial statistics,
 * recent transactions, and top outstanding debtor/creditor lists.
 */
public interface DashboardDAO {

    /**
     * Calculates total outstanding payable across all farmers from finalized bills minus payments.
     */
    BigDecimal getTotalFarmerPayable();

    /**
     * Calculates total advance payments made to farmers (payments exceeding finalized bills).
     */
    BigDecimal getTotalFarmerAdvances();

    /**
     * Calculates total outstanding receivable (Udhari) owed by customers.
     * Opening balance + Finalized Sales - Receipts.
     */
    BigDecimal getTotalCustomerReceivable();

    /**
     * Calculates total customer advances (receipts exceeding sales + opening balance).
     */
    BigDecimal getTotalCustomerAdvances();

    /**
     * Sum of finalized farmer bills created within the date range.
     */
    BigDecimal getFarmerSales(LocalDate from, LocalDate to);

    /**
     * Sum of finalized customer sales created within the date range.
     */
    BigDecimal getCustomerSales(LocalDate from, LocalDate to);

    /**
     * Sum of expense deductions from finalized farmer bills within the date range.
     */
    BigDecimal getExpenses(LocalDate from, LocalDate to);

    /**
     * Sum of payments received from customers within the date range.
     */
    BigDecimal getCustomerCollections(LocalDate from, LocalDate to);

    /**
     * Sum of payments made to farmers within the date range.
     */
    BigDecimal getFarmerPayments(LocalDate from, LocalDate to);

    /**
     * Retrieves the latest finalized farmer bills with payment allocation status.
     */
    List<RecentFarmerBill> getRecentFarmerBills(int limit);

    /**
     * Retrieves the latest finalized customer sales with payment allocation status.
     */
    List<RecentCustomerSale> getRecentCustomerSales(int limit);

    /**
     * Retrieves the farmers with the highest outstanding payable balance.
     */
    List<OutstandingSummary> getTopOutstandingFarmers(int limit);

    /**
     * Retrieves the customers with the highest outstanding receivable (Udhari) balance.
     */
    List<OutstandingSummary> getTopOutstandingCustomers(int limit);

    /**
     * Counts active farmers registered in the system.
     */
    int getActiveFarmersCount();

    /**
     * Counts active customers registered in the system.
     */
    int getActiveCustomersCount();
}

