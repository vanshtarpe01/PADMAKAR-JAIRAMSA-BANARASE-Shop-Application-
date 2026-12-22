package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerActivityItem;
import com.bajimandi.pjb.model.CustomerFinancialSummary;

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
 * JDBC implementation of CustomerDao for the `customers` table in `bajimandi_db`.
 */
public class CustomerDaoImpl implements CustomerDao {

    private static final Logger LOGGER = Logger.getLogger(CustomerDaoImpl.class.getName());

    private static final String BASE_SELECT_WITH_TOTALS =
            "SELECT c.customer_id, c.customer_name, c.mobile, c.business_name, c.address, c.village, " +
            "       c.credit_limit, c.opening_balance, c.opening_balance_date, c.status, c.created_at, " +
            "       COALESCE(s.total_sales, 0.00) AS total_sales, " +
            "       COALESCE(s.sales_count, 0) AS sales_count, " +
            "       COALESCE(r.total_receipts, 0.00) AS total_receipts, " +
            "       COALESCE(r.allocated_receipts, 0.00) AS allocated_receipts " +
            "FROM customers c " +
            "LEFT JOIN ( " +
            "    SELECT customer_id, SUM(net_total) AS total_sales, COUNT(*) AS sales_count " +
            "    FROM customer_sales WHERE status = 'FINALIZED' GROUP BY customer_id " +
            ") s ON c.customer_id = s.customer_id " +
            "LEFT JOIN ( " +
            "    SELECT cr.customer_id, " +
            "           SUM(cr.amount) AS total_receipts, " +
            "           COALESCE(SUM(cpa.allocated_amount), 0.00) AS allocated_receipts " +
            "    FROM customer_receipts cr " +
            "    LEFT JOIN customer_payment_allocations cpa ON cr.receipt_id = cpa.receipt_id " +
            "    WHERE cr.status = 'ACTIVE' " +
            "    GROUP BY cr.customer_id " +
            ") r ON c.customer_id = r.customer_id ";

    @Override
    public Optional<Customer> findById(Long id) {
        if (id == null) return Optional.empty();

        String sql = BASE_SELECT_WITH_TOTALS + "WHERE c.customer_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapCustomerRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding customer by ID: " + id, e);
            throw new AppException("Database error finding customer by ID", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<Customer> findByCode(String customerCode) {
        if (customerCode == null || customerCode.isBlank()) {
            return Optional.empty();
        }

        Long parsedId = null;
        String clean = customerCode.trim().toUpperCase();
        if (clean.startsWith("C")) {
            try {
                parsedId = Long.parseLong(clean.substring(1));
            } catch (NumberFormatException ignored) {
            }
        } else {
            try {
                parsedId = Long.parseLong(clean);
            } catch (NumberFormatException ignored) {
            }
        }

        if (parsedId != null) {
            return findById(parsedId);
        }

        String sql = BASE_SELECT_WITH_TOTALS + "WHERE LOWER(TRIM(c.customer_name)) = LOWER(TRIM(?))";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, customerCode.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapCustomerRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding customer by code: " + customerCode, e);
            throw new AppException("Database error finding customer by code", e);
        }
        return Optional.empty();
    }

    @Override
    public List<Customer> findAll() {
        return search(null, "ALL", "ALL", "NAME_ASC", 0, 5000);
    }

    @Override
    public List<Customer> findAllActive() {
        return search(null, "ACTIVE", "ALL", "NAME_ASC", 0, 5000);
    }

    @Override
    public List<Customer> search(String query) {
        return search(query, "ACTIVE", "ALL", "NAME_ASC", 0, 1000);
    }

    @Override
    public List<Customer> search(String query, String statusFilter, String balanceFilter,
                                 String sortBy, int offset, int limit) {
        List<Customer> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(BASE_SELECT_WITH_TOTALS);
        List<Object> params = new ArrayList<>();

        buildWhereClause(sql, params, query, statusFilter, balanceFilter);
        appendOrderBy(sql, sortBy);

        sql.append(" LIMIT ? OFFSET ?");
        params.add(limit > 0 ? limit : 50);
        params.add(Math.max(0, offset));

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapCustomerRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error searching customers: " + query, e);
            throw new AppException("Database error searching customers", e);
        }

