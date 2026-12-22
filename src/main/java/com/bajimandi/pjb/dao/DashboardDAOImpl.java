package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.model.OutstandingSummary;
import com.bajimandi.pjb.model.RecentCustomerSale;
import com.bajimandi.pjb.model.RecentFarmerBill;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of DashboardDAO executing optimized SQL aggregate queries.
 */
public class DashboardDAOImpl implements DashboardDAO {

    private static final Logger LOGGER = Logger.getLogger(DashboardDAOImpl.class.getName());

    @Override
    public BigDecimal getTotalFarmerPayable() {
        // Outstanding Payable = Finalized Bills Net Payable - Valid Allocated Payments
        String sql = "SELECT COALESCE(SUM(CASE WHEN net_diff > 0 THEN net_diff ELSE 0 END), 0) AS total_payable " +
                     "FROM (" +
                     "    SELECT f.farmer_id, (COALESCE(b.total_bills, 0) - COALESCE(pa.total_allocated, 0)) AS net_diff " +
                     "    FROM farmers f " +
                     "    LEFT JOIN (" +
                     "        SELECT farmer_id, SUM(net_payable) AS total_bills " +
                     "        FROM bills WHERE status = 'FINALIZED' GROUP BY farmer_id" +
                     "    ) b ON f.farmer_id = b.farmer_id " +
                     "    LEFT JOIN (" +
                     "        SELECT p.farmer_id, SUM(pa.allocated_amount) AS total_allocated " +
                     "        FROM payment_allocations pa " +
                     "        JOIN payments p ON pa.payment_id = p.payment_id " +
                     "        JOIN bills b ON pa.bill_id = b.bill_id AND b.status = 'FINALIZED' " +
                     "        GROUP BY p.farmer_id" +
                     "    ) pa ON f.farmer_id = pa.farmer_id" +
                     ") diffs";

        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getTotalFarmerAdvances() {
        // Farmer Advance = Valid Payments - Total Valid Allocations
        String sql = "SELECT COALESCE(SUM(CASE WHEN advance > 0 THEN advance ELSE 0 END), 0) AS total_advance " +
                     "FROM (" +
                     "    SELECT p.farmer_id, (p.total_payments - COALESCE(pa.total_allocated, 0)) AS advance " +
                     "    FROM (" +
                     "        SELECT farmer_id, SUM(amount) AS total_payments " +
                     "        FROM payments GROUP BY farmer_id" +
                     "    ) p " +
                     "    LEFT JOIN (" +
                     "        SELECT pay.farmer_id, SUM(pa.allocated_amount) AS total_allocated " +
                     "        FROM payment_allocations pa " +
                     "        JOIN payments pay ON pa.payment_id = pay.payment_id " +
                     "        JOIN bills b ON pa.bill_id = b.bill_id AND b.status = 'FINALIZED' " +
                     "        GROUP BY pay.farmer_id" +
                     "    ) pa ON p.farmer_id = pa.farmer_id" +
                     ") advances";

        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getTotalCustomerReceivable() {
        String sql = "SELECT COALESCE(SUM(CASE WHEN net_diff > 0 THEN net_diff ELSE 0 END), 0) AS total_receivable " +
                     "FROM (" +
                     "    SELECT c.customer_id, (COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(a.total_allocated, 0)) AS net_diff " +
                     "    FROM customers c " +
                     "    LEFT JOIN (" +
                     "        SELECT customer_id, SUM(net_total) AS total_sales " +
                     "        FROM customer_sales WHERE status = 'FINALIZED' GROUP BY customer_id" +
                     "    ) s ON c.customer_id = s.customer_id " +
                     "    LEFT JOIN (" +
                     "        SELECT cr.customer_id, SUM(cpa.allocated_amount) AS total_allocated " +
                     "        FROM customer_payment_allocations cpa " +
                     "        JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "        WHERE cr.status = 'ACTIVE' " +
                     "        GROUP BY cr.customer_id" +
                     "    ) a ON c.customer_id = a.customer_id" +
                     ") diffs";

        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getTotalCustomerAdvances() {
        String sql = "SELECT COALESCE(SUM(CASE WHEN advance > 0 THEN advance ELSE 0 END), 0) AS total_advance " +
                     "FROM (" +
                     "    SELECT c.customer_id, (COALESCE(r.total_payments, 0) - COALESCE(a.total_allocated, 0)) AS advance " +
                     "    FROM customers c " +
                     "    LEFT JOIN (" +
                     "        SELECT customer_id, SUM(amount) AS total_payments " +
                     "        FROM customer_receipts WHERE status = 'ACTIVE' GROUP BY customer_id" +
                     "    ) r ON c.customer_id = r.customer_id " +
                     "    LEFT JOIN (" +
                     "        SELECT cr.customer_id, SUM(cpa.allocated_amount) AS total_allocated " +
                     "        FROM customer_payment_allocations cpa " +
                     "        JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "        WHERE cr.status = 'ACTIVE' " +
                     "        GROUP BY cr.customer_id" +
                     "    ) a ON c.customer_id = a.customer_id" +
                     ") diffs";

        return querySingleBigDecimal(sql);
    }

    @Override
    public BigDecimal getFarmerSales(LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(net_payable), 0) FROM bills WHERE status = 'FINALIZED' AND bill_date BETWEEN ? AND ?";
        return queryDateRangeBigDecimal(sql, from, to);
    }

    @Override
    public BigDecimal getCustomerSales(LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(net_total), 0) FROM customer_sales WHERE status = 'FINALIZED' AND sale_date BETWEEN ? AND ?";
        return queryDateRangeBigDecimal(sql, from, to);
    }

    @Override
    public BigDecimal getExpenses(LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(expense_total), 0) FROM bills WHERE status = 'FINALIZED' AND bill_date BETWEEN ? AND ?";
        return queryDateRangeBigDecimal(sql, from, to);
    }

