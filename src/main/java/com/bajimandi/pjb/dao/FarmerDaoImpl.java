package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerFinancialSummary;
import com.bajimandi.pjb.model.FarmerLedgerItem;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of FarmerDao for MySQL `bajimandi_db`.
 */
public class FarmerDaoImpl implements FarmerDao {

    private static final Logger LOGGER = Logger.getLogger(FarmerDaoImpl.class.getName());

    @Override
    public Optional<Farmer> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }

        String sql = "SELECT f.farmer_id, f.farmer_name, f.mobile, f.village, f.address, f.notes, f.status, f.created_at, " +
                     "       COALESCE(b.bills_count, 0) AS total_bills_count, " +
                     "       COALESCE(b.total_bills, 0) AS total_bills_amount, " +
                     "       COALESCE(p.total_payments, 0) AS total_payments_amount " +
                     "FROM farmers f " +
                     "LEFT JOIN (" +
                     "    SELECT farmer_id, COUNT(*) AS bills_count, SUM(net_payable) AS total_bills " +
                     "    FROM bills WHERE status = 'FINALIZED' GROUP BY farmer_id" +
                     ") b ON f.farmer_id = b.farmer_id " +
                     "LEFT JOIN (" +
                     "    SELECT farmer_id, SUM(amount) AS total_payments " +
                     "    FROM payments GROUP BY farmer_id" +
                     ") p ON f.farmer_id = p.farmer_id " +
                     "WHERE f.farmer_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapFarmerRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding farmer by id: " + id, e);
            throw new AppException("Failed to retrieve farmer by ID", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<Farmer> findByCode(String farmerCode) {
        if (farmerCode == null || farmerCode.isBlank()) {
            return Optional.empty();
        }

        // Try extracting numeric ID if format is F0001, F1, or bare number
        String clean = farmerCode.trim().toUpperCase();
        if (clean.startsWith("F")) {
            clean = clean.substring(1);
        }
        try {
            long parsedId = Long.parseLong(clean);
            return findById(parsedId);
        } catch (NumberFormatException e) {
            LOGGER.fine("Farmer code " + farmerCode + " is not numeric ID; querying by name");
        }

        // Fallback: search by exact name match
        String sql = "SELECT farmer_id FROM farmers WHERE LOWER(farmer_name) = LOWER(?) LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, farmerCode.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return findById(rs.getLong("farmer_id"));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error finding farmer by code: " + farmerCode, e);
        }
        return Optional.empty();
    }

    @Override
    public List<Farmer> findAll() {
        return search(null, null, "NAME", 0, 1000);
    }

    @Override
    public List<Farmer> findAllActive() {
        return search(null, "ACTIVE", "NAME", 0, 1000);
    }

    @Override
    public List<Farmer> search(String query) {
        return search(query, "ACTIVE", "NAME", 0, 200);
    }

    @Override
    public List<Farmer> search(String query, String statusFilter, String sortBy, int offset, int limit) {
        List<Farmer> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT f.farmer_id, f.farmer_name, f.mobile, f.village, f.address, f.notes, f.status, f.created_at, ")
           .append("       COALESCE(b.bills_count, 0) AS total_bills_count, ")
           .append("       COALESCE(b.total_bills, 0) AS total_bills_amount, ")
           .append("       COALESCE(p.total_payments, 0) AS total_payments_amount, ")
           .append("       COALESCE(a.total_allocated, 0) AS total_allocated_amount, ")
           .append("       (COALESCE(b.total_bills, 0) - COALESCE(a.total_allocated, 0)) AS balance ")
           .append("FROM farmers f ")
           .append("LEFT JOIN (")
           .append("    SELECT farmer_id, COUNT(*) AS bills_count, SUM(net_payable) AS total_bills ")
           .append("    FROM bills WHERE status = 'FINALIZED' GROUP BY farmer_id")
           .append(") b ON f.farmer_id = b.farmer_id ")
           .append("LEFT JOIN (")
           .append("    SELECT farmer_id, SUM(amount) AS total_payments ")
           .append("    FROM payments GROUP BY farmer_id")
           .append(") p ON f.farmer_id = p.farmer_id ")
           .append("LEFT JOIN (")
           .append("    SELECT p.farmer_id, SUM(pa.allocated_amount) AS total_allocated ")
           .append("    FROM payment_allocations pa ")
           .append("    JOIN payments p ON pa.payment_id = p.payment_id ")
           .append("    GROUP BY p.farmer_id")
           .append(") a ON f.farmer_id = a.farmer_id ")
           .append("WHERE 1=1 ");

        List<Object> params = new ArrayList<>();

        // Status Filter
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append("AND f.status = ? ");
            params.add(statusFilter.toUpperCase().trim());
        }

        // Query Filter
        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim() + "%";
            sql.append("AND (f.farmer_name LIKE ? OR f.mobile LIKE ? OR f.village LIKE ? OR CAST(f.farmer_id AS CHAR) = ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(query.trim());
        }

        // Sorting
        if ("NEWEST".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY f.farmer_id DESC ");
        } else if ("OUTSTANDING".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY balance DESC, f.farmer_name ASC ");
        } else {
            // Default: Name A-Z
            sql.append("ORDER BY f.farmer_name ASC ");
        }

        sql.append("LIMIT ? OFFSET ?");
        params.add(Math.max(1, limit));
        params.add(Math.max(0, offset));

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapFarmerRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error searching farmers with query: " + query, e);
            throw new AppException("Failed searching farmers", e);
        }
        return list;
    }

    @Override
    public int countFiltered(String query, String statusFilter) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM farmers f WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append("AND f.status = ? ");
            params.add(statusFilter.toUpperCase().trim());
        }

        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim() + "%";
            sql.append("AND (f.farmer_name LIKE ? OR f.mobile LIKE ? OR f.village LIKE ? OR CAST(f.farmer_id AS CHAR) = ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(query.trim());
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error counting filtered farmers", e);
        }
        return 0;
    }

    @Override
    public List<Farmer> findDuplicates(String name, String mobile, Long excludeFarmerId) {
        List<Farmer> list = new ArrayList<>();
        String trimmedName = name != null ? name.trim() : "";
        String trimmedMobile = mobile != null ? mobile.trim() : "";

        if (trimmedName.isEmpty() && trimmedMobile.isEmpty()) {
            return list;
        }

        StringBuilder sql = new StringBuilder();
        sql.append("SELECT farmer_id, farmer_name, mobile, village, address, notes, status, created_at ")
           .append("FROM farmers ")
           .append("WHERE ((? != '' AND mobile = ?) OR (? != '' AND LOWER(TRIM(farmer_name)) = LOWER(?))) ");

        if (excludeFarmerId != null) {
            sql.append("AND farmer_id != ? ");
        }
        sql.append("LIMIT 5");

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            ps.setString(1, trimmedMobile);
            ps.setString(2, trimmedMobile);
            ps.setString(3, trimmedName);
            ps.setString(4, trimmedName);

            if (excludeFarmerId != null) {
                ps.setLong(5, excludeFarmerId);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Farmer f = new Farmer();
                    f.setId(rs.getLong("farmer_id"));
                    f.setName(rs.getString("farmer_name"));
                    f.setMobile(rs.getString("mobile"));
                    f.setVillage(rs.getString("village"));
                    f.setAddress(rs.getString("address"));
                    f.setNotes(rs.getString("notes"));
                    f.setStatus(rs.getString("status"));
                    list.add(f);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking duplicate farmers: " + e.getMessage());
        }
        return list;
    }

    @Override
    public String generateNextFarmerCode() {
        String sql = "SELECT COALESCE(MAX(farmer_id), 0) + 1 FROM farmers";
        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                long nextId = rs.getLong(1);
                return String.format("F%04d", nextId);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error generating next farmer code: " + e.getMessage());
        }
        return "F" + (System.currentTimeMillis() % 10000);
    }

    @Override
    public Farmer save(Farmer farmer) {
        String sql = "INSERT INTO farmers (farmer_name, mobile, village, address, notes, status) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, farmer.getName() != null ? farmer.getName().trim() : "");
            ps.setString(2, farmer.getMobile() != null && !farmer.getMobile().isBlank() ? farmer.getMobile().trim() : null);
            ps.setString(3, farmer.getVillage() != null ? farmer.getVillage().trim() : "");
            ps.setString(4, farmer.getAddress() != null && !farmer.getAddress().isBlank() ? farmer.getAddress().trim() : null);
            ps.setString(5, farmer.getNotes() != null && !farmer.getNotes().isBlank() ? farmer.getNotes().trim() : null);
            ps.setString(6, farmer.getStatus() != null ? farmer.getStatus() : "ACTIVE");

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        farmer.setId(keys.getLong(1));
                    }
                }
            }
            return farmer;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error saving farmer: " + farmer.getName(), e);
            throw new AppException("Failed to save farmer: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(Farmer farmer) {
        if (farmer.getId() == null) {
            throw new IllegalArgumentException("Cannot update farmer without ID");
        }

        String sql = "UPDATE farmers SET farmer_name = ?, mobile = ?, village = ?, address = ?, notes = ?, status = ? " +
                     "WHERE farmer_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, farmer.getName() != null ? farmer.getName().trim() : "");
            ps.setString(2, farmer.getMobile() != null && !farmer.getMobile().isBlank() ? farmer.getMobile().trim() : null);
            ps.setString(3, farmer.getVillage() != null ? farmer.getVillage().trim() : "");
            ps.setString(4, farmer.getAddress() != null && !farmer.getAddress().isBlank() ? farmer.getAddress().trim() : null);
            ps.setString(5, farmer.getNotes() != null && !farmer.getNotes().isBlank() ? farmer.getNotes().trim() : null);
            ps.setString(6, farmer.getStatus() != null ? farmer.getStatus() : "ACTIVE");
            ps.setLong(7, farmer.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating farmer: " + farmer.getId(), e);
            throw new AppException("Failed to update farmer", e);
        }
    }

    @Override
    public boolean updateStatus(Long farmerId, String status) {
        if (farmerId == null) {
            return false;
        }
        String sql = "UPDATE farmers SET status = ? WHERE farmer_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status != null ? status.toUpperCase() : "ACTIVE");
            ps.setLong(2, farmerId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating status for farmer: " + farmerId, e);
            throw new AppException("Failed to update farmer status", e);
        }
    }

    @Override
    public boolean softDelete(Long id) {
        return updateStatus(id, "INACTIVE");
    }

    @Override
    public boolean updateBalance(Long farmerId, BigDecimal newBalance) {
        return true; // Maintained for legacy compatibility
    }

    @Override
    public boolean adjustBalance(Long farmerId, BigDecimal delta) {
        return true; // Maintained for legacy compatibility
    }

    @Override
    public FarmerFinancialSummary getFinancialSummary(Long farmerId) {
        if (farmerId == null) {
            return FarmerFinancialSummary.empty();
        }

        String sql = "SELECT " +
                     "    COALESCE(b.bills_count, 0) AS bills_count, " +
                     "    COALESCE(b.total_bills, 0) AS total_bills, " +
                     "    COALESCE(p.total_payments, 0) AS total_payments, " +
                     "    COALESCE(a.total_allocated, 0) AS total_allocated " +
                     "FROM farmers f " +
                     "LEFT JOIN (" +
                     "    SELECT farmer_id, COUNT(*) AS bills_count, SUM(net_payable) AS total_bills " +
                     "    FROM bills WHERE status = 'FINALIZED' AND farmer_id = ? GROUP BY farmer_id" +
                     ") b ON f.farmer_id = b.farmer_id " +
                     "LEFT JOIN (" +
                     "    SELECT farmer_id, SUM(amount) AS total_payments " +
                     "    FROM payments WHERE farmer_id = ? GROUP BY farmer_id" +
                     ") p ON f.farmer_id = p.farmer_id " +
                     "LEFT JOIN (" +
                     "    SELECT p.farmer_id, SUM(pa.allocated_amount) AS total_allocated " +
                     "    FROM payment_allocations pa " +
                     "    JOIN payments p ON pa.payment_id = p.payment_id " +
                     "    WHERE p.farmer_id = ? GROUP BY p.farmer_id" +
                     ") a ON f.farmer_id = a.farmer_id " +
                     "WHERE f.farmer_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, farmerId);
            ps.setLong(2, farmerId);
            ps.setLong(3, farmerId);
            ps.setLong(4, farmerId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int count = rs.getInt("bills_count");
                    BigDecimal billsTotal = rs.getBigDecimal("total_bills");
                    BigDecimal paymentsTotal = rs.getBigDecimal("total_payments");
                    BigDecimal allocatedTotal = rs.getBigDecimal("total_allocated");

                    return new FarmerFinancialSummary(billsTotal, count, paymentsTotal, allocatedTotal);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error retrieving financial summary for farmer: " + farmerId, e);
        }
        return FarmerFinancialSummary.empty();
    }

    @Override
    public List<FarmerLedgerItem> getLedger(Long farmerId, LocalDate fromDate, LocalDate toDate, String transactionType) {
        List<FarmerLedgerItem> items = new ArrayList<>();
        if (farmerId == null) {
            return items;
        }

        // Union between finalized bills and payments
        String sql = "SELECT " +
                     "    b.bill_date AS tx_date, " +
                     "    'BILL' AS tx_type, " +
                     "    b.bill_no AS ref_no, " +
                     "    CONCAT('Produce Bill (Patti) - Gross: ₹', FORMAT(b.gross_total, 2), ', Deductions: ₹', FORMAT(b.expense_total, 2)) AS description, " +
                     "    0.00 AS debit_amount, " +
                     "    b.net_payable AS credit_amount, " +
                     "    b.created_at AS created_ts " +
                     "FROM bills b " +
                     "WHERE b.farmer_id = ? AND b.status = 'FINALIZED' " +
                     "  AND (? IS NULL OR b.bill_date >= ?) " +
                     "  AND (? IS NULL OR b.bill_date <= ?) " +
                     "UNION ALL " +
                     "SELECT " +
                     "    p.payment_date AS tx_date, " +
                     "    'PAYMENT' AS tx_type, " +
                     "    COALESCE(p.reference_number, CONCAT('PAY-', p.payment_id)) AS ref_no, " +
                     "    CONCAT('Farmer Payment (', p.payment_mode, ')', CASE WHEN p.notes IS NOT NULL AND p.notes != '' THEN CONCAT(' - ', p.notes) ELSE '' END) AS description, " +
                     "    p.amount AS debit_amount, " +
                     "    0.00 AS credit_amount, " +
                     "    p.created_at AS created_ts " +
                     "FROM payments p " +
                     "WHERE p.farmer_id = ? " +
                     "  AND (? IS NULL OR p.payment_date >= ?) " +
                     "  AND (? IS NULL OR p.payment_date <= ?) " +
                     "ORDER BY tx_date ASC, created_ts ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            Date sqlFrom = fromDate != null ? Date.valueOf(fromDate) : null;
            Date sqlTo = toDate != null ? Date.valueOf(toDate) : null;

            // Bill parameters
            ps.setLong(1, farmerId);
            ps.setDate(2, sqlFrom);
            ps.setDate(3, sqlFrom);
            ps.setDate(4, sqlTo);
            ps.setDate(5, sqlTo);

            // Payment parameters
            ps.setLong(6, farmerId);
            ps.setDate(7, sqlFrom);
            ps.setDate(8, sqlFrom);
            ps.setDate(9, sqlTo);
            ps.setDate(10, sqlTo);

            BigDecimal runningBalance = BigDecimal.ZERO;

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate date = rs.getDate("tx_date").toLocalDate();
                    String type = rs.getString("tx_type");
                    String refNo = rs.getString("ref_no");
                    String desc = rs.getString("description");
                    BigDecimal debit = rs.getBigDecimal("debit_amount");
                    BigDecimal credit = rs.getBigDecimal("credit_amount");

                    // Running balance calculation: Previous + Credit - Debit
                    runningBalance = runningBalance.add(credit).subtract(debit);

                    FarmerLedgerItem item = new FarmerLedgerItem(date, type, refNo, desc, debit, credit, runningBalance);

                    // Apply transaction type filter if specified
                    if (transactionType == null || transactionType.isBlank() || "ALL".equalsIgnoreCase(transactionType)) {
                        items.add(item);
                    } else if ("BILLS".equalsIgnoreCase(transactionType) && item.isBill()) {
                        items.add(item);
                    } else if ("PAYMENTS".equalsIgnoreCase(transactionType) && item.isPayment()) {
                        items.add(item);
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating ledger for farmer: " + farmerId, e);
        }
        return items;
    }

    private Farmer mapFarmerRow(ResultSet rs) throws SQLException {
        Farmer f = new Farmer();
        f.setId(rs.getLong("farmer_id"));
        f.setName(rs.getString("farmer_name"));
        f.setMobile(rs.getString("mobile"));
        f.setVillage(rs.getString("village"));
        f.setAddress(rs.getString("address"));
        f.setNotes(rs.getString("notes"));
        f.setStatus(rs.getString("status"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            f.setCreatedAt(created.toLocalDateTime());
        }

        // Financial aggregates (if present in projection)
        try {
            int count = rs.getInt("total_bills_count");
            BigDecimal payable = rs.getBigDecimal("total_bills_amount");
            BigDecimal paid = rs.getBigDecimal("total_payments_amount");

            f.setTotalBillsCount(count);
            f.setTotalPayable(payable != null ? payable : BigDecimal.ZERO);
            f.setTotalPaid(paid != null ? paid : BigDecimal.ZERO);

            BigDecimal allocated = null;
            try {
                allocated = rs.getBigDecimal("total_allocated_amount");
            } catch (SQLException ignored) {}

            if (allocated != null) {
                f.setOutstandingBalance(f.getTotalPayable().subtract(allocated).max(BigDecimal.ZERO));
                f.setUnallocatedAdvance(f.getTotalPaid().subtract(allocated).max(BigDecimal.ZERO));
            } else {
                BigDecimal netDiff = f.getTotalPayable().subtract(f.getTotalPaid());
                if (netDiff.compareTo(BigDecimal.ZERO) > 0) {
                    f.setOutstandingBalance(netDiff);
                    f.setUnallocatedAdvance(BigDecimal.ZERO);
                } else if (netDiff.compareTo(BigDecimal.ZERO) < 0) {
                    f.setOutstandingBalance(BigDecimal.ZERO);
                    f.setUnallocatedAdvance(netDiff.negate());
                } else {
                    f.setOutstandingBalance(BigDecimal.ZERO);
                    f.setUnallocatedAdvance(BigDecimal.ZERO);
                }
            }
        } catch (SQLException ignored) {
            // Aggregate columns not in query projection
        }

        return f;
    }
}
