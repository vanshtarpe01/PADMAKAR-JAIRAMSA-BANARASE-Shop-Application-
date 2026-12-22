package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.CustomerDao;
import com.bajimandi.pjb.dao.CustomerDaoImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerLedgerEntry;
import com.bajimandi.pjb.model.CustomerLedgerStatement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing the Customer Udhari Ledger.
 * Computes period opening balances, chronological transaction streams,
 * debit/credit running balances, and segregated customer advance totals.
 *
 * Formulas:
 * Customer Outstanding = Opening Balance + Finalized Sales - Valid Allocated Payments
 * Customer Advance = Valid Payments - Total Valid Allocations
 */
public class CustomerLedgerService {

    private static final Logger LOGGER = Logger.getLogger(CustomerLedgerService.class.getName());
    private static final CustomerLedgerService INSTANCE = new CustomerLedgerService();

    private final CustomerDao customerDao;
    private final ConnectionSupplier connectionSupplier;

    public static CustomerLedgerService getInstance() {
        return INSTANCE;
    }

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    public CustomerLedgerService() {
        this(new CustomerDaoImpl(), DatabaseConfig::getConnection);
    }

    public CustomerLedgerService(CustomerDao customerDao) {
        this(customerDao, DatabaseConfig::getConnection);
    }

    public CustomerLedgerService(CustomerDao customerDao, ConnectionSupplier connectionSupplier) {
        this.customerDao = customerDao;
        this.connectionSupplier = (connectionSupplier != null) ? connectionSupplier : DatabaseConfig::getConnection;
    }

    public CustomerLedgerStatement getLedgerStatement(Long customerId, LocalDate fromDate, LocalDate toDate) {
        return generateStatement(customerId, fromDate, toDate, "ALL");
    }

