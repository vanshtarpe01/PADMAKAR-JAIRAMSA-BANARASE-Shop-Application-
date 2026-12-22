package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.FarmerBill;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of FarmerBillDAO for MySQL `bills` table.
 */
public class FarmerBillDAOImpl implements FarmerBillDAO {

    private static final Logger LOGGER = Logger.getLogger(FarmerBillDAOImpl.class.getName());

    private final BillItemDAO billItemDAO;
    private final BillExpenseDAO billExpenseDAO;

    public FarmerBillDAOImpl() {
        this(new BillItemDAOImpl(), new BillExpenseDAOImpl());
    }

    public FarmerBillDAOImpl(BillItemDAO billItemDAO, BillExpenseDAO billExpenseDAO) {
        this.billItemDAO = billItemDAO;
        this.billExpenseDAO = billExpenseDAO;
    }

    @Override
    public Optional<FarmerBill> findById(Long billId) {
        if (billId == null) {
            return Optional.empty();
        }

        String sql = "SELECT b.bill_id, b.bill_no, b.farmer_id, b.bill_date, " +
                     "       b.gross_total, b.commission_percentage, b.commission_amount, b.expense_total, b.net_payable, " +
                     "       b.status, b.notes, b.created_at, b.finalized_at, " +
                     "       f.farmer_name, f.mobile, f.village, " +
                     "       COALESCE(pa.total_paid, 0.00) AS amount_paid " +
                     "FROM bills b " +
                     "LEFT JOIN farmers f ON b.farmer_id = f.farmer_id " +
                     "LEFT JOIN (SELECT bill_id, SUM(allocated_amount) AS total_paid FROM payment_allocations GROUP BY bill_id) pa " +
                     "       ON b.bill_id = pa.bill_id " +
                     "WHERE b.bill_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    FarmerBill bill = mapRow(rs);
                    bill.setItems(billItemDAO.findByBillId(billId));
                    bill.setExpenses(billExpenseDAO.findByBillId(billId));
                    return Optional.of(bill);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding bill by ID: " + billId, e);
            throw new AppException("Database error finding bill by ID", e);
        }

