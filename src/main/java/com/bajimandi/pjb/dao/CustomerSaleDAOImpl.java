package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.model.CustomerSale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC Implementation of `CustomerSaleDAO` accessing `customer_sales` in `bajimandi_db`.
 */
public class CustomerSaleDAOImpl implements CustomerSaleDAO {

    private static final Logger LOGGER = Logger.getLogger(CustomerSaleDAOImpl.class.getName());
    private static final DateTimeFormatter INVOICE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    @Override
    public Optional<CustomerSale> findById(Long saleId) {
        if (saleId == null) return Optional.empty();

        String sql = """
            SELECT cs.sale_id, cs.invoice_no, cs.customer_id, cs.sale_date, cs.due_date,
                   cs.gross_total, cs.discount_amount, cs.net_total, cs.status, cs.notes,
                   cs.created_at, cs.finalized_at,
                   c.customer_name, c.mobile, c.business_name, c.village,
                   c.credit_limit, c.opening_balance,
                   COALESCE(alloc.total_allocated, 0.00) AS total_allocated
            FROM customer_sales cs
            LEFT JOIN customers c ON cs.customer_id = c.customer_id
            LEFT JOIN (
                SELECT cpa.sale_id, SUM(cpa.allocated_amount) AS total_allocated
                FROM customer_payment_allocations cpa
                JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id
                WHERE cr.status = 'ACTIVE'
                GROUP BY cpa.sale_id
            ) alloc ON cs.sale_id = alloc.sale_id
            WHERE cs.sale_id = ?
            GROUP BY cs.sale_id
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToSale(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding customer sale by ID: " + saleId, e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<CustomerSale> findByIdForUpdate(Connection conn, Long saleId) throws SQLException {
        if (saleId == null) return Optional.empty();

        String sql = """
            SELECT cs.sale_id, cs.invoice_no, cs.customer_id, cs.sale_date, cs.due_date,
                   cs.gross_total, cs.discount_amount, cs.net_total, cs.status, cs.notes,
                   cs.created_at, cs.finalized_at,
                   c.customer_name, c.mobile, c.business_name, c.village,
                   c.credit_limit, c.opening_balance,
                   COALESCE(alloc.total_allocated, 0.00) AS total_allocated
            FROM customer_sales cs
            LEFT JOIN customers c ON cs.customer_id = c.customer_id
            LEFT JOIN (
                SELECT cpa.sale_id, SUM(cpa.allocated_amount) AS total_allocated
                FROM customer_payment_allocations cpa
                JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id
                WHERE cr.status = 'ACTIVE'
                GROUP BY cpa.sale_id
            ) alloc ON cs.sale_id = alloc.sale_id
            WHERE cs.sale_id = ?
            GROUP BY cs.sale_id
            FOR UPDATE
        """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToSale(rs));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<CustomerSale> findByInvoiceNo(String invoiceNo) {
        if (invoiceNo == null || invoiceNo.isBlank()) return Optional.empty();

        String sql = """
            SELECT cs.sale_id, cs.invoice_no, cs.customer_id, cs.sale_date, cs.due_date,
                   cs.gross_total, cs.discount_amount, cs.net_total, cs.status, cs.notes,
                   cs.created_at, cs.finalized_at,
                   c.customer_name, c.mobile, c.business_name, c.village,
                   c.credit_limit, c.opening_balance,
                   COALESCE(alloc.total_allocated, 0.00) AS total_allocated
            FROM customer_sales cs
            LEFT JOIN customers c ON cs.customer_id = c.customer_id
            LEFT JOIN (
                SELECT cpa.sale_id, SUM(cpa.allocated_amount) AS total_allocated
                FROM customer_payment_allocations cpa
                JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id
                WHERE cr.status = 'ACTIVE'
                GROUP BY cpa.sale_id
            ) alloc ON cs.sale_id = alloc.sale_id
            WHERE cs.invoice_no = ?
            GROUP BY cs.sale_id
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, invoiceNo.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToSale(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding customer sale by invoice number: " + invoiceNo, e);
        }
        return Optional.empty();
    }