    /**
     * Generates a complete chronological ledger statement for the specified customer.
     *
     * @param customerId      Target customer ID.
     * @param fromDate        Optional start date filter.
     * @param toDate          Optional end date filter.
     * @param transactionType 'ALL', 'SALE', or 'PAYMENT'.
     * @return CustomerLedgerStatement with calculated period metrics and running balance entries.
     */
    public CustomerLedgerStatement generateStatement(Long customerId, LocalDate fromDate, LocalDate toDate, String transactionType) {
        if (customerId == null) {
            throw new IllegalArgumentException("Customer ID cannot be null to generate ledger statement.");
        }

        Optional<Customer> customerOpt = customerDao.findById(customerId);
        if (customerOpt.isEmpty()) {
            throw new IllegalArgumentException("Customer not found with ID: " + customerId);
        }
        Customer customer = customerOpt.get();

        CustomerLedgerStatement statement = new CustomerLedgerStatement();
        statement.setCustomerId(customerId);
        statement.setCustomerName(customer.getName());
        statement.setCustomerBusiness(customer.getBusinessName());
        statement.setCustomerVillage(customer.getVillage());
        statement.setCustomerMobile(customer.getMobile());
        statement.setFromDate(fromDate);
        statement.setToDate(toDate);

        try (Connection conn = connectionSupplier.getConnection()) {
            // 1. Calculate Period Opening Balance:
            // Base Customer Opening Balance + (Prior Finalized Sales - Prior Valid Allocated Payments)
            BigDecimal baseOpening = customer.getOpeningBalance() != null ? customer.getOpeningBalance() : BigDecimal.ZERO;
            BigDecimal priorBalance = BigDecimal.ZERO;
            if (fromDate != null) {
                priorBalance = calculatePriorSalesMinusAllocations(conn, customerId, fromDate);
            }
            BigDecimal periodOpening = baseOpening.add(priorBalance).setScale(2, RoundingMode.HALF_UP);
            statement.setOpeningOutstanding(periodOpening);

            // 2. Fetch Period Transactions (Finalized Sales and Customer Payments)
            List<CustomerLedgerEntry> allPeriodEntries = new ArrayList<>();

            // If no fromDate filter or fromDate starts on or before opening date, add opening balance as first visual row if > 0
            if (fromDate == null && baseOpening.compareTo(BigDecimal.ZERO) > 0) {
                CustomerLedgerEntry obEntry = new CustomerLedgerEntry(
                        0L,
                        customer.getOpeningBalanceDate() != null ? customer.getOpeningBalanceDate() : LocalDate.now(),
                        "OPENING_BALANCE",
                        "OB-" + customer.getCustomerCode(),
                        "Initial Customer Account Opening Balance",
                        baseOpening,
                        BigDecimal.ZERO,
                        customer.getCreatedAt()
                );
                obEntry.setRunningBalance(baseOpening);
                allPeriodEntries.add(obEntry);
            }

            allPeriodEntries.addAll(fetchPeriodSales(conn, customerId, fromDate, toDate));
            allPeriodEntries.addAll(fetchPeriodPayments(conn, customerId, fromDate, toDate));

            // 3. Sort Chronologically (OPENING_BALANCE first, then date ASC, createdAt ASC, transactionId ASC)
            allPeriodEntries.sort((a, b) -> {
                if (a.isOpeningBalance() != b.isOpeningBalance()) {
                    return a.isOpeningBalance() ? -1 : 1;
                }
                int cmp = a.getDate().compareTo(b.getDate());
                if (cmp != 0) return cmp;
                if (a.getCreatedAt() != null && b.getCreatedAt() != null) {
                    cmp = a.getCreatedAt().compareTo(b.getCreatedAt());
                    if (cmp != 0) return cmp;
                }
                return Long.compare(
                        a.getTransactionId() != null ? a.getTransactionId() : 0L,
                        b.getTransactionId() != null ? b.getTransactionId() : 0L
                );
            });

            // 4. Compute Running Balances and Period Totals
            // Base running balance begins with periodOpening
            BigDecimal runningBalance = (fromDate != null) ? periodOpening : BigDecimal.ZERO;
            BigDecimal periodSalesTotal = BigDecimal.ZERO;
            BigDecimal periodAllocatedTotal = BigDecimal.ZERO;
            BigDecimal periodPaymentsTotal = BigDecimal.ZERO;

            for (CustomerLedgerEntry entry : allPeriodEntries) {
                if (entry.isOpeningBalance()) {
                    runningBalance = runningBalance.add(entry.getDebit());
                    entry.setRunningBalance(runningBalance);
                } else if (entry.isSale()) {
                    periodSalesTotal = periodSalesTotal.add(entry.getDebit());
                    runningBalance = runningBalance.add(entry.getDebit());
                    entry.setRunningBalance(runningBalance);
                } else if (entry.isPayment()) {
                    periodAllocatedTotal = periodAllocatedTotal.add(entry.getCredit());
                    runningBalance = runningBalance.subtract(entry.getCredit());
                    entry.setRunningBalance(runningBalance);
                }
            }

            // Period Payments Received (Total Cash Inward regardless of allocation)
            periodPaymentsTotal = fetchPeriodTotalPaymentsReceived(conn, customerId, fromDate, toDate);

            statement.setPeriodSalesTotal(periodSalesTotal);
            statement.setPeriodAllocatedTotal(periodAllocatedTotal);
            statement.setPeriodPaymentsReceivedTotal(periodPaymentsTotal);
            statement.setClosingOutstandingUdhari(runningBalance);

            // 5. Calculate Total Available Customer Advance (Lifetime Total Active Payments - Lifetime Total Active Allocations)
            BigDecimal totalAdvance = calculateTotalAdvance(conn, customerId);
            statement.setTotalCustomerAdvance(totalAdvance);

            // 6. Apply Transaction Type Filter for Display
            List<CustomerLedgerEntry> filteredEntries = new ArrayList<>();
            for (CustomerLedgerEntry entry : allPeriodEntries) {
                if (transactionType == null || transactionType.isBlank() || "ALL".equalsIgnoreCase(transactionType)) {
                    filteredEntries.add(entry);
                } else if ("SALE".equalsIgnoreCase(transactionType) && (entry.isSale() || entry.isOpeningBalance())) {
                    filteredEntries.add(entry);
                } else if ("PAYMENT".equalsIgnoreCase(transactionType) && entry.isPayment()) {
                    filteredEntries.add(entry);
                }
            }
            statement.setEntries(filteredEntries);

            LOGGER.info(String.format("Generated customer ledger statement for %s: Opening=₹ %.2f, Sales=₹ %.2f, Paid=₹ %.2f, Allocated=₹ %.2f, Closing=₹ %.2f, Advance=₹ %.2f",
                    customer.getName(), periodOpening.doubleValue(), periodSalesTotal.doubleValue(),
                    periodPaymentsTotal.doubleValue(), periodAllocatedTotal.doubleValue(),
                    runningBalance.doubleValue(), totalAdvance.doubleValue()));

            return statement;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating ledger statement for customer: " + customerId, e);
            throw new AppException("Failed to generate customer ledger statement: " + e.getMessage(), e);
        }
    }

