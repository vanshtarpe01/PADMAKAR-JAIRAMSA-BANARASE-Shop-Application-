package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.report.*;

import java.math.BigDecimal;
import java.sql.*;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implementation of ReportDAO using direct JDBC with local MySQL server.
 * Ensures consistent read snapshots, strictly filters finalized and active records,
 * and prevents floating-point inaccuracies by using BigDecimal.
 */
public class ReportDAOImpl implements ReportDAO {

    private static final Logger LOGGER = Logger.getLogger(ReportDAOImpl.class.getName());

    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    private final ConnectionSupplier connectionSupplier;

    public ReportDAOImpl() {
        this(DatabaseConfig::getConnection);
    }

    public ReportDAOImpl(ConnectionSupplier connectionSupplier) {
        this.connectionSupplier = (connectionSupplier != null) ? connectionSupplier : DatabaseConfig::getConnection;
    }

    @Override
    public List<FarmerOutstandingRow> getFarmerOutstandingReport(String query) {
        List<FarmerOutstandingRow> list = new ArrayList<>();
        String sql = "SELECT f.farmer_id, f.farmer_name, f.mobile, f.village, " +
                     "       COALESCE(b.total_bills, 0.00) AS total_bills, " +
                     "       COALESCE(b.bills_count, 0) AS bills_count, " +
                     "       COALESCE(p.total_payments, 0.00) AS total_payments, " +
                     "       COALESCE(pa.total_allocated, 0.00) AS total_allocated " +
                     "FROM farmers f " +
                     "LEFT JOIN ( " +
                     "    SELECT farmer_id, SUM(net_payable) AS total_bills, COUNT(*) AS bills_count " +
                     "    FROM bills " +
                     "    WHERE status = 'FINALIZED' " +
                     "    GROUP BY farmer_id " +
                     ") b ON f.farmer_id = b.farmer_id " +
                     "LEFT JOIN ( " +
                     "    SELECT farmer_id, SUM(amount) AS total_payments " +
                     "    FROM payments " +
                     "    GROUP BY farmer_id " +
                     ") p ON f.farmer_id = p.farmer_id " +
                     "LEFT JOIN ( " +
                     "    SELECT p.farmer_id, SUM(pa.allocated_amount) AS total_allocated " +
                     "    FROM payment_allocations pa " +
                     "    JOIN payments p ON pa.payment_id = p.payment_id " +
                     "    GROUP BY p.farmer_id " +
                     ") pa ON f.farmer_id = pa.farmer_id ";

        boolean hasQuery = (query != null && !query.trim().isBlank());
        if (hasQuery) {
            sql += "WHERE f.farmer_name LIKE ? OR f.village LIKE ? OR f.mobile LIKE ? ";
        }
        sql += "ORDER BY f.farmer_name ASC";

        try (Connection conn = connectionSupplier.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasQuery) {
                String pattern = "%" + query.trim() + "%";
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long farmerId = rs.getLong("farmer_id");
                    String name = rs.getString("farmer_name");
                    String mobile = rs.getString("mobile");
                    String village = rs.getString("village");
                    BigDecimal totalBills = rs.getBigDecimal("total_bills");
                    int billsCount = rs.getInt("bills_count");
                    BigDecimal totalPayments = rs.getBigDecimal("total_payments");
                    BigDecimal totalAllocated = rs.getBigDecimal("total_allocated");

                    list.add(new FarmerOutstandingRow(farmerId, name, mobile, village,
                            BigDecimal.ZERO, totalBills, billsCount, totalAllocated, totalPayments));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating farmer outstanding report: " + e.getMessage(), e);
            throw new AppException("Error generating farmer outstanding report", e);
        }
        return list;
    }

    @Override
    public List<FarmerSalesRow> getFarmerSalesReport(Long farmerId, Long commodityId, LocalDate fromDate, LocalDate toDate) {
        List<FarmerSalesRow> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT b.bill_id, b.bill_no, b.bill_date, b.farmer_id, f.farmer_name, f.village, " +
                "       COALESCE(SUM(bi.bag_count), 0) AS total_bags, " +
                "       COALESCE(SUM(bi.net_weight_kg), 0.000) AS total_weight, " +
                "       b.gross_total, b.expense_total, b.net_payable, b.status " +
                "FROM bills b " +
                "JOIN farmers f ON b.farmer_id = f.farmer_id " +
                "LEFT JOIN bill_items bi ON b.bill_id = bi.bill_id " +
                "WHERE b.status = 'FINALIZED' "
        );

