package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.FarmerDao;
import com.bajimandi.pjb.dao.FarmerDaoImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing the Farmer Account Ledger.
 * Computes period opening balances, chronological transaction streams,
 * debit/credit running balances, and segregated farmer advance totals.
 */
public class FarmerLedgerService {

    private static final Logger LOGGER = Logger.getLogger(FarmerLedgerService.class.getName());
    private static final FarmerLedgerService INSTANCE = new FarmerLedgerService();

    private final FarmerDao farmerDao;
    private final ConnectionSupplier connectionSupplier;

    public static FarmerLedgerService getInstance() {
        return INSTANCE;
    }

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    public FarmerLedgerService() {
        this(new FarmerDaoImpl(), DatabaseConfig::getConnection);
    }

    public FarmerLedgerService(FarmerDao farmerDao) {
        this(farmerDao, DatabaseConfig::getConnection);
    }

    public FarmerLedgerService(FarmerDao farmerDao, ConnectionSupplier connectionSupplier) {
        this.farmerDao = farmerDao;
        this.connectionSupplier = (connectionSupplier != null) ? connectionSupplier : DatabaseConfig::getConnection;
    }

    public FarmerLedgerStatement getLedgerStatement(Long farmerId, LocalDate fromDate, LocalDate toDate) {
        return generateStatement(farmerId, fromDate, toDate, "ALL");
    }

