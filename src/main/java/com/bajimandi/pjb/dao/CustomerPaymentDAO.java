package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.CustomerPayment;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for internal customer payments (`customer_receipts` table).
 */
public interface CustomerPaymentDAO {

    /**
     * Inserts a new customer payment record inside an active JDBC transaction.
     *
     * @param conn    Active JDBC connection.
     * @param payment The customer payment to insert.
     * @return Saved payment with generated receipt_id and receipt_number.
     */
    CustomerPayment save(Connection conn, CustomerPayment payment);

    /**
     * Retrieves a customer payment by ID, including joined customer information.
     *
     * @param paymentId Receipt ID.
     * @return Optional containing CustomerPayment if found.
     */
    Optional<CustomerPayment> findById(Long paymentId);

    /**
     * Retrieves a customer payment by its unique payment entry number.
     *
     * @param paymentNumber Unique payment number (e.g., CPAY-202611-0001).
     * @return Optional containing CustomerPayment if found.
     */
    Optional<CustomerPayment> findByPaymentNumber(String paymentNumber);

    /**
     * Searches customer payments matching multi-field filter criteria.
     *
     * @param query       Search query (matches payment number, customer name, reference number, notes).
     * @param customerId  Optional customer filter.
     * @param paymentMode Optional mode filter (CASH, UPI, BANK).
     * @param status      Optional status filter (ACTIVE, REVERSED, or null for all).
     * @param fromDate    Optional start date filter.
     * @param toDate      Optional end date filter.
     * @param sortBy      Sorting order key.
     * @return List of matching CustomerPayment entities.
     */
    List<CustomerPayment> search(String query, Long customerId, String paymentMode,
                                 String status, LocalDate fromDate, LocalDate toDate, String sortBy);

    /**
     * Performs a controlled reversal of a customer payment inside a transaction.
     * Sets status to REVERSED, updates reversal timestamp, reason, and user.
     *
     * @param conn      Active JDBC connection.
     * @param paymentId Target payment ID.
     * @param userId    User ID performing the reversal.
     * @param reason    Reason for payment reversal.
     * @return true if updated successfully.
     */
    boolean reversePayment(Connection conn, Long paymentId, Long userId, String reason);

    /**
     * Generates a collision-safe sequential customer payment number.
     * Format: <PREFIX>-<YYYYMM>-<0001> (e.g. CPAY-202611-0001).
     *
     * @param conn      Active JDBC connection.
     * @param prefix    Prefix string (e.g. "CPAY").
     * @param yearMonth Period year and month.
     * @return Unique formatted payment entry number.
     */
    String generateNextPaymentNumber(Connection conn, String prefix, YearMonth yearMonth);

    /**
     * Returns total active customer collections of all time.
     */
    BigDecimal getTotalPaymentsAmount();

    /**
     * Returns total active customer collections recorded today.
     */
    BigDecimal getTodayPaymentsAmount();

    /**
     * Returns total active customer collections recorded within a specific date range.
     */
    BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate);

    /**
     * Returns total active payments received from a specific customer.
     */
    BigDecimal getTotalActivePaymentsForCustomer(Long customerId);

    /**
     * Returns the most recent customer payment records.
     *
     * @param limit Max records.
     * @return List of recent payments.
     */
    List<CustomerPayment> getRecentPayments(int limit);

    /**
     * Checks whether any payment records exist for the specified customer.
     */
    boolean hasPaymentsForCustomer(Long customerId);
}