        return Optional.empty();
    }

    @Override
    public Optional<FarmerBill> findByIdForUpdate(Connection conn, Long billId) {
        if (billId == null || conn == null) {
            return Optional.empty();
        }

        String sql = "SELECT b.bill_id, b.bill_no, b.farmer_id, b.bill_date, " +
                     "       b.gross_total, b.commission_percentage, b.commission_amount, b.expense_total, b.net_payable, " +
                     "       b.status, b.notes, b.created_at, b.finalized_at, " +
                     "       f.farmer_name, f.mobile, f.village, " +
                     "       0.00 AS amount_paid " +
                     "FROM bills b " +
                     "LEFT JOIN farmers f ON b.farmer_id = f.farmer_id " +
                     "WHERE b.bill_id = ? FOR UPDATE";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed locking bill by ID for update: " + billId, e);
            throw new AppException("Database error locking bill for update", e);
        }

        return Optional.empty();
    }

    @Override
    public Optional<FarmerBill> findByBillNo(String billNo) {
        if (billNo == null || billNo.isBlank()) {
            return Optional.empty();
        }

        String sql = "SELECT b.bill_id, b.bill_no, b.farmer_id, b.bill_date, " +
                     "       b.gross_total, b.commission_percentage, b.commission_amount, b.expense_total, b.net_payable, " +
                     "       b.status, b.notes, b.created_at, b.finalized_at, " +
                     "       f.farmer_name, f.mobile, f.village, " +
                     "       COALESCE(pa.total_paid, 0.00) AS amount_paid " +
                     "FROM bills b " +
                     "LEFT JOIN farmers f ON b.farmer_id = f.farmer_id " +
                     "LEFT JOIN (SELECT bill_id, SUM(allocated_amount) AS total_paid FROM payment_allocations GROUP BY bill_id) pa " +
                     "       ON b.bill_id = pa.bill_id " +
                     "WHERE LOWER(TRIM(b.bill_no)) = LOWER(TRIM(?))";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, billNo.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    FarmerBill bill = mapRow(rs);
                    bill.setItems(billItemDAO.findByBillId(bill.getId()));
                    bill.setExpenses(billExpenseDAO.findByBillId(bill.getId()));
                    return Optional.of(bill);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding bill by bill number: " + billNo, e);
            throw new AppException("Database error finding bill by number", e);
        }

        return Optional.empty();
    }

    @Override
    public List<FarmerBill> search(String query, Long farmerId, String statusFilter,
                                   LocalDate fromDate, LocalDate toDate, String sortBy) {
        List<FarmerBill> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT b.bill_id, b.bill_no, b.farmer_id, b.bill_date, " +
                "       b.gross_total, b.commission_percentage, b.commission_amount, b.expense_total, b.net_payable, " +
                "       b.status, b.notes, b.created_at, b.finalized_at, " +
                "       f.farmer_name, f.mobile, f.village, " +
                "       COALESCE(pa.total_paid, 0.00) AS amount_paid, " +
                "       COALESCE(bi.total_bags, 0) AS total_bags, " +
                "       COALESCE(bi.total_weight, 0.000) AS total_weight " +
                "FROM bills b " +
                "LEFT JOIN farmers f ON b.farmer_id = f.farmer_id " +
                "LEFT JOIN (SELECT bill_id, SUM(allocated_amount) AS total_paid FROM payment_allocations GROUP BY bill_id) pa " +
                "       ON b.bill_id = pa.bill_id " +
                "LEFT JOIN (SELECT bill_id, SUM(bag_count) AS total_bags, SUM(net_weight_kg) AS total_weight FROM bill_items GROUP BY bill_id) bi " +
                "       ON b.bill_id = bi.bill_id " +
                "WHERE 1=1 "
        );

        List<Object> params = new ArrayList<>();

        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append("AND b.status = ? ");
            params.add(statusFilter.toUpperCase().trim());
        }

        if (farmerId != null && farmerId > 0) {
            sql.append("AND b.farmer_id = ? ");
            params.add(farmerId);
        }

        if (fromDate != null) {
            sql.append("AND b.bill_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }

        if (toDate != null) {
            sql.append("AND b.bill_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim() + "%";
            sql.append("AND (b.bill_no LIKE ? OR f.farmer_name LIKE ? OR f.mobile LIKE ? OR f.village LIKE ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        // Sorting
        if ("DATE_ASC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY b.bill_date ASC, b.bill_id ASC");
        } else if ("BILL_NO_DESC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY b.bill_no DESC");
        } else if ("BILL_NO".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY b.bill_no ASC");
        } else if ("AMOUNT_DESC".equalsIgnoreCase(sortBy) || "NET_PAYABLE_DESC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY b.net_payable DESC, b.bill_id DESC");
        } else {
            sql.append("ORDER BY b.bill_date DESC, b.bill_id DESC");
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed searching bills", e);
            throw new AppException("Database error searching bills", e);
        }

        return list;
    }

    @Override
    public boolean existsByBillNo(String billNo, Long excludeBillId) {
        if (billNo == null || billNo.isBlank()) {
            return false;
        }

        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bills WHERE LOWER(TRIM(bill_no)) = LOWER(TRIM(?)) ");
        if (excludeBillId != null) {
            sql.append("AND bill_id != ?");
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            ps.setString(1, billNo.trim());
            if (excludeBillId != null) {
                ps.setLong(2, excludeBillId);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking duplicate bill number: " + billNo, e);
        }

        return false;
    }

    @Override
    public FarmerBill save(Connection conn, FarmerBill bill) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection cannot be null");
        }
        if (bill == null) {
            throw new IllegalArgumentException("Bill cannot be null");
        }

        String sql = "INSERT INTO bills (bill_no, farmer_id, bill_date, gross_total, commission_percentage, commission_amount, expense_total, net_payable, status, notes, finalized_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, bill.getBillNo());
            ps.setLong(2, bill.getFarmerId());
            ps.setDate(3, Date.valueOf(bill.getBillDate()));
            ps.setBigDecimal(4, bill.getGrossTotal());
            ps.setBigDecimal(5, bill.getCommissionPercentage());
            ps.setBigDecimal(6, bill.getCommissionAmount());
            ps.setBigDecimal(7, bill.getExpenseTotal());
            ps.setBigDecimal(8, bill.getNetPayable());
            ps.setString(9, bill.getStatus());
            ps.setString(10, bill.getNotes());
            ps.setTimestamp(11, bill.getFinalizedAt() != null ? Timestamp.valueOf(bill.getFinalizedAt()) : null);

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        bill.setBillId(keys.getLong(1));
                    }
                }
            }
            return bill;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed saving bill: " + bill.getBillNo(), e);
            throw new AppException("Database error saving bill: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(Connection conn, FarmerBill bill) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection cannot be null");
        }
        if (bill == null || bill.getId() == null) {
            throw new IllegalArgumentException("Cannot update bill without ID");
        }

        String sql = "UPDATE bills SET bill_no = ?, farmer_id = ?, bill_date = ?, " +
                     "       gross_total = ?, commission_percentage = ?, commission_amount = ?, expense_total = ?, net_payable = ?, " +
                     "       status = ?, notes = ?, finalized_at = ? " +
                     "WHERE bill_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, bill.getBillNo());
            ps.setLong(2, bill.getFarmerId());
            ps.setDate(3, Date.valueOf(bill.getBillDate()));
            ps.setBigDecimal(4, bill.getGrossTotal());
            ps.setBigDecimal(5, bill.getCommissionPercentage());
            ps.setBigDecimal(6, bill.getCommissionAmount());
            ps.setBigDecimal(7, bill.getExpenseTotal());
            ps.setBigDecimal(8, bill.getNetPayable());
            ps.setString(9, bill.getStatus());
            ps.setString(10, bill.getNotes());
            ps.setTimestamp(11, bill.getFinalizedAt() != null ? Timestamp.valueOf(bill.getFinalizedAt()) : null);
            ps.setLong(12, bill.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed updating bill: " + bill.getId(), e);
            throw new AppException("Database error updating bill: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateStatus(Connection conn, Long billId, String status, LocalDateTime finalizedAt) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection cannot be null");
        }
        if (billId == null) {
            return false;
        }

        String sql = "UPDATE bills SET status = ?, finalized_at = ? WHERE bill_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status != null ? status.toUpperCase() : "DRAFT");
            ps.setTimestamp(2, finalizedAt != null ? Timestamp.valueOf(finalizedAt) : null);
            ps.setLong(3, billId);

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed updating status for bill ID: " + billId, e);
            throw new AppException("Database error updating bill status: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(Connection conn, Long billId) {
        if (conn == null) {
            throw new IllegalArgumentException("Connection cannot be null");
        }
        if (billId == null) {
            return false;
        }

        String sql = "DELETE FROM bills WHERE bill_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, billId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed deleting bill ID: " + billId, e);
            throw new AppException("Database error deleting bill: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean hasAllocatedPayments(Long billId) {
        if (billId == null) {
            return false;
        }

        String sql = "SELECT COUNT(*) FROM payment_allocations WHERE bill_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking allocated payments for bill: " + billId, e);
        }

        return false;
    }

    @Override
    public BigDecimal getAllocatedPaymentAmount(Long billId) {
        if (billId == null) {
            return BigDecimal.ZERO;
        }

        String sql = "SELECT COALESCE(SUM(allocated_amount), 0.00) FROM payment_allocations WHERE bill_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal(1);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error querying allocated payment amount for bill: " + billId, e);
        }

        return BigDecimal.ZERO;
    }

    @Override
    public long getNextSequence(Connection conn, String prefix, String yearMonth) {
        String pattern = prefix + yearMonth + "-%";
        String sql = "SELECT bill_no FROM bills WHERE bill_no LIKE ? ORDER BY bill_id DESC LIMIT 1";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String lastBillNo = rs.getString("bill_no");
                    if (lastBillNo != null) {
                        int dashIndex = lastBillNo.lastIndexOf('-');
                        if (dashIndex != -1 && dashIndex < lastBillNo.length() - 1) {
                            String numPart = lastBillNo.substring(dashIndex + 1);
                            try {
                                return Long.parseLong(numPart) + 1;
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed reading last bill sequence, fallback to timestamp", e);
        }

        return 1L;
    }

    private FarmerBill mapRow(ResultSet rs) throws SQLException {
        FarmerBill bill = new FarmerBill();
        bill.setBillId(rs.getLong("bill_id"));
        bill.setBillNo(rs.getString("bill_no"));
        bill.setFarmerId(rs.getLong("farmer_id"));

        Date d = rs.getDate("bill_date");
        if (d != null) {
            bill.setBillDate(d.toLocalDate());
        }

        bill.setGrossTotal(rs.getBigDecimal("gross_total"));
        try {
            BigDecimal commPct = rs.getBigDecimal("commission_percentage");
            bill.setCommissionPercentage(commPct != null ? commPct : BigDecimal.ZERO);
            BigDecimal commAmt = rs.getBigDecimal("commission_amount");
            bill.setCommissionAmount(commAmt != null ? commAmt : BigDecimal.ZERO);
        } catch (SQLException ignored) {
        }
        bill.setExpenseTotal(rs.getBigDecimal("expense_total"));
        bill.setNetPayable(rs.getBigDecimal("net_payable"));
        bill.setStatus(rs.getString("status"));
        bill.setNotes(rs.getString("notes"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            bill.setCreatedAt(created.toLocalDateTime());
        }

        Timestamp fin = rs.getTimestamp("finalized_at");
        if (fin != null) {
            bill.setFinalizedAt(fin.toLocalDateTime());
        }

        bill.setFarmerName(rs.getString("farmer_name"));
        bill.setFarmerMobile(rs.getString("mobile"));
        bill.setFarmerVillage(rs.getString("village"));
        bill.setAmountPaid(rs.getBigDecimal("amount_paid"));
        try {
            bill.setTotalBagsSummary(rs.getInt("total_bags"));
            bill.setTotalWeightSummary(rs.getBigDecimal("total_weight"));
        } catch (SQLException ignored) {
        }

        return bill;
    }
}