    /**
     * Generates a complete chronological ledger statement for the specified farmer.
     *
     * @param farmerId        Target farmer ID.
     * @param fromDate        Optional start date filter.
     * @param toDate          Optional end date filter.
     * @param transactionType 'ALL', 'BILLS', or 'PAYMENTS'.
     * @return FarmerLedgerStatement with calculated period metrics and running balance entries.
     */
    public FarmerLedgerStatement generateStatement(Long farmerId, LocalDate fromDate, LocalDate toDate, String transactionType) {
        if (farmerId == null) {
            throw new IllegalArgumentException("Farmer ID cannot be null to generate ledger statement.");
        }

        Optional<Farmer> farmerOpt = farmerDao.findById(farmerId);
        if (farmerOpt.isEmpty()) {
            throw new IllegalArgumentException("Farmer not found with ID: " + farmerId);
        }
        Farmer farmer = farmerOpt.get();

        FarmerLedgerStatement statement = new FarmerLedgerStatement();
        statement.setFarmerId(farmerId);
        statement.setFarmerName(farmer.getName());
        statement.setFarmerVillage(farmer.getVillage());
        statement.setFarmerMobile(farmer.getMobile());
        statement.setFromDate(fromDate);
        statement.setToDate(toDate);

        try (Connection conn = connectionSupplier.getConnection()) {
            // 1. Calculate Opening Balance for the period (Prior Finalized Bills - Prior Allocated Payments)
            BigDecimal openingBalance = BigDecimal.ZERO;
            if (fromDate != null) {
                openingBalance = calculatePriorBalance(conn, farmerId, fromDate);
            }
            statement.setOpeningBalance(openingBalance);

            // 2. Fetch Period Transactions (Finalized Bills and Payments)
            List<FarmerLedgerEntry> allPeriodEntries = new ArrayList<>();
            allPeriodEntries.addAll(fetchPeriodBills(conn, farmerId, fromDate, toDate));
            allPeriodEntries.addAll(fetchPeriodPayments(conn, farmerId, fromDate, toDate));

            // 3. Sort Chronologically (date ASC, created_at ASC, id ASC)
            allPeriodEntries.sort((a, b) -> {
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
            BigDecimal runningBalance = openingBalance;
            BigDecimal periodBillsTotal = BigDecimal.ZERO;
            BigDecimal periodAllocatedTotal = BigDecimal.ZERO;

            for (FarmerLedgerEntry entry : allPeriodEntries) {
                if (entry.isBill()) {
                    periodBillsTotal = periodBillsTotal.add(entry.getDebit());
                    runningBalance = runningBalance.add(entry.getDebit());
                } else if (entry.isPayment()) {
                    periodAllocatedTotal = periodAllocatedTotal.add(entry.getCredit());
                    runningBalance = runningBalance.subtract(entry.getCredit());
                }
                entry.setRunningBalance(runningBalance);
            }

            statement.setPeriodBillsTotal(periodBillsTotal);
            statement.setPeriodAllocatedTotal(periodAllocatedTotal);
            statement.setClosingOutstandingPayable(runningBalance);

            // 5. Calculate Total Available Farmer Advance (Lifetime Total Payments - Lifetime Total Allocations)
            BigDecimal totalAdvance = calculateTotalAdvance(conn, farmerId);
            statement.setTotalFarmerAdvance(totalAdvance);

            // 6. Apply Transaction Type Filter for Display
            List<FarmerLedgerEntry> filteredEntries = new ArrayList<>();
            for (FarmerLedgerEntry entry : allPeriodEntries) {
                if (transactionType == null || transactionType.isBlank() || "ALL".equalsIgnoreCase(transactionType)) {
                    filteredEntries.add(entry);
                } else if ("BILLS".equalsIgnoreCase(transactionType) && entry.isBill()) {
                    filteredEntries.add(entry);
                } else if ("PAYMENTS".equalsIgnoreCase(transactionType) && entry.isPayment()) {
                    filteredEntries.add(entry);
                }
            }
            statement.setEntries(filteredEntries);

            LOGGER.info(String.format("Generated ledger statement for %s: Opening=₹ %.2f, Bills=₹ %.2f, Paid=₹ %.2f, Closing=₹ %.2f, Advance=₹ %.2f",
                    farmer.getName(), openingBalance.doubleValue(), periodBillsTotal.doubleValue(),
                    periodAllocatedTotal.doubleValue(), runningBalance.doubleValue(), totalAdvance.doubleValue()));

            return statement;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating ledger statement for farmer: " + farmerId, e);
            throw new AppException("Failed to generate farmer ledger statement: " + e.getMessage(), e);
        }
    }

    private BigDecimal calculatePriorBalance(Connection conn, Long farmerId, LocalDate fromDate) throws SQLException {
        String billsSql = "SELECT COALESCE(SUM(net_payable), 0) FROM bills WHERE farmer_id = ? AND status = 'FINALIZED' AND bill_date < ?";
        BigDecimal priorBills = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(billsSql)) {
            ps.setLong(1, farmerId);
            ps.setDate(2, java.sql.Date.valueOf(fromDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    priorBills = rs.getBigDecimal(1);
                }
            }
        }

        String allocSql = "SELECT COALESCE(SUM(pa.allocated_amount), 0) " +
                          "FROM payment_allocations pa " +
                          "JOIN payments p ON pa.payment_id = p.payment_id " +
                          "JOIN bills b ON pa.bill_id = b.bill_id AND b.status = 'FINALIZED' " +
                          "WHERE p.farmer_id = ? AND p.payment_date < ?";
        BigDecimal priorAlloc = BigDecimal.ZERO;
        try (PreparedStatement ps = conn.prepareStatement(allocSql)) {
            ps.setLong(1, farmerId);
            ps.setDate(2, java.sql.Date.valueOf(fromDate));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    priorAlloc = rs.getBigDecimal(1);
                }
            }
        }