        return list;
    }

    @Override
    public int countFiltered(String query, String statusFilter, String balanceFilter) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM customers c ");
        sql.append("LEFT JOIN ( ")
           .append("    SELECT customer_id, SUM(net_total) AS total_sales FROM customer_sales WHERE status = 'FINALIZED' GROUP BY customer_id ")
           .append(") s ON c.customer_id = s.customer_id ")
           .append("LEFT JOIN ( ")
           .append("    SELECT cr.customer_id, SUM(cr.amount) AS total_receipts, COALESCE(SUM(cpa.allocated_amount), 0.00) AS allocated_receipts ")
           .append("    FROM customer_receipts cr ")
           .append("    LEFT JOIN customer_payment_allocations cpa ON cr.receipt_id = cpa.receipt_id WHERE cr.status = 'ACTIVE' GROUP BY cr.customer_id ")
           .append(") r ON c.customer_id = r.customer_id ");

        List<Object> params = new ArrayList<>();
        buildWhereClause(sql, params, query, statusFilter, balanceFilter);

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
            LOGGER.log(Level.SEVERE, "Error counting customers", e);
            throw new AppException("Database error counting customers", e);
        }
        return 0;
    }

    private void buildWhereClause(StringBuilder sql, List<Object> params,
                                  String query, String statusFilter, String balanceFilter) {
        List<String> conditions = new ArrayList<>();

        // Text search
        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim() + "%";
            conditions.add("(c.customer_name LIKE ? OR c.mobile LIKE ? OR c.business_name LIKE ? OR c.village LIKE ? OR CAST(c.customer_id AS CHAR) = ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            String digits = query.trim().replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                try {
                    digits = String.valueOf(Long.parseLong(digits));
                } catch (NumberFormatException ignored) {}
            }
            params.add(digits);
        }

        // Status filter
        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter)) {
            conditions.add("c.status = ?");
            params.add(statusFilter.toUpperCase());
        }

        // Balance filter
        // Outstanding = opening_balance + total_sales - allocated_receipts
        if ("WITH_OUTSTANDING".equalsIgnoreCase(balanceFilter)) {
            conditions.add("(COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(r.allocated_receipts, 0)) > 0");
        } else if ("ZERO_BALANCE".equalsIgnoreCase(balanceFilter)) {
            conditions.add("(COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(r.allocated_receipts, 0)) <= 0");
        } else if ("WITH_ADVANCE".equalsIgnoreCase(balanceFilter)) {
            conditions.add("(COALESCE(r.total_receipts, 0) - COALESCE(r.allocated_receipts, 0)) > 0");
        }

        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
    }

    private void appendOrderBy(StringBuilder sql, String sortBy) {
        if ("NAME_DESC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY c.customer_name DESC");
        } else if ("OUTSTANDING_DESC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY (COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(r.allocated_receipts, 0)) DESC");
        } else if ("OUTSTANDING_ASC".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY (COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(r.allocated_receipts, 0)) ASC");
        } else if ("NEWEST_FIRST".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY c.created_at DESC, c.customer_id DESC");
        } else if ("OLDEST_FIRST".equalsIgnoreCase(sortBy)) {
            sql.append(" ORDER BY c.created_at ASC, c.customer_id ASC");
        } else {
            sql.append(" ORDER BY c.customer_name ASC");
        }
    }

    @Override
    public String generateNextCustomerCode() {
        String sql = "SELECT COALESCE(MAX(customer_id), 0) + 1 FROM customers";
        try (Connection conn = DatabaseConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                long nextId = rs.getLong(1);
                return String.format("C%04d", nextId);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error generating customer code: " + e.getMessage());
        }
        return "C0001";
    }

    @Override
    public Customer save(Customer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("Customer cannot be null");
        }

        String sql = "INSERT INTO customers (customer_name, mobile, business_name, address, village, " +
                     "credit_limit, opening_balance, opening_balance_date, status) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, customer.getName());
            ps.setString(2, customer.getMobile() != null && !customer.getMobile().isBlank() ? customer.getMobile().trim() : null);
            ps.setString(3, customer.getBusinessName() != null && !customer.getBusinessName().isBlank() ? customer.getBusinessName().trim() : null);
            ps.setString(4, customer.getAddress() != null && !customer.getAddress().isBlank() ? customer.getAddress().trim() : null);
            ps.setString(5, customer.getVillage() != null && !customer.getVillage().isBlank() ? customer.getVillage().trim() : null);

            if (customer.getCreditLimit() != null) {
                ps.setBigDecimal(6, customer.getCreditLimit());
            } else {
                ps.setNull(6, Types.DECIMAL);
            }

            BigDecimal openBal = customer.getOpeningBalance() != null ? customer.getOpeningBalance() : BigDecimal.ZERO;
            ps.setBigDecimal(7, openBal);

            if (customer.getOpeningBalanceDate() != null) {
                ps.setDate(8, java.sql.Date.valueOf(customer.getOpeningBalanceDate()));
            } else {
                ps.setNull(8, Types.DATE);
            }

            ps.setString(9, customer.getStatus() != null ? customer.getStatus() : "ACTIVE");

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        customer.setId(keys.getLong(1));
                    }
                }
            }

            LOGGER.info("Customer saved successfully: " + customer.getName() + " (ID: " + customer.getId() + ")");
            return customer;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed saving customer: " + customer.getName(), e);
            throw new AppException("Database error saving customer: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(Customer customer) {
        if (customer == null || customer.getId() == null) {
            return false;
        }

        String sql = "UPDATE customers SET customer_name = ?, mobile = ?, business_name = ?, address = ?, " +
                     "village = ?, credit_limit = ?, opening_balance = ?, opening_balance_date = ?, status = ? " +
                     "WHERE customer_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, customer.getName());
            ps.setString(2, customer.getMobile() != null && !customer.getMobile().isBlank() ? customer.getMobile().trim() : null);
            ps.setString(3, customer.getBusinessName() != null && !customer.getBusinessName().isBlank() ? customer.getBusinessName().trim() : null);
            ps.setString(4, customer.getAddress() != null && !customer.getAddress().isBlank() ? customer.getAddress().trim() : null);
            ps.setString(5, customer.getVillage() != null && !customer.getVillage().isBlank() ? customer.getVillage().trim() : null);

            if (customer.getCreditLimit() != null) {
                ps.setBigDecimal(6, customer.getCreditLimit());
            } else {
                ps.setNull(6, Types.DECIMAL);
            }

            BigDecimal openBal = customer.getOpeningBalance() != null ? customer.getOpeningBalance() : BigDecimal.ZERO;
            ps.setBigDecimal(7, openBal);

            if (customer.getOpeningBalanceDate() != null) {
                ps.setDate(8, java.sql.Date.valueOf(customer.getOpeningBalanceDate()));
            } else {
                ps.setNull(8, Types.DATE);
            }

            ps.setString(9, customer.getStatus() != null ? customer.getStatus() : "ACTIVE");
            ps.setLong(10, customer.getId());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed updating customer: " + customer.getId(), e);
            throw new AppException("Database error updating customer: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateStatus(Long customerId, String status) {
        if (customerId == null || status == null) return false;

        String sql = "UPDATE customers SET status = ? WHERE customer_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status.toUpperCase());
            ps.setLong(2, customerId);
            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed updating status for customer: " + customerId, e);
            throw new AppException("Database error updating customer status", e);
        }
    }

    @Override
    public boolean hasSalesOrReceipts(Long customerId) {
        if (customerId == null) return false;

        String checkSales = "SELECT 1 FROM customer_sales WHERE customer_id = ? LIMIT 1";
        String checkReceipts = "SELECT 1 FROM customer_receipts WHERE customer_id = ? LIMIT 1";

        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(checkSales)) {
                ps.setLong(1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return true;
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(checkReceipts)) {
                ps.setLong(1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return true;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking financial history for customer: " + customerId, e);
        }
        return false;
    }

    @Override
    public List<Customer> findDuplicates(String name, String mobile, Long excludeCustomerId) {
        List<Customer> list = new ArrayList<>();
        if ((name == null || name.isBlank()) && (mobile == null || mobile.isBlank())) {
            return list;
        }

        StringBuilder sql = new StringBuilder("SELECT customer_id, customer_name, mobile, business_name, village, status FROM customers WHERE ");
        List<Object> params = new ArrayList<>();
        List<String> conditions = new ArrayList<>();

        if (name != null && !name.isBlank()) {
            conditions.add("LOWER(TRIM(customer_name)) = LOWER(TRIM(?))");
            params.add(name.trim());
        }

        if (mobile != null && !mobile.isBlank()) {
            conditions.add("mobile = ?");
            params.add(mobile.trim());
        }

        sql.append("(").append(String.join(" OR ", conditions)).append(")");

        if (excludeCustomerId != null) {
            sql.append(" AND customer_id <> ?");
            params.add(excludeCustomerId);
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Customer c = new Customer();
                    c.setId(rs.getLong("customer_id"));
                    c.setName(rs.getString("customer_name"));
                    c.setMobile(rs.getString("mobile"));
                    c.setBusinessName(rs.getString("business_name"));
                    c.setVillage(rs.getString("village"));
                    c.setStatus(rs.getString("status"));
                    list.add(c);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking duplicate customers", e);
        }

        return list;
    }

    @Override
    public CustomerFinancialSummary getFinancialSummary(Long customerId) {
        if (customerId == null) {
            return CustomerFinancialSummary.empty(null, "");
        }

        String sql = BASE_SELECT_WITH_TOTALS + "WHERE c.customer_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String name = rs.getString("customer_name");
                    BigDecimal openingBal = rs.getBigDecimal("opening_balance");
                    Date openDate = rs.getDate("opening_balance_date");
                    LocalDate openingBalanceDate = openDate != null ? openDate.toLocalDate() : null;

                    BigDecimal totalSales = rs.getBigDecimal("total_sales");
                    int salesCount = rs.getInt("sales_count");
                    BigDecimal totalReceipts = rs.getBigDecimal("total_receipts");
                    BigDecimal allocatedReceipts = rs.getBigDecimal("allocated_receipts");
                    BigDecimal creditLimit = rs.getBigDecimal("credit_limit");

                    return new CustomerFinancialSummary(
                            customerId, name, openingBal, openingBalanceDate,
                            totalSales, salesCount, totalReceipts, allocatedReceipts, creditLimit
                    );
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating financial summary for customer: " + customerId, e);
            throw new AppException("Failed to retrieve customer financial summary", e);
        }

        return CustomerFinancialSummary.empty(customerId, "");
    }

    @Override
    public List<CustomerActivityItem> getRecentActivities(Long customerId, int limit) {
        List<CustomerActivityItem> list = new ArrayList<>();
        if (customerId == null) return list;

        String sql =
                "SELECT sale_id AS id, sale_date AS date, 'SALE' AS type, invoice_no AS ref_no, " +
                "       notes AS description, net_total AS amount, status AS status, created_at " +
                "FROM customer_sales WHERE customer_id = ? " +
                "UNION ALL " +
                "SELECT receipt_id AS id, receipt_date AS date, 'PAYMENT' AS type, " +
                "       COALESCE(receipt_number, reference_number, CONCAT('CPAY-', receipt_id)) AS ref_no, " +
                "       CONCAT('Payment via ', payment_mode, IF(notes IS NOT NULL, CONCAT(' - ', notes), '')) AS description, " +
                "       amount AS amount, status AS status, created_at " +
                "FROM customer_receipts WHERE customer_id = ? " +
                "ORDER BY date DESC, created_at DESC LIMIT ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, customerId);
            ps.setLong(2, customerId);
            ps.setInt(3, limit > 0 ? limit : 20);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long id = rs.getLong("id");
                    Date dateVal = rs.getDate("date");
                    LocalDate date = dateVal != null ? dateVal.toLocalDate() : LocalDate.now();
                    String type = rs.getString("type");
                    String refNo = rs.getString("ref_no");
                    String desc = rs.getString("description");
                    BigDecimal amt = rs.getBigDecimal("amount");
                    String status = rs.getString("status");

                    list.add(new CustomerActivityItem(id, date, type, refNo, desc, amt, status));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error querying recent activities for customer: " + customerId, e);
        }

        return list;
    }

    @Override
    public boolean updateBalance(Long customerId, BigDecimal newBalance) {
        // Maintained for backward compatibility
        return updateStatus(customerId, "ACTIVE");
    }

    @Override
    public boolean adjustBalance(Long customerId, BigDecimal delta) {
        // Maintained for backward compatibility
        return true;
    }

    @Override
    public boolean softDelete(Long id) {
        return updateStatus(id, "INACTIVE");
    }

    private Customer mapCustomerRow(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.setId(rs.getLong("customer_id"));
        c.setName(rs.getString("customer_name"));
        c.setMobile(rs.getString("mobile"));
        c.setBusinessName(rs.getString("business_name"));
        c.setAddress(rs.getString("address"));
        c.setVillage(rs.getString("village"));
        c.setCreditLimit(rs.getBigDecimal("credit_limit"));

        BigDecimal openBal = rs.getBigDecimal("opening_balance");
        c.setOpeningBalance(openBal != null ? openBal : BigDecimal.ZERO);

        Date openDate = rs.getDate("opening_balance_date");
        if (openDate != null) {
            c.setOpeningBalanceDate(openDate.toLocalDate());
        }

        c.setStatus(rs.getString("status"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            c.setCreatedAt(created.toLocalDateTime());
        }

        BigDecimal totalSales = rs.getBigDecimal("total_sales");
        int salesCount = rs.getInt("sales_count");
        BigDecimal totalReceipts = rs.getBigDecimal("total_receipts");
        BigDecimal allocatedReceipts = rs.getBigDecimal("allocated_receipts");

        c.setTotalSalesAmount(totalSales != null ? totalSales : BigDecimal.ZERO);
        c.setFinalizedSalesCount(salesCount);
        c.setTotalReceiptsAmount(totalReceipts != null ? totalReceipts : BigDecimal.ZERO);

        // Customer Outstanding = Opening Balance + Finalized Sales - Allocated Receipts
        BigDecimal opening = c.getOpeningBalance();
        BigDecimal sales = c.getTotalSalesAmount();
        BigDecimal allocated = (allocatedReceipts != null) ? allocatedReceipts : BigDecimal.ZERO;
        BigDecimal outstanding = opening.add(sales).subtract(allocated);
        c.setCurrentOutstanding(outstanding.compareTo(BigDecimal.ZERO) > 0
                ? outstanding.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        // Customer Advance = Total Receipts - Allocated Receipts
        BigDecimal advance = c.getTotalReceiptsAmount().subtract(allocated);
        c.setCustomerAdvance(advance.compareTo(BigDecimal.ZERO) > 0
                ? advance.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        return c;
    }
}