    private BigDecimal calculatePriorSalesMinusAllocations(Connection conn, Long customerId, LocalDate fromDate) throws SQLException {
        BigDecimal priorSales = BigDecimal.ZERO;
        BigDecimal priorAllocations = BigDecimal.ZERO;

        // Prior finalized sales
        String salesSql = "SELECT COALESCE(SUM(net_total), 0.00) FROM customer_sales " +
                          "WHERE customer_id = ? AND status = 'FINALIZED' AND sale_date < ?";
        try (PreparedStatement ps = conn.prepareStatement(salesSql)) {
            ps.setLong(1, customerId);
            ps.setDate(2, Date.valueOf(fromDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) priorSales = rs.getBigDecimal(1);
            }
        }

        // Prior allocated payments
        String allocSql = "SELECT COALESCE(SUM(cpa.allocated_amount), 0.00) " +
                          "FROM customer_payment_allocations cpa " +
                          "JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                          "WHERE cr.customer_id = ? AND cr.status = 'ACTIVE' AND cr.receipt_date < ?";
        try (PreparedStatement ps = conn.prepareStatement(allocSql)) {
            ps.setLong(1, customerId);
            ps.setDate(2, Date.valueOf(fromDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) priorAllocations = rs.getBigDecimal(1);
            }
        }

        if (priorSales == null) priorSales = BigDecimal.ZERO;
        if (priorAllocations == null) priorAllocations = BigDecimal.ZERO;

        return priorSales.subtract(priorAllocations);
    }

    private List<CustomerLedgerEntry> fetchPeriodSales(Connection conn, Long customerId, LocalDate fromDate, LocalDate toDate) throws SQLException {
        List<CustomerLedgerEntry> entries = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT sale_id, invoice_no, sale_date, net_total, notes, created_at " +
                "FROM customer_sales " +
                "WHERE customer_id = ? AND status = 'FINALIZED' "
        );
        List<Object> params = new ArrayList<>();
        params.add(customerId);