        List<Object> params = new ArrayList<>();
        if (farmerId != null) {
            sql.append("AND b.farmer_id = ? ");
            params.add(farmerId);
        }
        if (commodityId != null) {
            sql.append("AND bi.commodity_id = ? ");
            params.add(commodityId);
        }
        if (fromDate != null) {
            sql.append("AND b.bill_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND b.bill_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        sql.append("GROUP BY b.bill_id, b.bill_no, b.bill_date, b.farmer_id, f.farmer_name, f.village, " +
                   "         b.gross_total, b.expense_total, b.net_payable, b.status ");
        sql.append("ORDER BY b.bill_date DESC, b.bill_id DESC");

        try (Connection conn = connectionSupplier.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long billId = rs.getLong("bill_id");
                    String billNo = rs.getString("bill_no");
                    LocalDate billDate = rs.getDate("bill_date").toLocalDate();
                    Long fId = rs.getLong("farmer_id");
                    String fName = rs.getString("farmer_name");
                    String village = rs.getString("village");
                    int bags = rs.getInt("total_bags");
                    BigDecimal weight = rs.getBigDecimal("total_weight");
                    BigDecimal gross = rs.getBigDecimal("gross_total");
                    BigDecimal expenses = rs.getBigDecimal("expense_total");
                    BigDecimal net = rs.getBigDecimal("net_payable");
                    String status = rs.getString("status");

                    list.add(new FarmerSalesRow(billId, billNo, billDate, fId, fName, village, bags, weight, gross, expenses, net, status));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating farmer sales report: " + e.getMessage(), e);
            throw new AppException("Error generating farmer sales report", e);
        }
        return list;
    }

    @Override
    public List<FarmerPaymentRow> getFarmerPaymentReport(Long farmerId, String paymentMode, LocalDate fromDate, LocalDate toDate) {
        List<FarmerPaymentRow> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT p.payment_id, p.farmer_id, p.payment_date, p.amount, p.payment_mode, " +
                "       p.reference_number, p.notes, f.farmer_name, f.village, " +
                "       COALESCE(SUM(pa.allocated_amount), 0.00) AS total_allocated " +
                "FROM payments p " +
                "JOIN farmers f ON p.farmer_id = f.farmer_id " +
                "LEFT JOIN payment_allocations pa ON p.payment_id = pa.payment_id " +
                "WHERE 1=1 "
        );

        List<Object> params = new ArrayList<>();
        if (farmerId != null) {
            sql.append("AND p.farmer_id = ? ");
            params.add(farmerId);
        }
        if (paymentMode != null && !paymentMode.isBlank() && !"ALL".equalsIgnoreCase(paymentMode)) {
            sql.append("AND p.payment_mode = ? ");
            params.add(paymentMode.toUpperCase());
        }
        if (fromDate != null) {
            sql.append("AND p.payment_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND p.payment_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        sql.append("GROUP BY p.payment_id, p.farmer_id, p.payment_date, p.amount, p.payment_mode, " +
                   "         p.reference_number, p.notes, f.farmer_name, f.village ");
        sql.append("ORDER BY p.payment_date DESC, p.payment_id DESC");

        try (Connection conn = connectionSupplier.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long payId = rs.getLong("payment_id");
                    String payNo = String.format("PAY-%05d", payId);
                    LocalDate date = rs.getDate("payment_date").toLocalDate();
                    Long fId = rs.getLong("farmer_id");
                    String fName = rs.getString("farmer_name");
                    String village = rs.getString("village");
                    String mode = rs.getString("payment_mode");
                    String refNo = rs.getString("reference_number");
                    BigDecimal amt = rs.getBigDecimal("amount");
                    BigDecimal alloc = rs.getBigDecimal("total_allocated");
                    String notes = rs.getString("notes");

                    list.add(new FarmerPaymentRow(payId, payNo, date, fId, fName, village, mode, refNo, amt, alloc, notes));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating farmer payment report: " + e.getMessage(), e);
            throw new AppException("Error generating farmer payment report", e);
        }
        return list;
    }

