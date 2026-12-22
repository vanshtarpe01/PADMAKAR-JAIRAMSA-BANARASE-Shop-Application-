package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.CustomerPayment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of CustomerPaymentDAO managing the `customer_receipts` table.
 */
public class CustomerPaymentDAOImpl implements CustomerPaymentDAO {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentDAOImpl.class.getName());

    @Override
    public CustomerPayment save(Connection conn, CustomerPayment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Customer payment cannot be null.");
        }

        // Generate collision-safe unique payment number if not assigned
        if (payment.getPaymentNumber() == null || payment.getPaymentNumber().isBlank() || payment.getPaymentNumber().startsWith("CPAY-NEW")) {
            YearMonth ym = (payment.getPaymentDate() != null) ? YearMonth.from(payment.getPaymentDate()) : YearMonth.now();
            String generatedNumber = generateNextPaymentNumber(conn, "CPAY", ym);
            payment.setPaymentNumber(generatedNumber);
        }

        String sql = "INSERT INTO customer_receipts (receipt_number, customer_id, receipt_date, amount, payment_mode, " +
                     "reference_number, notes, status, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, payment.getPaymentNumber());
            ps.setLong(2, payment.getCustomerId());
            ps.setDate(3, Date.valueOf(payment.getPaymentDate() != null ? payment.getPaymentDate() : LocalDate.now()));
            ps.setBigDecimal(4, payment.getAmount().setScale(2, RoundingMode.HALF_UP));
            ps.setString(5, payment.getPaymentMode() != null ? payment.getPaymentMode().toUpperCase() : "CASH");
            ps.setString(6, payment.getReferenceNumber());
            ps.setString(7, payment.getNotes());
            ps.setString(8, payment.getStatus() != null ? payment.getStatus().toUpperCase() : "ACTIVE");

            Timestamp now = (payment.getCreatedAt() != null)
                    ? Timestamp.valueOf(payment.getCreatedAt())
                    : new Timestamp(System.currentTimeMillis());
            ps.setTimestamp(9, now);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating customer payment failed, no rows affected.");
            }

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    payment.setPaymentId(rs.getLong(1));
                    if (payment.getPaymentNumber() == null || payment.getPaymentNumber().isBlank()) {
                        payment.setPaymentNumber(String.format("CPAY-%05d", payment.getPaymentId()));
                    }
                }
            }

            LOGGER.info("Customer payment recorded successfully: ID " + payment.getPaymentId() +
                    " (" + payment.getPaymentNumber() + ", ₹ " + payment.getAmount() + " via " + payment.getPaymentMode() + ")");
            return payment;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error inserting customer payment record: " + e.getMessage(), e);
            throw new AppException("Failed to insert customer payment record: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<CustomerPayment> findById(Long paymentId) {
        if (paymentId == null) {
            return Optional.empty();
        }

        String sql = "SELECT cr.receipt_id, cr.receipt_number, cr.customer_id, c.customer_name, c.business_name, c.village, c.mobile, " +
                     "       cr.receipt_date, cr.amount, cr.payment_mode, cr.reference_number, cr.notes, " +
                     "       cr.status, cr.reversed_at, cr.reversal_reason, cr.reversed_by, cr.created_at " +
                     "FROM customer_receipts cr " +
                     "JOIN customers c ON cr.customer_id = c.customer_id " +
                     "WHERE cr.receipt_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, paymentId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapPaymentRow(rs));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding customer payment by ID: " + paymentId, e);
            throw new AppException("Failed to find customer payment by ID", e);
        }

        return Optional.empty();
    }

    @Override
    public Optional<CustomerPayment> findByPaymentNumber(String paymentNumber) {
        if (paymentNumber == null || paymentNumber.isBlank()) {
            return Optional.empty();
        }

        String sql = "SELECT cr.receipt_id, cr.receipt_number, cr.customer_id, c.customer_name, c.business_name, c.village, c.mobile, " +
                     "       cr.receipt_date, cr.amount, cr.payment_mode, cr.reference_number, cr.notes, " +
                     "       cr.status, cr.reversed_at, cr.reversal_reason, cr.reversed_by, cr.created_at " +
                     "FROM customer_receipts cr " +
                     "JOIN customers c ON cr.customer_id = c.customer_id " +
                     "WHERE cr.receipt_number = ? OR CAST(cr.receipt_id AS CHAR) = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, paymentNumber.trim());
            ps.setString(2, paymentNumber.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapPaymentRow(rs));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding customer payment by number: " + paymentNumber, e);
            throw new AppException("Failed to find customer payment by number", e);
        }

        return Optional.empty();
    }

    @Override
    public List<CustomerPayment> search(String query, Long customerId, String paymentMode,
                                       String status, LocalDate fromDate, LocalDate toDate, String sortBy) {
        List<CustomerPayment> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder();

        sql.append("SELECT cr.receipt_id, cr.receipt_number, cr.customer_id, c.customer_name, c.business_name, c.village, c.mobile, ")
           .append("       cr.receipt_date, cr.amount, cr.payment_mode, cr.reference_number, cr.notes, ")
           .append("       cr.status, cr.reversed_at, cr.reversal_reason, cr.reversed_by, cr.created_at, ")
           .append("       COALESCE(cpa.total_allocated, 0) AS total_allocated ")
           .append("FROM customer_receipts cr ")
           .append("JOIN customers c ON cr.customer_id = c.customer_id ")
           .append("LEFT JOIN (")
           .append("    SELECT receipt_id, SUM(allocated_amount) AS total_allocated ")
           .append("    FROM customer_payment_allocations GROUP BY receipt_id")
           .append(") cpa ON cr.receipt_id = cpa.receipt_id ")
           .append("WHERE 1=1 ");

        List<Object> params = new ArrayList<>();

        if (query != null && !query.isBlank()) {
            sql.append("AND (LOWER(c.customer_name) LIKE ? OR LOWER(COALESCE(c.business_name, '')) LIKE ? ")
               .append("     OR LOWER(COALESCE(c.village, '')) LIKE ? OR LOWER(COALESCE(cr.receipt_number, '')) LIKE ? ")
               .append("     OR LOWER(COALESCE(cr.reference_number, '')) LIKE ? OR CAST(cr.receipt_id AS CHAR) LIKE ?) ");
            String q = "%" + query.trim().toLowerCase() + "%";
            params.add(q);
            params.add(q);
            params.add(q);
            params.add(q);
            params.add(q);
            params.add(q);
        }

        if (customerId != null && customerId > 0) {
            sql.append("AND cr.customer_id = ? ");
            params.add(customerId);
        }

        if (paymentMode != null && !paymentMode.isBlank() && !"ALL".equalsIgnoreCase(paymentMode)) {
            sql.append("AND cr.payment_mode = ? ");
            params.add(paymentMode.trim().toUpperCase());
        }

        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append("AND cr.status = ? ");
            params.add(status.trim().toUpperCase());
        }

        if (fromDate != null) {
            sql.append("AND cr.receipt_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }

        if (toDate != null) {
            sql.append("AND cr.receipt_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        // Sorting
        if ("DATE_ASC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY cr.receipt_date ASC, cr.receipt_id ASC ");
        } else if ("AMOUNT_DESC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY cr.amount DESC, cr.receipt_date DESC ");
        } else if ("PAYMENT_NO_DESC".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY cr.receipt_id DESC ");
        } else {
            // Default DATE_DESC
            sql.append("ORDER BY cr.receipt_date DESC, cr.receipt_id DESC ");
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
            LOGGER.log(Level.SEVERE, "Error searching customer payments: " + e.getMessage(), e);
            throw new AppException("Failed to search customer payments", e);
        }

        return list;
    }

    @Override
    public boolean reversePayment(Connection conn, Long paymentId, Long userId, String reason) {
        if (paymentId == null) return false;

        String sql = "UPDATE customer_receipts SET status = 'REVERSED', reversed_at = CURRENT_TIMESTAMP, " +
                     "reversal_reason = ?, reversed_by = ? " +
                     "WHERE receipt_id = ? AND status = 'ACTIVE'";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, reason != null ? reason.trim() : "Payment reversed");
            if (userId != null) {
                ps.setLong(2, userId);
            } else {
                ps.setNull(2, Types.BIGINT);
            }
            ps.setLong(3, paymentId);

            int updated = ps.executeUpdate();
            LOGGER.info("Customer payment reversed: ID " + paymentId + " (affected rows: " + updated + ")");
            return updated > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error reversing customer payment ID: " + paymentId, e);
            throw new AppException("Failed to reverse customer payment: " + e.getMessage(), e);
        }
    }

    @Override
    public String generateNextPaymentNumber(Connection conn, String prefix, YearMonth yearMonth) {
        String basePrefix = (prefix != null && !prefix.isBlank()) ? prefix.trim().toUpperCase() : "CPAY";
        YearMonth ym = (yearMonth != null) ? yearMonth : YearMonth.now();
        String periodPrefix = String.format("%s-%d%02d-", basePrefix, ym.getYear(), ym.getMonthValue());

        String sql = "SELECT receipt_number FROM customer_receipts " +
                     "WHERE receipt_number LIKE ? " +
                     "ORDER BY receipt_number DESC LIMIT 1 FOR UPDATE";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodPrefix + "%");

            try (ResultSet rs = ps.executeQuery()) {
                int nextSeq = 1;
                if (rs.next()) {
                    String lastNo = rs.getString("receipt_number");
                    if (lastNo != null && lastNo.startsWith(periodPrefix)) {
                        String seqPart = lastNo.substring(periodPrefix.length());
                        try {
                            nextSeq = Integer.parseInt(seqPart) + 1;
                        } catch (NumberFormatException ignored) {
                            nextSeq = 1;
                        }
                    }
                }
                return String.format("%s%04d", periodPrefix, nextSeq);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error generating next payment number, using timestamp fallback: " + e.getMessage());
            return String.format("%s%04d", periodPrefix, System.currentTimeMillis() % 10000);
        }
    }

    @Override
    public BigDecimal getTotalPaymentsAmount() {
        String sql = "SELECT COALESCE(SUM(amount), 0.00) FROM customer_receipts WHERE status = 'ACTIVE'";
        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getTodayPaymentsAmount() {
        String sql = "SELECT COALESCE(SUM(amount), 0.00) FROM customer_receipts WHERE status = 'ACTIVE' AND receipt_date = CURRENT_DATE()";
        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT COALESCE(SUM(amount), 0.00) FROM customer_receipts WHERE status = 'ACTIVE' AND receipt_date BETWEEN ? AND ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(fromDate != null ? fromDate : LocalDate.of(2000, 1, 1)));
            ps.setDate(2, Date.valueOf(toDate != null ? toDate : LocalDate.now()));

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal val = rs.getBigDecimal(1);
                    return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error querying period customer payments amount: " + e.getMessage(), e);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getTotalActivePaymentsForCustomer(Long customerId) {
        if (customerId == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String sql = "SELECT COALESCE(SUM(amount), 0.00) FROM customer_receipts WHERE status = 'ACTIVE' AND customer_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal val = rs.getBigDecimal(1);
                    return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error querying customer active payments: " + e.getMessage(), e);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public List<CustomerPayment> getRecentPayments(int limit) {
        return search(null, null, null, "ACTIVE", null, null, "DATE_DESC");
    }

    @Override
    public boolean hasPaymentsForCustomer(Long customerId) {
        if (customerId == null) return false;
        String sql = "SELECT 1 FROM customer_receipts WHERE customer_id = ? LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error checking payments for customer ID: " + customerId, e);
            return false;
        }
    }

    private BigDecimal querySingleBigDecimal(String sql) {
        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            if (rs.next()) {
                BigDecimal val = rs.getBigDecimal(1);
                return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error executing aggregate query: " + sql, e);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private CustomerPayment mapPaymentRow(ResultSet rs) throws SQLException {
        CustomerPayment payment = new CustomerPayment();
        payment.setPaymentId(rs.getLong("receipt_id"));

        String receiptNum = null;
        try {
            receiptNum = rs.getString("receipt_number");
        } catch (SQLException ignored) {}
        if (receiptNum == null || receiptNum.isBlank()) {
            receiptNum = String.format("CPAY-%05d", payment.getPaymentId());
        }
        payment.setPaymentNumber(receiptNum);

        payment.setCustomerId(rs.getLong("customer_id"));

        try {
            payment.setCustomerName(rs.getString("customer_name"));
            payment.setCustomerBusiness(rs.getString("business_name"));
            payment.setCustomerVillage(rs.getString("village"));
            payment.setCustomerMobile(rs.getString("mobile"));
        } catch (SQLException ignored) {}

        Date paymentDate = rs.getDate("receipt_date");
        payment.setPaymentDate(paymentDate != null ? paymentDate.toLocalDate() : LocalDate.now());
        payment.setAmount(rs.getBigDecimal("amount"));
        payment.setPaymentMode(rs.getString("payment_mode"));
        payment.setReferenceNumber(rs.getString("reference_number"));
        payment.setNotes(rs.getString("notes"));

        try {
            String status = rs.getString("status");
            payment.setStatus(status != null ? status : "ACTIVE");
        } catch (SQLException ignored) {
            payment.setStatus("ACTIVE");
        }

        try {
            Timestamp revAt = rs.getTimestamp("reversed_at");
            if (revAt != null) payment.setReversedAt(revAt.toLocalDateTime());
            payment.setReversalReason(rs.getString("reversal_reason"));
            long revBy = rs.getLong("reversed_by");
            if (!rs.wasNull()) payment.setReversedBy(revBy);
        } catch (SQLException ignored) {}

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            payment.setCreatedAt(createdAt.toLocalDateTime());
        }

        try {
            BigDecimal totalAlloc = rs.getBigDecimal("total_allocated");
            if (totalAlloc != null) {
                payment.setTotalAllocatedSummary(totalAlloc);
            }
        } catch (SQLException ignored) {}

        return payment;
    }
}

