package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.CustomerPaymentAllocation;
import com.bajimandi.pjb.model.EligibleSaleInvoiceItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
 * JDBC implementation of CustomerPaymentAllocationDAO managing the `customer_payment_allocations` table.
 */
public class CustomerPaymentAllocationDAOImpl implements CustomerPaymentAllocationDAO {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentAllocationDAOImpl.class.getName());

    @Override
    public void saveAll(Connection conn, Long paymentId, List<CustomerPaymentAllocation> allocations) {
        if (paymentId == null || allocations == null || allocations.isEmpty()) {
            return;
        }

        String sql = "INSERT INTO customer_payment_allocations (receipt_id, sale_id, allocated_amount) " +
                     "VALUES (?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (CustomerPaymentAllocation alloc : allocations) {
                if (alloc == null || alloc.getAllocatedAmount() == null || alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                ps.setLong(1, paymentId);
                ps.setLong(2, alloc.getSaleId());
                ps.setBigDecimal(3, alloc.getAllocatedAmount().setScale(2, RoundingMode.HALF_UP));
                ps.addBatch();
            }

            int[] results = ps.executeBatch();
            LOGGER.info("Saved " + results.length + " payment allocations for customer payment ID: " + paymentId);

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error inserting payment allocations for payment ID " + paymentId + ": " + e.getMessage(), e);
            throw new AppException("Failed to insert customer payment allocations: " + e.getMessage(), e);
        }
    }

    @Override
    public List<CustomerPaymentAllocation> findByPaymentId(Long paymentId) {
        List<CustomerPaymentAllocation> list = new ArrayList<>();
        if (paymentId == null) {
            return list;
        }

        String sql = "SELECT cpa.allocation_id, cpa.receipt_id, cpa.sale_id, cpa.allocated_amount, " +
                     "       cs.invoice_no, cs.sale_date, cs.net_total " +
                     "FROM customer_payment_allocations cpa " +
                     "JOIN customer_sales cs ON cpa.sale_id = cs.sale_id " +
                     "WHERE cpa.receipt_id = ? " +
                     "ORDER BY cpa.allocation_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, paymentId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CustomerPaymentAllocation alloc = new CustomerPaymentAllocation();
                    alloc.setAllocationId(rs.getLong("allocation_id"));
                    alloc.setPaymentId(rs.getLong("receipt_id"));
                    alloc.setSaleId(rs.getLong("sale_id"));
                    alloc.setAllocatedAmount(rs.getBigDecimal("allocated_amount"));

                    alloc.setInvoiceNo(rs.getString("invoice_no"));
                    Date saleDate = rs.getDate("sale_date");
                    alloc.setSaleDate(saleDate != null ? saleDate.toLocalDate() : LocalDate.now());
                    alloc.setInvoiceNetTotal(rs.getBigDecimal("net_total"));

                    list.add(alloc);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding allocations for payment ID: " + paymentId, e);
            throw new AppException("Failed to find allocations for customer payment", e);
        }

        return list;
    }

    @Override
    public List<CustomerPaymentAllocation> findBySaleId(Long saleId) {
        List<CustomerPaymentAllocation> list = new ArrayList<>();
        if (saleId == null) {
            return list;
        }

        String sql = "SELECT cpa.allocation_id, cpa.receipt_id, cpa.sale_id, cpa.allocated_amount, " +
                     "       cr.receipt_number, cr.receipt_date, cr.payment_mode " +
                     "FROM customer_payment_allocations cpa " +
                     "JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "WHERE cpa.sale_id = ? AND cr.status = 'ACTIVE' " +
                     "ORDER BY cr.receipt_date ASC, cpa.allocation_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, saleId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CustomerPaymentAllocation alloc = new CustomerPaymentAllocation();
                    alloc.setAllocationId(rs.getLong("allocation_id"));
                    alloc.setPaymentId(rs.getLong("receipt_id"));
                    alloc.setSaleId(rs.getLong("sale_id"));
                    alloc.setAllocatedAmount(rs.getBigDecimal("allocated_amount"));

                    list.add(alloc);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding allocations for sale ID: " + saleId, e);
            throw new AppException("Failed to find allocations for sale", e);
        }

        return list;
    }

    @Override
    public BigDecimal getTotalAllocatedForSale(Connection conn, Long saleId) {
        if (saleId == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        String sql = "SELECT COALESCE(SUM(cpa.allocated_amount), 0.00) " +
                     "FROM customer_payment_allocations cpa " +
                     "JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "WHERE cpa.sale_id = ? AND cr.status = 'ACTIVE'";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal val = rs.getBigDecimal(1);
                    return val != null ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error querying total allocated for sale ID " + saleId + ": " + e.getMessage(), e);
            throw new AppException("Failed to query total allocated for sale", e);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getTotalAllocatedForSale(Long saleId) {
        if (saleId == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        try (Connection conn = DatabaseConfig.getConnection()) {
            return getTotalAllocatedForSale(conn, saleId);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error acquiring connection for sale allocation query: " + e.getMessage(), e);
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
    }

    @Override
    public List<EligibleSaleInvoiceItem> getEligibleInvoicesForCustomer(Long customerId) {
        List<EligibleSaleInvoiceItem> list = new ArrayList<>();
        if (customerId == null) {
            return list;
        }

        String sql = "SELECT cs.sale_id, cs.invoice_no, cs.sale_date, cs.net_total, " +
                     "       COALESCE(pa.allocated, 0.00) AS already_allocated " +
                     "FROM customer_sales cs " +
                     "LEFT JOIN (" +
                     "    SELECT cpa.sale_id, SUM(cpa.allocated_amount) AS allocated " +
                     "    FROM customer_payment_allocations cpa " +
                     "    JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "    WHERE cr.status = 'ACTIVE' " +
                     "    GROUP BY cpa.sale_id" +
                     ") pa ON cs.sale_id = pa.sale_id " +
                     "WHERE cs.customer_id = ? AND cs.status = 'FINALIZED' " +
                     "  AND (cs.net_total - COALESCE(pa.allocated, 0.00)) > 0 " +
                     "ORDER BY cs.sale_date ASC, cs.sale_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long saleId = rs.getLong("sale_id");
                    String invoiceNo = rs.getString("invoice_no");
                    Date saleDate = rs.getDate("sale_date");
                    LocalDate date = (saleDate != null) ? saleDate.toLocalDate() : LocalDate.now();
                    BigDecimal netTotal = rs.getBigDecimal("net_total");
                    BigDecimal alreadyAllocated = rs.getBigDecimal("already_allocated");

                    list.add(new EligibleSaleInvoiceItem(saleId, invoiceNo, date, netTotal, alreadyAllocated));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error retrieving eligible sale invoices for Customer ID: " + customerId, e);
            throw new AppException("Failed to retrieve eligible sale invoices for customer", e);
        }

        return list;
    }

    @Override
    public BigDecimal getTotalAllocatedForCustomer(Long customerId) {
        if (customerId == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        String sql = "SELECT COALESCE(SUM(cpa.allocated_amount), 0.00) " +
                     "FROM customer_payment_allocations cpa " +
                     "JOIN customer_receipts cr ON cpa.receipt_id = cr.receipt_id " +
                     "WHERE cr.customer_id = ? AND cr.status = 'ACTIVE'";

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
            LOGGER.log(Level.SEVERE, "Error querying total allocated for customer ID " + customerId + ": " + e.getMessage(), e);
        }

        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}