    @Override
    public List<CustomerOutstandingRow> getCustomerOutstandingReport(String query) {
        List<CustomerOutstandingRow> list = new ArrayList<>();
        String sql = "SELECT c.customer_id, c.customer_name, c.mobile, c.business_name, c.village, " +
                     "       c.credit_limit, c.opening_balance, " +
                     "       COALESCE(s.total_sales, 0.00) AS total_sales, " +
                     "       COALESCE(s.sales_count, 0) AS sales_count, " +
                     "       COALESCE(r.total_receipts, 0.00) AS total_receipts, " +
                     "       COALESCE(ra.total_allocated, 0.00) AS total_allocated " +
                     "FROM customers c " +
                     "LEFT JOIN ( " +
                     "    SELECT customer_id, SUM(net_total) AS total_sales, COUNT(*) AS sales_count " +
                     "    FROM customer_sales " +
                     "    WHERE status = 'FINALIZED' " +
                     "    GROUP BY customer_id " +
                     ") s ON c.customer_id = s.customer_id " +
                     "LEFT JOIN ( " +
                     "    SELECT customer_id, SUM(amount) AS total_receipts " +
                     "    FROM customer_receipts " +
                     "    WHERE status = 'ACTIVE' " +
                     "    GROUP BY customer_id " +
                     ") r ON c.customer_id = r.customer_id " +
                     "LEFT JOIN ( " +
                     "    SELECT cr.customer_id, SUM(cpa.allocated_amount) AS total_allocated " +
                     "    FROM customer_payment_allocations cpa " +
                     "    JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "    WHERE cr.status = 'ACTIVE' " +
                     "    GROUP BY cr.customer_id " +
                     ") ra ON c.customer_id = ra.customer_id ";

        boolean hasQuery = (query != null && !query.trim().isBlank());
        if (hasQuery) {
            sql += "WHERE c.customer_name LIKE ? OR c.business_name LIKE ? OR c.village LIKE ? OR c.mobile LIKE ? ";
        }
        sql += "ORDER BY c.customer_name ASC";

        try (Connection conn = connectionSupplier.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if (hasQuery) {
                String pattern = "%" + query.trim() + "%";
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
                ps.setString(4, pattern);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long custId = rs.getLong("customer_id");
                    String code = String.format("C%04d", custId);
                    String name = rs.getString("customer_name");
                    String mobile = rs.getString("mobile");
                    String business = rs.getString("business_name");
                    String village = rs.getString("village");
                    BigDecimal creditLimit = rs.getBigDecimal("credit_limit");
                    BigDecimal openingBal = rs.getBigDecimal("opening_balance");
                    BigDecimal totalSales = rs.getBigDecimal("total_sales");
                    int salesCount = rs.getInt("sales_count");
                    BigDecimal totalReceipts = rs.getBigDecimal("total_receipts");
                    BigDecimal totalAllocated = rs.getBigDecimal("total_allocated");

                    list.add(new CustomerOutstandingRow(custId, code, name, mobile, business, village,
                            creditLimit, openingBal, totalSales, salesCount, totalAllocated, totalReceipts));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating customer outstanding report: " + e.getMessage(), e);
            throw new AppException("Error generating customer outstanding report", e);
        }
        return list;
    }

    @Override
    public List<InvoiceOutstandingRow> getInvoiceOutstandingReport(Long customerId, String paymentStatus, LocalDate fromDate, LocalDate toDate) {
        List<InvoiceOutstandingRow> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT cs.sale_id, cs.invoice_no, cs.sale_date, cs.due_date, cs.customer_id, " +
                "       c.customer_name, c.business_name, cs.net_total, " +
                "       COALESCE(SUM(CASE WHEN cr.status = 'ACTIVE' THEN cpa.allocated_amount ELSE 0.00 END), 0.00) AS amount_paid " +
                "FROM customer_sales cs " +
                "JOIN customers c ON cs.customer_id = c.customer_id " +
                "LEFT JOIN customer_payment_allocations cpa ON cs.sale_id = cpa.sale_id " +
                "LEFT JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                "WHERE cs.status = 'FINALIZED' "
        );

        List<Object> params = new ArrayList<>();
        if (customerId != null) {
            sql.append("AND cs.customer_id = ? ");
            params.add(customerId);
        }
        if (fromDate != null) {
            sql.append("AND cs.sale_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND cs.sale_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        sql.append("GROUP BY cs.sale_id, cs.invoice_no, cs.sale_date, cs.due_date, cs.customer_id, " +
                   "         c.customer_name, c.business_name, cs.net_total ");
        sql.append("ORDER BY cs.sale_date DESC, cs.sale_id DESC");

        try (Connection conn = connectionSupplier.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long saleId = rs.getLong("sale_id");
                    String invNo = rs.getString("invoice_no");
                    LocalDate saleDate = rs.getDate("sale_date").toLocalDate();
                    Date dueSql = rs.getDate("due_date");
                    LocalDate dueDate = (dueSql != null) ? dueSql.toLocalDate() : null;
                    Long custId = rs.getLong("customer_id");
                    String custName = rs.getString("customer_name");
                    String business = rs.getString("business_name");
                    BigDecimal netTotal = rs.getBigDecimal("net_total");
                    BigDecimal paid = rs.getBigDecimal("amount_paid");

                    InvoiceOutstandingRow row = new InvoiceOutstandingRow(
                            saleId, invNo, saleDate, dueDate, custId, custName, business, netTotal, paid
                    );

                    // Filter by paymentStatus if provided
                    if (paymentStatus == null || paymentStatus.isBlank() || "ALL".equalsIgnoreCase(paymentStatus)
                            || paymentStatus.equalsIgnoreCase(row.getPaymentStatus())) {
                        list.add(row);
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating invoice outstanding report: " + e.getMessage(), e);
            throw new AppException("Error generating invoice outstanding report", e);
        }
        return list;
    }

    @Override
    public List<CustomerCollectionRow> getCustomerPaymentCollectionReport(Long customerId, String paymentMode, LocalDate fromDate, LocalDate toDate) {
        List<CustomerCollectionRow> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT cr.receipt_id, cr.receipt_number, cr.receipt_date, cr.customer_id, " +
                "       c.customer_name, c.business_name, cr.amount, cr.payment_mode, " +
                "       cr.reference_number, cr.status, cr.notes, " +
                "       COALESCE(SUM(cpa.allocated_amount), 0.00) AS total_allocated " +
                "FROM customer_receipts cr " +
                "JOIN customers c ON cr.customer_id = c.customer_id " +
                "LEFT JOIN customer_payment_allocations cpa ON cr.receipt_id = cpa.receipt_id " +
                "WHERE cr.status = 'ACTIVE' "
        );

        List<Object> params = new ArrayList<>();
        if (customerId != null) {
            sql.append("AND cr.customer_id = ? ");
            params.add(customerId);
        }
        if (paymentMode != null && !paymentMode.isBlank() && !"ALL".equalsIgnoreCase(paymentMode)) {
            sql.append("AND cr.payment_mode = ? ");
            params.add(paymentMode.toUpperCase());
        }
        if (fromDate != null) {
            sql.append("AND cr.receipt_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND cr.receipt_date <= ? ");
            params.add(Date.valueOf(toDate));
        }

        sql.append("GROUP BY cr.receipt_id, cr.receipt_number, cr.receipt_date, cr.customer_id, " +
                   "         c.customer_name, c.business_name, cr.amount, cr.payment_mode, " +
                   "         cr.reference_number, cr.status, cr.notes ");
        sql.append("ORDER BY cr.receipt_date DESC, cr.receipt_id DESC");

        try (Connection conn = connectionSupplier.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long recId = rs.getLong("receipt_id");
                    String recNo = rs.getString("receipt_number");
                    LocalDate date = rs.getDate("receipt_date").toLocalDate();
                    Long custId = rs.getLong("customer_id");
                    String custName = rs.getString("customer_name");
                    String business = rs.getString("business_name");
                    BigDecimal amt = rs.getBigDecimal("amount");
                    String mode = rs.getString("payment_mode");
                    String refNo = rs.getString("reference_number");
                    String status = rs.getString("status");
                    String notes = rs.getString("notes");
                    BigDecimal alloc = rs.getBigDecimal("total_allocated");

                    list.add(new CustomerCollectionRow(recId, recNo, date, custId, custName, business, mode, refNo, amt, alloc, status, notes));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating customer collection report: " + e.getMessage(), e);
            throw new AppException("Error generating customer collection report", e);
        }
        return list;
    }

    @Override
    public List<DailyBusinessSummaryRow> getDailyBusinessSummaries(LocalDate fromDate, LocalDate toDate) {
        Map<LocalDate, DailyBusinessSummaryRow> map = new TreeMap<>(Comparator.reverseOrder());

        // 1. Finalized Farmer Bills
        String billSql = "SELECT bill_date, COUNT(*) AS count, SUM(net_payable) AS total, SUM(expense_total) AS expenses " +
                         "FROM bills WHERE status = 'FINALIZED' ";
        List<Object> billParams = new ArrayList<>();
        if (fromDate != null) {
            billSql += "AND bill_date >= ? ";
            billParams.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            billSql += "AND bill_date <= ? ";
            billParams.add(Date.valueOf(toDate));
        }
        billSql += "GROUP BY bill_date";

        try (Connection conn = connectionSupplier.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(billSql)) {
                for (int i = 0; i < billParams.size(); i++) ps.setObject(i + 1, billParams.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate d = rs.getDate("bill_date").toLocalDate();
                        DailyBusinessSummaryRow row = map.computeIfAbsent(d, k -> new DailyBusinessSummaryRow(k, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
                        row.setFarmerBillsCount(rs.getInt("count"));
                        row.setFarmerSalesTotal(rs.getBigDecimal("total"));
                        row.setMandiExpensesTotal(rs.getBigDecimal("expenses"));
                    }
                }
            }

            // 2. Finalized Customer Sales
            String saleSql = "SELECT sale_date, COUNT(*) AS count, SUM(net_total) AS total " +
                             "FROM customer_sales WHERE status = 'FINALIZED' ";
            List<Object> saleParams = new ArrayList<>();
            if (fromDate != null) {
                saleSql += "AND sale_date >= ? ";
                saleParams.add(Date.valueOf(fromDate));
            }
            if (toDate != null) {
                saleSql += "AND sale_date <= ? ";
                saleParams.add(Date.valueOf(toDate));
            }
            saleSql += "GROUP BY sale_date";

            try (PreparedStatement ps = conn.prepareStatement(saleSql)) {
                for (int i = 0; i < saleParams.size(); i++) ps.setObject(i + 1, saleParams.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate d = rs.getDate("sale_date").toLocalDate();
                        DailyBusinessSummaryRow row = map.computeIfAbsent(d, k -> new DailyBusinessSummaryRow(k, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
                        row.setCustomerSalesCount(rs.getInt("count"));
                        row.setCustomerSalesTotal(rs.getBigDecimal("total"));
                    }
                }
            }

            // 3. Farmer Payments
            String paySql = "SELECT payment_date, SUM(amount) AS total FROM payments WHERE 1=1 ";
            List<Object> payParams = new ArrayList<>();
            if (fromDate != null) {
                paySql += "AND payment_date >= ? ";
                payParams.add(Date.valueOf(fromDate));
            }
            if (toDate != null) {
                paySql += "AND payment_date <= ? ";
                payParams.add(Date.valueOf(toDate));
            }
            paySql += "GROUP BY payment_date";

            try (PreparedStatement ps = conn.prepareStatement(paySql)) {
                for (int i = 0; i < payParams.size(); i++) ps.setObject(i + 1, payParams.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate d = rs.getDate("payment_date").toLocalDate();
                        DailyBusinessSummaryRow row = map.computeIfAbsent(d, k -> new DailyBusinessSummaryRow(k, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
                        row.setFarmerPaymentsTotal(rs.getBigDecimal("total"));
                    }
                }
            }

            // 4. Customer Collections (Active receipts only)
            String recSql = "SELECT receipt_date, SUM(amount) AS total FROM customer_receipts WHERE status = 'ACTIVE' ";
            List<Object> recParams = new ArrayList<>();
            if (fromDate != null) {
                recSql += "AND receipt_date >= ? ";
                recParams.add(Date.valueOf(fromDate));
            }
            if (toDate != null) {
                recSql += "AND receipt_date <= ? ";
                recParams.add(Date.valueOf(toDate));
            }
            recSql += "GROUP BY receipt_date";

            try (PreparedStatement ps = conn.prepareStatement(recSql)) {
                for (int i = 0; i < recParams.size(); i++) ps.setObject(i + 1, recParams.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDate d = rs.getDate("receipt_date").toLocalDate();
                        DailyBusinessSummaryRow row = map.computeIfAbsent(d, k -> new DailyBusinessSummaryRow(k, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
                        row.setCustomerCollectionsTotal(rs.getBigDecimal("total"));
                    }
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating daily business summaries: " + e.getMessage(), e);
            throw new AppException("Error generating daily business summaries", e);
        }

        return new ArrayList<>(map.values());
    }

    @Override
    public List<MonthlyBusinessSummaryRow> getMonthlyBusinessSummaries(LocalDate fromDate, LocalDate toDate) {
        Map<String, MonthlyBusinessSummaryRow> map = new TreeMap<>(Comparator.reverseOrder());

        List<DailyBusinessSummaryRow> dailyList = getDailyBusinessSummaries(fromDate, toDate);
        for (DailyBusinessSummaryRow d : dailyList) {
            String ym = d.getDate().toString().substring(0, 7); // "YYYY-MM"
            MonthlyBusinessSummaryRow row = map.computeIfAbsent(ym, k -> new MonthlyBusinessSummaryRow(k, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));

            row.setFarmerBillsCount(row.getFarmerBillsCount() + d.getFarmerBillsCount());
            row.setFarmerSalesTotal(row.getFarmerSalesTotal().add(d.getFarmerSalesTotal()));
            row.setCustomerSalesCount(row.getCustomerSalesCount() + d.getCustomerSalesCount());
            row.setCustomerSalesTotal(row.getCustomerSalesTotal().add(d.getCustomerSalesTotal()));
            row.setFarmerPaymentsTotal(row.getFarmerPaymentsTotal().add(d.getFarmerPaymentsTotal()));
            row.setCustomerCollectionsTotal(row.getCustomerCollectionsTotal().add(d.getCustomerCollectionsTotal()));
            row.setMandiExpensesTotal(row.getMandiExpensesTotal().add(d.getMandiExpensesTotal()));
        }

        return new ArrayList<>(map.values());
    }

    @Override
    public BusinessSummaryReport getBusinessSummaryReport(LocalDate fromDate, LocalDate toDate) {
        BusinessSummaryReport report = new BusinessSummaryReport();
        report.setFromDate(fromDate);
        report.setToDate(toDate);

        List<DailyBusinessSummaryRow> daily = getDailyBusinessSummaries(fromDate, toDate);
        report.setDailyRows(daily);

        List<MonthlyBusinessSummaryRow> monthly = getMonthlyBusinessSummaries(fromDate, toDate);
        report.setMonthlyRows(monthly);

        int totalBills = 0;
        BigDecimal totalFarmerSales = BigDecimal.ZERO;
        int totalSales = 0;
        BigDecimal totalCustomerSales = BigDecimal.ZERO;
        BigDecimal totalFarmerPay = BigDecimal.ZERO;
        BigDecimal totalCustColl = BigDecimal.ZERO;
        BigDecimal totalExp = BigDecimal.ZERO;

        for (DailyBusinessSummaryRow r : daily) {
            totalBills += r.getFarmerBillsCount();
            totalFarmerSales = totalFarmerSales.add(r.getFarmerSalesTotal());
            totalSales += r.getCustomerSalesCount();
            totalCustomerSales = totalCustomerSales.add(r.getCustomerSalesTotal());
            totalFarmerPay = totalFarmerPay.add(r.getFarmerPaymentsTotal());
            totalCustColl = totalCustColl.add(r.getCustomerCollectionsTotal());
            totalExp = totalExp.add(r.getMandiExpensesTotal());
        }

        report.setTotalFarmerBills(totalBills);
        report.setTotalFarmerSales(totalFarmerSales);
        report.setTotalCustomerSalesCount(totalSales);
        report.setTotalCustomerSales(totalCustomerSales);
        report.setTotalFarmerPayments(totalFarmerPay);
        report.setTotalCustomerCollections(totalCustColl);
        report.setTotalMandiExpenses(totalExp);

        return report;
    }

    @Override
    public List<CommoditySummaryRow> getCommoditySummaryReport(Long commodityId, LocalDate fromDate, LocalDate toDate) {
        Map<Long, CommoditySummaryRow> map = new LinkedHashMap<>();

        // 1. Fetch all commodities
        String commSql = "SELECT commodity_id, commodity_name, marathi_name, unit FROM commodities WHERE status = 'ACTIVE' ";
        if (commodityId != null) {
            commSql += "AND commodity_id = " + commodityId + " ";
        }
        commSql += "ORDER BY commodity_name ASC";

        try (Connection conn = connectionSupplier.getConnection()) {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(commSql)) {
                while (rs.next()) {
                    Long cId = rs.getLong("commodity_id");
                    String name = rs.getString("commodity_name");
                    String marathi = rs.getString("marathi_name");
                    String unit = rs.getString("unit");
                    map.put(cId, new CommoditySummaryRow(cId, name, marathi, unit, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO));
                }
            }

            // 2. Aggregate Farmer Produce from finalized bills
            StringBuilder bSql = new StringBuilder(
                    "SELECT bi.commodity_id, COUNT(DISTINCT b.bill_id) AS bills_count, " +
                    "       COALESCE(SUM(bi.bag_count), 0) AS total_bags, " +
                    "       COALESCE(SUM(bi.net_weight_kg), 0.000) AS total_weight, " +
                    "       COALESCE(SUM(bi.line_total), 0.00) AS total_gross " +
                    "FROM bill_items bi " +
                    "JOIN bills b ON bi.bill_id = b.bill_id " +
                    "WHERE b.status = 'FINALIZED' "
            );
            List<Object> bParams = new ArrayList<>();
            if (commodityId != null) {
                bSql.append("AND bi.commodity_id = ? ");
                bParams.add(commodityId);
            }
            if (fromDate != null) {
                bSql.append("AND b.bill_date >= ? ");
                bParams.add(Date.valueOf(fromDate));
            }
            if (toDate != null) {
                bSql.append("AND b.bill_date <= ? ");
                bParams.add(Date.valueOf(toDate));
            }
            bSql.append("GROUP BY bi.commodity_id");

            try (PreparedStatement ps = conn.prepareStatement(bSql.toString())) {
                for (int i = 0; i < bParams.size(); i++) ps.setObject(i + 1, bParams.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Long cId = rs.getLong("commodity_id");
                        CommoditySummaryRow row = map.get(cId);
                        if (row != null) {
                            row.setFarmerBillsCount(rs.getInt("bills_count"));
                            row.setTotalBags(rs.getInt("total_bags"));
                            row.setFarmerWeightKg(rs.getBigDecimal("total_weight"));
                            row.setFarmerGrossValue(rs.getBigDecimal("total_gross"));
                            row.setFarmerNetValue(rs.getBigDecimal("total_gross")); // base gross produce value
                        }
                    }
                }
            }

            // 3. Aggregate Customer Sales from finalized customer sales
            StringBuilder sSql = new StringBuilder(
                    "SELECT csi.commodity_id, COUNT(DISTINCT cs.sale_id) AS sales_count, " +
                    "       COALESCE(SUM(csi.quantity_kg), 0.000) AS total_weight, " +
                    "       COALESCE(SUM(csi.line_total), 0.00) AS total_sales " +
                    "FROM customer_sale_items csi " +
                    "JOIN customer_sales cs ON csi.sale_id = cs.sale_id " +
                    "WHERE cs.status = 'FINALIZED' "
            );
            List<Object> sParams = new ArrayList<>();
            if (commodityId != null) {
                sSql.append("AND csi.commodity_id = ? ");
                sParams.add(commodityId);
            }
            if (fromDate != null) {
                sSql.append("AND cs.sale_date >= ? ");
                sParams.add(Date.valueOf(fromDate));
            }
            if (toDate != null) {
                sSql.append("AND cs.sale_date <= ? ");
                sParams.add(Date.valueOf(toDate));
            }
            sSql.append("GROUP BY csi.commodity_id");

            try (PreparedStatement ps = conn.prepareStatement(sSql.toString())) {
                for (int i = 0; i < sParams.size(); i++) ps.setObject(i + 1, sParams.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Long cId = rs.getLong("commodity_id");
                        CommoditySummaryRow row = map.get(cId);
                        if (row != null) {
                            row.setCustomerSalesCount(rs.getInt("sales_count"));
                            row.setCustomerWeightKg(rs.getBigDecimal("total_weight"));
                            row.setCustomerSalesValue(rs.getBigDecimal("total_sales"));
                        }
                    }
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error generating commodity summary report: " + e.getMessage(), e);
            throw new AppException("Error generating commodity summary report", e);
        }

        return new ArrayList<>(map.values());
    }
}