    @Override
    public BigDecimal getCustomerCollections(LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM customer_receipts WHERE status = 'ACTIVE' AND receipt_date BETWEEN ? AND ?";
        return queryDateRangeBigDecimal(sql, from, to);
    }

    @Override
    public BigDecimal getFarmerPayments(LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE payment_date BETWEEN ? AND ?";
        return queryDateRangeBigDecimal(sql, from, to);
    }

    @Override
    public List<RecentFarmerBill> getRecentFarmerBills(int limit) {
        List<RecentFarmerBill> list = new ArrayList<>();
        String sql = "SELECT b.bill_id, b.bill_no, b.farmer_id, f.farmer_name, b.bill_date, b.net_payable, " +
                     "       COALESCE(pa.allocated, 0) AS amount_paid " +
                     "FROM bills b " +
                     "JOIN farmers f ON b.farmer_id = f.farmer_id " +
                     "LEFT JOIN (" +
                     "    SELECT bill_id, SUM(allocated_amount) AS allocated " +
                     "    FROM payment_allocations GROUP BY bill_id" +
                     ") pa ON b.bill_id = pa.bill_id " +
                     "WHERE b.status = 'FINALIZED' " +
                     "ORDER BY b.bill_date DESC, b.bill_id DESC " +
                     "LIMIT ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long billId = rs.getLong("bill_id");
                    String billNo = rs.getString("bill_no");
                    long farmerId = rs.getLong("farmer_id");
                    String farmerName = rs.getString("farmer_name");
                    Date billDateSql = rs.getDate("bill_date");
                    LocalDate billDate = (billDateSql != null) ? billDateSql.toLocalDate() : LocalDate.now();
                    BigDecimal netPayable = rs.getBigDecimal("net_payable");
                    BigDecimal amountPaid = rs.getBigDecimal("amount_paid");

                    String paymentStatus;
                    if (amountPaid != null && netPayable != null && amountPaid.compareTo(netPayable) >= 0) {
                        paymentStatus = "PAID";
                    } else if (amountPaid != null && amountPaid.compareTo(BigDecimal.ZERO) > 0) {
                        paymentStatus = "PARTIAL";
                    } else {
                        paymentStatus = "UNPAID";
                    }

                    list.add(new RecentFarmerBill(billId, billNo, farmerId, farmerName, billDate,
                            netPayable != null ? netPayable : BigDecimal.ZERO,
                            amountPaid != null ? amountPaid : BigDecimal.ZERO,
                            paymentStatus));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed to query recent farmer bills: " + e.getMessage());
        }
        return list;
    }

    @Override
    public List<RecentCustomerSale> getRecentCustomerSales(int limit) {
        List<RecentCustomerSale> list = new ArrayList<>();
        String sql = "SELECT s.sale_id, s.invoice_no, s.customer_id, c.customer_name, s.sale_date, s.due_date, s.net_total, " +
                     "       COALESCE(cpa.allocated, 0) AS amount_received " +
                     "FROM customer_sales s " +
                     "JOIN customers c ON s.customer_id = c.customer_id " +
                     "LEFT JOIN (" +
                     "    SELECT cpa.sale_id, SUM(cpa.allocated_amount) AS allocated " +
                     "    FROM customer_payment_allocations cpa " +
                     "    JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "    WHERE cr.status = 'ACTIVE' " +
                     "    GROUP BY cpa.sale_id" +
                     ") cpa ON s.sale_id = cpa.sale_id " +
                     "WHERE s.status = 'FINALIZED' " +
                     "ORDER BY s.sale_date DESC, s.sale_id DESC " +
                     "LIMIT ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long saleId = rs.getLong("sale_id");
                    String invoiceNo = rs.getString("invoice_no");
                    long customerId = rs.getLong("customer_id");
                    String customerName = rs.getString("customer_name");
                    Date saleDateSql = rs.getDate("sale_date");
                    LocalDate saleDate = (saleDateSql != null) ? saleDateSql.toLocalDate() : LocalDate.now();
                    Date dueDateSql = rs.getDate("due_date");
                    LocalDate dueDate = (dueDateSql != null) ? dueDateSql.toLocalDate() : null;
                    BigDecimal netTotal = rs.getBigDecimal("net_total");
                    BigDecimal amountReceived = rs.getBigDecimal("amount_received");

                    String paymentStatus;
                    if (amountReceived != null && netTotal != null && amountReceived.compareTo(netTotal) >= 0) {
                        paymentStatus = "PAID";
                    } else if (amountReceived != null && amountReceived.compareTo(BigDecimal.ZERO) > 0) {
                        paymentStatus = "PARTIAL";
                    } else {
                        paymentStatus = "UNPAID";
                    }

                    list.add(new RecentCustomerSale(saleId, invoiceNo, customerId, customerName,
                            saleDate, dueDate,
                            netTotal != null ? netTotal : BigDecimal.ZERO,
                            amountReceived != null ? amountReceived : BigDecimal.ZERO,
                            paymentStatus));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed to query recent customer sales: " + e.getMessage());
        }
        return list;
    }

    @Override
    public List<OutstandingSummary> getTopOutstandingFarmers(int limit) {
        List<OutstandingSummary> list = new ArrayList<>();
        String sql = "SELECT f.farmer_id, f.farmer_name, f.village, " +
                     "       COALESCE(b.total_bills, 0) AS total_bills, " +
                     "       COALESCE(pa.total_allocated, 0) AS total_payments, " +
                     "       (COALESCE(b.total_bills, 0) - COALESCE(pa.total_allocated, 0)) AS balance " +
                     "FROM farmers f " +
                     "LEFT JOIN (" +
                     "    SELECT farmer_id, SUM(net_payable) AS total_bills " +
                     "    FROM bills WHERE status = 'FINALIZED' GROUP BY farmer_id" +
                     ") b ON f.farmer_id = b.farmer_id " +
                     "LEFT JOIN (" +
                     "    SELECT p.farmer_id, SUM(pa.allocated_amount) AS total_allocated " +
                     "    FROM payment_allocations pa " +
                     "    JOIN payments p ON pa.payment_id = p.payment_id " +
                     "    JOIN bills b ON pa.bill_id = b.bill_id AND b.status = 'FINALIZED' " +
                     "    GROUP BY p.farmer_id" +
                     ") pa ON f.farmer_id = pa.farmer_id " +
                     "WHERE (COALESCE(b.total_bills, 0) - COALESCE(pa.total_allocated, 0)) > 0 " +
                     "ORDER BY balance DESC " +
                     "LIMIT ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong("farmer_id");
                    String name = rs.getString("farmer_name");
                    String village = rs.getString("village");
                    BigDecimal total = rs.getBigDecimal("total_bills");
                    BigDecimal paid = rs.getBigDecimal("total_payments");
                    BigDecimal balance = rs.getBigDecimal("balance");

                    list.add(new OutstandingSummary(id, name, village, total, paid, balance, BigDecimal.ZERO, "FARMER"));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed to query top outstanding farmers: " + e.getMessage());
        }
        return list;
    }

    @Override
    public List<OutstandingSummary> getTopOutstandingCustomers(int limit) {
        List<OutstandingSummary> list = new ArrayList<>();
        String sql = "SELECT c.customer_id, c.customer_name, c.village, " +
                     "       (COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0)) AS total_sales, " +
                     "       COALESCE(a.total_allocated, 0) AS total_receipts, " +
                     "       (COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(a.total_allocated, 0)) AS balance " +
                     "FROM customers c " +
                     "LEFT JOIN (" +
                     "    SELECT customer_id, SUM(net_total) AS total_sales " +
                     "    FROM customer_sales WHERE status = 'FINALIZED' GROUP BY customer_id" +
                     ") s ON c.customer_id = s.customer_id " +
                     "LEFT JOIN (" +
                     "    SELECT cr.customer_id, SUM(cpa.allocated_amount) AS total_allocated " +
                     "    FROM customer_payment_allocations cpa " +
                     "    JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "    WHERE cr.status = 'ACTIVE' " +
                     "    GROUP BY cr.customer_id" +
                     ") a ON c.customer_id = a.customer_id " +
                     "WHERE (COALESCE(c.opening_balance, 0) + COALESCE(s.total_sales, 0) - COALESCE(a.total_allocated, 0)) > 0 " +
                     "ORDER BY balance DESC " +
                     "LIMIT ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong("customer_id");
                    String name = rs.getString("customer_name");
                    String village = rs.getString("village");
                    BigDecimal total = rs.getBigDecimal("total_sales");
                    BigDecimal received = rs.getBigDecimal("total_receipts");
                    BigDecimal balance = rs.getBigDecimal("balance");

                    list.add(new OutstandingSummary(id, name, village, total, received, balance, BigDecimal.ZERO, "CUSTOMER"));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed to query top outstanding customers: " + e.getMessage());
        }
        return list;
    }

    @Override
    public int getActiveFarmersCount() {
        String sql = "SELECT COUNT(*) FROM farmers WHERE status = 'ACTIVE'";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed to count active farmers: " + e.getMessage());
        }
        return 0;
    }

    @Override
    public int getActiveCustomersCount() {
        String sql = "SELECT COUNT(*) FROM customers WHERE status = 'ACTIVE'";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed to count active customers: " + e.getMessage());
        }
        return 0;
    }

    private BigDecimal querySingleBigDecimal(String sql) {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                BigDecimal val = rs.getBigDecimal(1);
                return (val != null) ? val : BigDecimal.ZERO;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Aggregate query failed: " + e.getMessage());
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal queryDateRangeBigDecimal(String sql, LocalDate from, LocalDate to) {
        LocalDate f = (from != null) ? from : LocalDate.now();
        LocalDate t = (to != null) ? to : LocalDate.now();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(f));
            ps.setDate(2, Date.valueOf(t));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal val = rs.getBigDecimal(1);
                    return (val != null) ? val : BigDecimal.ZERO;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Date-range aggregate query failed: " + e.getMessage());
        }
        return BigDecimal.ZERO;
    }
}