        if (fromDate != null) {
            sql.append("AND sale_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND sale_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long saleId = rs.getLong("sale_id");
                    String invoiceNo = rs.getString("invoice_no");
                    LocalDate date = rs.getDate("sale_date").toLocalDate();
                    BigDecimal netTotal = rs.getBigDecimal("net_total");
                    String notes = rs.getString("notes");
                    Timestamp createdAt = rs.getTimestamp("created_at");

                    String desc = (notes != null && !notes.isBlank()) ? "Customer Sale: " + notes : "Customer Sale Invoice";

                    CustomerLedgerEntry entry = new CustomerLedgerEntry(
                            saleId, date, "SALE", invoiceNo, desc, netTotal, BigDecimal.ZERO,
                            createdAt != null ? createdAt.toLocalDateTime() : null
                    );
                    entry.setStatus("FINALIZED");
                    entries.add(entry);
                }
            }
        }
        return entries;
    }

    private List<CustomerLedgerEntry> fetchPeriodPayments(Connection conn, Long customerId, LocalDate fromDate, LocalDate toDate) throws SQLException {
        List<CustomerLedgerEntry> entries = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT cr.receipt_id, cr.receipt_number, cr.receipt_date, cr.amount, cr.payment_mode, " +
                "       cr.reference_number, cr.notes, cr.status, cr.created_at, " +
                "       COALESCE(SUM(cpa.allocated_amount), 0.00) AS total_allocated " +
                "FROM customer_receipts cr " +
                "LEFT JOIN customer_payment_allocations cpa ON cr.receipt_id = cpa.receipt_id " +
                "WHERE cr.customer_id = ? AND cr.status = 'ACTIVE' "
        );
        List<Object> params = new ArrayList<>();
        params.add(customerId);

        if (fromDate != null) {
            sql.append("AND cr.receipt_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND cr.receipt_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        sql.append("GROUP BY cr.receipt_id ");

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long receiptId = rs.getLong("receipt_id");
                    String receiptNum = rs.getString("receipt_number");
                    if (receiptNum == null || receiptNum.isBlank()) {
                        receiptNum = String.format("CPAY-%05d", receiptId);
                    }
                    LocalDate date = rs.getDate("receipt_date").toLocalDate();
                    BigDecimal totalAmount = rs.getBigDecimal("amount");
                    String mode = rs.getString("payment_mode");
                    String refNo = rs.getString("reference_number");
                    String notes = rs.getString("notes");
                    Timestamp createdAt = rs.getTimestamp("created_at");
                    BigDecimal totalAllocated = rs.getBigDecimal("total_allocated");

                    BigDecimal advance = totalAmount.subtract(totalAllocated).max(BigDecimal.ZERO);

                    StringBuilder desc = new StringBuilder("Payment via " + mode);
                    if (refNo != null && !refNo.isBlank()) {
                        desc.append(" [Ref: ").append(refNo).append("]");
                    }
                    if (advance.compareTo(BigDecimal.ZERO) > 0) {
                        desc.append(String.format(" (Allocated: ₹ %.2f, Advance: ₹ %.2f)",
                                totalAllocated.doubleValue(), advance.doubleValue()));
                    }
                    if (notes != null && !notes.isBlank()) {
                        desc.append(" - ").append(notes);
                    }

                    CustomerLedgerEntry entry = new CustomerLedgerEntry(
                            receiptId, date, "PAYMENT", receiptNum, desc.toString(),
                            BigDecimal.ZERO, totalAllocated,
                            createdAt != null ? createdAt.toLocalDateTime() : null
                    );
                    entry.setStatus("ACTIVE");
                    entries.add(entry);
                }
            }
        }
        return entries;
    }

    private BigDecimal fetchPeriodTotalPaymentsReceived(Connection conn, Long customerId, LocalDate fromDate, LocalDate toDate) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(SUM(amount), 0.00) FROM customer_receipts " +
                "WHERE customer_id = ? AND status = 'ACTIVE' "
        );
        List<Object> params = new ArrayList<>();
        params.add(customerId);

        if (fromDate != null) {
            sql.append("AND receipt_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND receipt_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal val = rs.getBigDecimal(1);
                    return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                }
            }
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateTotalAdvance(Connection conn, Long customerId) throws SQLException {
        BigDecimal totalPayments = BigDecimal.ZERO;
        BigDecimal totalAllocations = BigDecimal.ZERO;

        String paySql = "SELECT COALESCE(SUM(amount), 0.00) FROM customer_receipts WHERE customer_id = ? AND status = 'ACTIVE'";
        try (PreparedStatement ps = conn.prepareStatement(paySql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) totalPayments = rs.getBigDecimal(1);
            }
        }

        String allocSql = "SELECT COALESCE(SUM(cpa.allocated_amount), 0.00) " +
                          "FROM customer_payment_allocations cpa " +
                          "JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                          "WHERE cr.customer_id = ? AND cr.status = 'ACTIVE'";
        try (PreparedStatement ps = conn.prepareStatement(allocSql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) totalAllocations = rs.getBigDecimal(1);
            }
        }

        if (totalPayments == null) totalPayments = BigDecimal.ZERO;
        if (totalAllocations == null) totalAllocations = BigDecimal.ZERO;

        BigDecimal advance = totalPayments.subtract(totalAllocations);
        return advance.compareTo(BigDecimal.ZERO) > 0 ? advance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}