    @Override
    public String generateNextInvoiceNo(Connection conn) throws SQLException {
        String yearMonth = LocalDate.now().format(INVOICE_DATE_FORMAT);
        String prefix = "INV-" + yearMonth + "-";

        String sql = "SELECT invoice_no FROM customer_sales WHERE invoice_no LIKE ? ORDER BY invoice_no DESC LIMIT 1 FOR UPDATE";

        boolean closeConn = false;
        Connection activeConn = conn;
        if (activeConn == null) {
            activeConn = DatabaseConfig.getConnection();
            closeConn = true;
        }

        try {
            try (PreparedStatement ps = activeConn.prepareStatement(sql)) {
                ps.setString(1, prefix + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String lastInvoice = rs.getString("invoice_no");
                        String suffix = lastInvoice.substring(prefix.length());
                        try {
                            int nextSeq = Integer.parseInt(suffix) + 1;
                            return String.format("%s%04d", prefix, nextSeq);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
            return prefix + "0001";
        } finally {
            if (closeConn && activeConn != null) {
                activeConn.close();
            }
        }
    }

    @Override
    public CustomerSale save(Connection conn, CustomerSale sale) throws SQLException {
        String sql = """
            INSERT INTO customer_sales (invoice_no, customer_id, sale_date, due_date,
                                        gross_total, discount_amount, net_total, status, notes,
                                        created_at, finalized_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, sale.getInvoiceNo());
            ps.setLong(2, sale.getCustomerId());
            ps.setDate(3, Date.valueOf(sale.getSaleDate()));
            if (sale.getDueDate() != null) {
                ps.setDate(4, Date.valueOf(sale.getDueDate()));
            } else {
                ps.setNull(4, Types.DATE);
            }
            ps.setBigDecimal(5, sale.getGrossTotal());
            ps.setBigDecimal(6, sale.getDiscountAmount());
            ps.setBigDecimal(7, sale.getNetTotal());
            ps.setString(8, sale.getStatus());
            ps.setString(9, sale.getNotes());
            ps.setTimestamp(10, sale.getCreatedAt() != null ? Timestamp.valueOf(sale.getCreatedAt()) : Timestamp.valueOf(LocalDateTime.now()));
            if (sale.getFinalizedAt() != null) {
                ps.setTimestamp(11, Timestamp.valueOf(sale.getFinalizedAt()));
            } else {
                ps.setNull(11, Types.TIMESTAMP);
            }

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating customer sale failed, no rows affected.");
            }

            try (ResultSet generatedKeys = ps.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    sale.setSaleId(generatedKeys.getLong(1));
                } else {
                    throw new SQLException("Creating customer sale failed, no ID obtained.");
                }
            }
        }
        return sale;
    }

    @Override
    public boolean update(Connection conn, CustomerSale sale) throws SQLException {
        if (sale == null || sale.getSaleId() == null) return false;

        String sql = """
            UPDATE customer_sales
            SET customer_id = ?, sale_date = ?, due_date = ?,
                gross_total = ?, discount_amount = ?, net_total = ?, notes = ?
            WHERE sale_id = ? AND status = 'DRAFT'
        """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sale.getCustomerId());
            ps.setDate(2, Date.valueOf(sale.getSaleDate()));
            if (sale.getDueDate() != null) {
                ps.setDate(3, Date.valueOf(sale.getDueDate()));
            } else {
                ps.setNull(3, Types.DATE);
            }
            ps.setBigDecimal(4, sale.getGrossTotal());
            ps.setBigDecimal(5, sale.getDiscountAmount());
            ps.setBigDecimal(6, sale.getNetTotal());
            ps.setString(7, sale.getNotes());
            ps.setLong(8, sale.getSaleId());

            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateStatus(Connection conn, Long saleId, String status, LocalDateTime finalizedAt) throws SQLException {
        if (saleId == null || status == null) return false;

        String sql = """
            UPDATE customer_sales
            SET status = ?, finalized_at = ?
            WHERE sale_id = ?
        """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.toUpperCase());
            if (finalizedAt != null) {
                ps.setTimestamp(2, Timestamp.valueOf(finalizedAt));
            } else {
                ps.setNull(2, Types.TIMESTAMP);
            }
            ps.setLong(3, saleId);

            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateNotes(Connection conn, Long saleId, String notes) throws SQLException {
        if (saleId == null) return false;

        String sql = "UPDATE customer_sales SET notes = ? WHERE sale_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, notes);
            ps.setLong(2, saleId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteDraft(Connection conn, Long saleId) throws SQLException {
        if (saleId == null) return false;

        String sql = "DELETE FROM customer_sales WHERE sale_id = ? AND status = 'DRAFT'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, saleId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public List<CustomerSale> search(String query, Long customerId, String statusFilter,
                                     LocalDate fromDate, LocalDate toDate, String sortBy,
                                     int offset, int limit) {
        List<CustomerSale> sales = new ArrayList<>();

        StringBuilder sql = new StringBuilder("""
            SELECT cs.sale_id, cs.invoice_no, cs.customer_id, cs.sale_date, cs.due_date,
                   cs.gross_total, cs.discount_amount, cs.net_total, cs.status, cs.notes,
                   cs.created_at, cs.finalized_at,
                   c.customer_name, c.mobile, c.business_name, c.village,
                   c.credit_limit, c.opening_balance,
                   COALESCE(alloc.total_allocated, 0.00) AS total_allocated
            FROM customer_sales cs
            LEFT JOIN customers c ON cs.customer_id = c.customer_id
            LEFT JOIN (
                SELECT cpa.sale_id, SUM(cpa.allocated_amount) AS total_allocated
                FROM customer_payment_allocations cpa
                JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id
                WHERE cr.status = 'ACTIVE'
                GROUP BY cpa.sale_id
            ) alloc ON cs.sale_id = alloc.sale_id
            WHERE 1=1
        """);

        List<Object> params = new ArrayList<>();

        if (query != null && !query.trim().isEmpty()) {
            String q = "%" + query.trim() + "%";
            sql.append(" AND (cs.invoice_no LIKE ? OR c.customer_name LIKE ? OR c.business_name LIKE ? OR c.mobile LIKE ?)");
            params.add(q);
            params.add(q);
            params.add(q);
            params.add(q);
        }

        if (customerId != null) {
            sql.append(" AND cs.customer_id = ?");
            params.add(customerId);
        }

        if (statusFilter != null && !statusFilter.equalsIgnoreCase("ALL")) {
            sql.append(" AND cs.status = ?");
            params.add(statusFilter.toUpperCase());
        }

        if (fromDate != null) {
            sql.append(" AND cs.sale_date >= ?");
            params.add(Date.valueOf(fromDate));
        }

        if (toDate != null) {
            sql.append(" AND cs.sale_date <= ?");
            params.add(Date.valueOf(toDate));
        }

        sql.append(" GROUP BY cs.sale_id");

        // Sort clause
        if ("DATE_ASC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY cs.sale_date ASC, cs.sale_id ASC");
        } else if ("TOTAL_DESC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY cs.net_total DESC");
        } else if ("TOTAL_ASC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY cs.net_total ASC");
        } else if ("INVOICE_ASC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY cs.invoice_no ASC");
        } else {
            sql.append(" ORDER BY cs.sale_date DESC, cs.sale_id DESC");
        }

        sql.append(" LIMIT ? OFFSET ?");
        params.add(Math.max(1, limit));
        params.add(Math.max(0, offset));

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sales.add(mapRowToSale(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed searching customer sales", e);
        }
        return sales;
    }

    @Override
    public int countFiltered(String query, Long customerId, String statusFilter,
                             LocalDate fromDate, LocalDate toDate) {
        StringBuilder sql = new StringBuilder("""
            SELECT COUNT(DISTINCT cs.sale_id) AS total_count
            FROM customer_sales cs
            LEFT JOIN customers c ON cs.customer_id = c.customer_id
            WHERE 1=1
        """);

        List<Object> params = new ArrayList<>();

        if (query != null && !query.trim().isEmpty()) {
            String q = "%" + query.trim() + "%";
            sql.append(" AND (cs.invoice_no LIKE ? OR c.customer_name LIKE ? OR c.business_name LIKE ? OR c.mobile LIKE ?)");
            params.add(q);
            params.add(q);
            params.add(q);
            params.add(q);
        }

        if (customerId != null) {
            sql.append(" AND cs.customer_id = ?");
            params.add(customerId);
        }

        if (statusFilter != null && !statusFilter.equalsIgnoreCase("ALL")) {
            sql.append(" AND cs.status = ?");
            params.add(statusFilter.toUpperCase());
        }

        if (fromDate != null) {
            sql.append(" AND cs.sale_date >= ?");
            params.add(Date.valueOf(fromDate));
        }

        if (toDate != null) {
            sql.append(" AND cs.sale_date <= ?");
            params.add(Date.valueOf(toDate));
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("total_count");
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed counting filtered customer sales", e);
        }
        return 0;
    }

    @Override
    public BigDecimal getTotalAllocatedReceipts(Long saleId) {
        if (saleId == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        String sql = """
            SELECT COALESCE(SUM(cpa.allocated_amount), 0.00)
            FROM customer_payment_allocations cpa
            JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id
            WHERE cpa.sale_id = ? AND cr.status = 'ACTIVE'
        """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal sum = rs.getBigDecimal(1);
                    return sum != null ? sum.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed checking total allocated receipts for sale ID: " + saleId, e);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean hasPaymentAllocations(Long saleId) {
        if (saleId == null) return false;

        String sql = """
            SELECT 1 FROM customer_payment_allocations cpa
            JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id
            WHERE cpa.sale_id = ? AND cr.status = 'ACTIVE' LIMIT 1
        """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed checking payment allocations for sale ID: " + saleId, e);
        }
        return false;
    }

    @Override
    public BigDecimal getTodayFinalizedSalesTotal() {
        String sql = "SELECT COALESCE(SUM(net_total), 0.00) FROM customer_sales WHERE sale_date = CURDATE() AND status = 'FINALIZED'";
        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            if (rs.next()) {
                BigDecimal sum = rs.getBigDecimal(1);
                return sum != null ? sum.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed getting today's finalized customer sales total", e);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public int getTodayFinalizedSalesCount() {
        String sql = "SELECT COUNT(*) FROM customer_sales WHERE sale_date = CURDATE() AND status = 'FINALIZED'";
        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed getting today's finalized customer sales count", e);
        }
        return 0;
    }

    @Override
    public int getDraftSalesCount() {
        String sql = "SELECT COUNT(*) FROM customer_sales WHERE status = 'DRAFT'";
        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {

            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed getting draft customer sales count", e);
        }
        return 0;
    }

    private CustomerSale mapRowToSale(ResultSet rs) throws SQLException {
        CustomerSale sale = new CustomerSale();
        sale.setSaleId(rs.getLong("sale_id"));
        sale.setInvoiceNo(rs.getString("invoice_no"));
        sale.setCustomerId(rs.getLong("customer_id"));
        sale.setSaleDate(rs.getDate("sale_date").toLocalDate());

        Date dueDate = rs.getDate("due_date");
        if (dueDate != null) {
            sale.setDueDate(dueDate.toLocalDate());
        }

        sale.setGrossTotal(rs.getBigDecimal("gross_total"));
        sale.setDiscountAmount(rs.getBigDecimal("discount_amount"));
        sale.setNetTotal(rs.getBigDecimal("net_total"));
        sale.setStatus(rs.getString("status"));
        sale.setNotes(rs.getString("notes"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            sale.setCreatedAt(createdAt.toLocalDateTime());
        }

        Timestamp finalizedAt = rs.getTimestamp("finalized_at");
        if (finalizedAt != null) {
            sale.setFinalizedAt(finalizedAt.toLocalDateTime());
        }

        sale.setCustomerName(rs.getString("customer_name"));
        sale.setCustomerMobile(rs.getString("mobile"));
        sale.setCustomerBusinessName(rs.getString("business_name"));
        sale.setCustomerVillage(rs.getString("village"));
        sale.setCustomerCreditLimit(rs.getBigDecimal("credit_limit"));
        sale.setCustomerCode(String.format("C%04d", sale.getCustomerId()));

        BigDecimal allocated = rs.getBigDecimal("total_allocated");
        sale.setAmountReceived(allocated != null ? allocated : BigDecimal.ZERO);
        sale.computeDynamicPaymentStatus();

        return sale;
    }
}