        return (priorBills != null ? priorBills : BigDecimal.ZERO)
                .subtract(priorAlloc != null ? priorAlloc : BigDecimal.ZERO)
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private List<FarmerLedgerEntry> fetchPeriodBills(Connection conn, Long farmerId, LocalDate fromDate, LocalDate toDate) throws SQLException {
        List<FarmerLedgerEntry> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT bill_id, bill_no, bill_date, gross_total, expense_total, net_payable, created_at ")
           .append("FROM bills ")
           .append("WHERE farmer_id = ? AND status = 'FINALIZED' ");

        List<Object> params = new ArrayList<>();
        params.add(farmerId);

        if (fromDate != null) {
            sql.append("AND bill_date >= ? ");
            params.add(java.sql.Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND bill_date <= ? ");
            params.add(java.sql.Date.valueOf(toDate));
        }

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    FarmerLedgerEntry entry = new FarmerLedgerEntry();
                    entry.setTransactionId(rs.getLong("bill_id"));
                    entry.setDate(rs.getDate("bill_date").toLocalDate());
                    entry.setTransactionType("BILL");
                    entry.setReferenceNumber(rs.getString("bill_no"));

                    BigDecimal gross = rs.getBigDecimal("gross_total");
                    BigDecimal exp = rs.getBigDecimal("expense_total");
                    entry.setDescription(String.format("Produce Bill (Patti) - Gross: ₹ %.2f, Deductions: ₹ %.2f",
                            gross.doubleValue(), exp.doubleValue()));

                    BigDecimal netPayable = rs.getBigDecimal("net_payable");
                    entry.setDebit(netPayable); // Increases payable
                    entry.setCredit(BigDecimal.ZERO);

                    Timestamp created = rs.getTimestamp("created_at");
                    if (created != null) {
                        entry.setCreatedAt(created.toLocalDateTime());
                    }

                    list.add(entry);
                }
            }
        }

        return list;
    }

    private List<FarmerLedgerEntry> fetchPeriodPayments(Connection conn, Long farmerId, LocalDate fromDate, LocalDate toDate) throws SQLException {
        List<FarmerLedgerEntry> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder();

        sql.append("SELECT p.payment_id, p.payment_date, p.amount, p.payment_mode, p.reference_number, p.notes, p.created_at, ")
           .append("       COALESCE(pa.total_allocated, 0) AS total_allocated ")
           .append("FROM payments p ")
           .append("LEFT JOIN (")
           .append("    SELECT payment_id, SUM(allocated_amount) AS total_allocated ")
           .append("    FROM payment_allocations GROUP BY payment_id")
           .append(") pa ON p.payment_id = pa.payment_id ")
           .append("WHERE p.farmer_id = ? ");

        List<Object> params = new ArrayList<>();
        params.add(farmerId);

        if (fromDate != null) {
            sql.append("AND p.payment_date >= ? ");
            params.add(java.sql.Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND p.payment_date <= ? ");
            params.add(java.sql.Date.valueOf(toDate));
        }

        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    FarmerLedgerEntry entry = new FarmerLedgerEntry();
                    entry.setTransactionId(rs.getLong("payment_id"));
                    entry.setDate(rs.getDate("payment_date").toLocalDate());
                    entry.setTransactionType("PAYMENT");

                    String payNo = String.format("PAY-%05d", rs.getLong("payment_id"));
                    String ref = rs.getString("reference_number");
                    if (ref != null && !ref.isBlank()) {
                        entry.setReferenceNumber(payNo + " (" + ref + ")");
                    } else {
                        entry.setReferenceNumber(payNo);
                    }

                    BigDecimal amount = rs.getBigDecimal("amount");
                    BigDecimal allocated = rs.getBigDecimal("total_allocated");
                    BigDecimal advance = amount.subtract(allocated).max(BigDecimal.ZERO);
                    entry.setUnallocatedAdvance(advance);

                    String mode = rs.getString("payment_mode");
                    String notes = rs.getString("notes");
                    StringBuilder desc = new StringBuilder("Farmer Payment (").append(mode).append(")");
                    if (advance.compareTo(BigDecimal.ZERO) > 0) {
                        desc.append(String.format(" [Allocated: ₹ %.2f, Advance: ₹ %.2f]",
                                allocated.doubleValue(), advance.doubleValue()));
                    }
                    if (notes != null && !notes.isBlank()) {
                        desc.append(" - ").append(notes);
                    }
                    entry.setDescription(desc.toString());

                    entry.setDebit(BigDecimal.ZERO);
                    entry.setCredit(allocated); // Decreases payable by the allocated amount

                    Timestamp created = rs.getTimestamp("created_at");
                    if (created != null) {
                        entry.setCreatedAt(created.toLocalDateTime());
                    }

                    list.add(entry);
                }
            }
        }

        return list;
    }

    private BigDecimal calculateTotalAdvance(Connection conn, Long farmerId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(p.amount), 0) - COALESCE(SUM(pa.allocated), 0) AS total_advance " +
                     "FROM payments p " +
                     "LEFT JOIN (" +
                     "    SELECT payment_id, SUM(allocated_amount) AS allocated " +
                     "    FROM payment_allocations GROUP BY payment_id" +
                     ") pa ON p.payment_id = pa.payment_id " +
                     "WHERE p.farmer_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, farmerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal advance = rs.getBigDecimal("total_advance");
                    return advance != null ? advance.max(BigDecimal.ZERO) : BigDecimal.ZERO;
                }
            }
        }
        return BigDecimal.ZERO;
    }
}
