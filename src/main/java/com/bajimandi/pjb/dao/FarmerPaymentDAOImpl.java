package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.FarmerPayment;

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
 * JDBC implementation of FarmerPaymentDAO.
 */
public class FarmerPaymentDAOImpl implements FarmerPaymentDAO {

    private static final Logger LOGGER = Logger.getLogger(FarmerPaymentDAOImpl.class.getName());

    @Override
    public FarmerPayment save(Connection conn, FarmerPayment payment) {
        if (conn == null || payment == null) {
            throw new IllegalArgumentException("Connection and payment cannot be null");
        }

        String sql = "INSERT INTO payments (farmer_id, payment_date, amount, payment_mode, reference_number, notes, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, payment.getFarmerId());
            ps.setDate(2, Date.valueOf(payment.getPaymentDate() != null ? payment.getPaymentDate() : LocalDate.now()));
            ps.setBigDecimal(3, payment.getAmount().setScale(2, RoundingMode.HALF_UP));
            ps.setString(4, payment.getPaymentMode() != null ? payment.getPaymentMode().toUpperCase() : "CASH");
            ps.setString(5, payment.getReferenceNumber());
            ps.setString(6, payment.getNotes());

            Timestamp now = (payment.getCreatedAt() != null)
                    ? Timestamp.valueOf(payment.getCreatedAt())
                    : new Timestamp(System.currentTimeMillis());
            ps.setTimestamp(7, now);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating farmer payment failed, no rows affected.");
            }

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    payment.setPaymentId(rs.getLong(1));
                    payment.setPaymentNumber(String.format("PAY-%05d", payment.getPaymentId()));
                }
            }

            LOGGER.info("Farmer payment recorded successfully: ID " + payment.getPaymentId() +
                    " (₹ " + payment.getAmount() + " via " + payment.getPaymentMode() + ")");
            return payment;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error inserting payment record: " + e.getMessage(), e);
            throw new AppException("Failed to insert farmer payment record: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<FarmerPayment> findById(Long paymentId) {
        if (paymentId == null) {
            return Optional.empty();
        }

        String sql = "SELECT p.payment_id, p.farmer_id, f.farmer_name, f.village, f.mobile, " +
                     "       p.payment_date, p.amount, p.payment_mode, p.reference_number, p.notes, p.created_at " +
                     "FROM payments p " +
                     "JOIN farmers f ON p.farmer_id = f.farmer_id " +
                     "WHERE p.payment_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, paymentId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapPaymentRow(rs));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error retrieving payment by ID: " + paymentId, e);
            throw new AppException("Failed to retrieve payment record", e);
        }

        return Optional.empty();
    }

    @Override
    public List<FarmerPayment> search(String query, Long farmerId, String paymentMode,
                                      LocalDate fromDate, LocalDate toDate, String sortBy) {
        List<FarmerPayment> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder();

        sql.append("SELECT p.payment_id, p.farmer_id, f.farmer_name, f.village, f.mobile, ")
           .append("       p.payment_date, p.amount, p.payment_mode, p.reference_number, p.notes, p.created_at, ")
           .append("       COALESCE(pa.total_allocated, 0) AS total_allocated ")
           .append("FROM payments p ")
           .append("JOIN farmers f ON p.farmer_id = f.farmer_id ")
           .append("LEFT JOIN (")
           .append("    SELECT payment_id, SUM(allocated_amount) AS total_allocated ")
           .append("    FROM payment_allocations GROUP BY payment_id")
           .append(") pa ON p.payment_id = pa.payment_id ")
           .append("WHERE 1=1 ");

        List<Object> params = new ArrayList<>();

        if (query != null && !query.isBlank()) {
            sql.append("AND (LOWER(f.farmer_name) LIKE ? OR LOWER(COALESCE(f.village, '')) LIKE ? ")
               .append("     OR LOWER(COALESCE(p.reference_number, '')) LIKE ? ")
               .append("     OR CAST(p.payment_id AS CHAR) LIKE ?) ");
            String q = "%" + query.trim().toLowerCase() + "%";
            params.add(q);
            params.add(q);
            params.add(q);
            params.add(q);
        }

        if (farmerId != null && farmerId > 0) {
            sql.append("AND p.farmer_id = ? ");
            params.add(farmerId);
        }

        if (paymentMode != null && !paymentMode.isBlank() && !"ALL".equalsIgnoreCase(paymentMode)) {
            sql.append("AND p.payment_mode = ? ");
            params.add(paymentMode.trim().toUpperCase());
        }

        if (fromDate != null) {
            sql.append("AND p.payment_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }

        if (toDate != null) {
            sql.append("AND p.payment_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        // Sorting
        if ("DATE_ASC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY p.payment_date ASC, p.payment_id ASC ");
        } else if ("AMOUNT_DESC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY p.amount DESC, p.payment_date DESC ");
        } else if ("AMOUNT_ASC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY p.amount ASC, p.payment_date DESC ");
        } else if ("PAYMENT_NO_ASC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY p.payment_id ASC ");
        } else if ("PAYMENT_NO_DESC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY p.payment_id DESC ");
        } else {
            // Default DATE_DESC
            sql.append("ORDER BY p.payment_date DESC, p.payment_id DESC ");
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPaymentRow(rs));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error searching farmer payments: " + e.getMessage(), e);
            throw new AppException("Failed searching farmer payments", e);
        }

        return list;
    }

    @Override
    public BigDecimal getTotalPaymentsAmount() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM payments";
        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getTodayPaymentsAmount() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payment_date = CURRENT_DATE";
        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payment_date BETWEEN ? AND ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(fromDate != null ? fromDate : LocalDate.now()));
            ps.setDate(2, Date.valueOf(toDate != null ? toDate : LocalDate.now()));

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal result = rs.getBigDecimal(1);
                    return result != null ? result : BigDecimal.ZERO;
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error querying period payments: " + e.getMessage(), e);
        }
        return BigDecimal.ZERO;
    }

    @Override
    public boolean hasPaymentsForFarmer(Long farmerId) {
        if (farmerId == null) return false;
        String sql = "SELECT 1 FROM payments WHERE farmer_id = ? LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, farmerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error checking payments for farmer: " + farmerId, e);
        }
        return false;
    }

    private BigDecimal querySingleBigDecimal(String sql) {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                BigDecimal result = rs.getBigDecimal(1);
                return result != null ? result : BigDecimal.ZERO;
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error querying single BigDecimal: " + e.getMessage(), e);
        }
        return BigDecimal.ZERO;
    }

    private FarmerPayment mapPaymentRow(ResultSet rs) throws SQLException {
        FarmerPayment p = new FarmerPayment();
        p.setPaymentId(rs.getLong("payment_id"));
        p.setPaymentNumber(String.format("PAY-%05d", p.getPaymentId()));
        p.setFarmerId(rs.getLong("farmer_id"));
        p.setFarmerName(rs.getString("farmer_name"));
        p.setFarmerVillage(rs.getString("village"));
        p.setFarmerMobile(rs.getString("mobile"));

        Date pDate = rs.getDate("payment_date");
        if (pDate != null) {
            p.setPaymentDate(pDate.toLocalDate());
        }

        p.setAmount(rs.getBigDecimal("amount"));
        p.setPaymentMode(rs.getString("payment_mode"));
        p.setReferenceNumber(rs.getString("reference_number"));
        p.setNotes(rs.getString("notes"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            p.setCreatedAt(created.toLocalDateTime());
        }

        try {
            BigDecimal totalAlloc = rs.getBigDecimal("total_allocated");
            if (totalAlloc != null) {
                p.setTotalAllocatedSummary(totalAlloc);
            }
        } catch (SQLException ignored) {}

        return p;
    }
}

