package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.EligibleBillItem;
import com.bajimandi.pjb.model.PaymentAllocation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of PaymentAllocationDAO.
 */
public class PaymentAllocationDAOImpl implements PaymentAllocationDAO {

    private static final Logger LOGGER = Logger.getLogger(PaymentAllocationDAOImpl.class.getName());

    @Override
    public void saveAll(Connection conn, Long paymentId, List<PaymentAllocation> allocations) {
        if (conn == null || paymentId == null || allocations == null || allocations.isEmpty()) {
            return;
        }

        String sql = "INSERT INTO payment_allocations (payment_id, bill_id, allocated_amount) VALUES (?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (PaymentAllocation alloc : allocations) {
                if (alloc != null && alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
                    ps.setLong(1, paymentId);
                    ps.setLong(2, alloc.getBillId());
                    ps.setBigDecimal(3, alloc.getAllocatedAmount().setScale(2, RoundingMode.HALF_UP));
                    ps.addBatch();
                }
            }

            ps.executeBatch();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                int index = 0;
                while (rs.next() && index < allocations.size()) {
                    while (index < allocations.size() &&
                           allocations.get(index).getAllocatedAmount().compareTo(BigDecimal.ZERO) <= 0) {
                        index++;
                    }
                    if (index < allocations.size()) {
                        allocations.get(index).setAllocationId(rs.getLong(1));
                        allocations.get(index).setPaymentId(paymentId);
                        index++;
                    }
                }
            }

            LOGGER.fine("Batch inserted payment allocations for Payment ID: " + paymentId);

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error inserting payment allocations for Payment ID " + paymentId + ": " + e.getMessage(), e);
            throw new AppException("Failed to save payment allocations: " + e.getMessage(), e);
        }
    }

    @Override
    public List<PaymentAllocation> findByPaymentId(Long paymentId) {
        List<PaymentAllocation> list = new ArrayList<>();
        if (paymentId == null) {
            return list;
        }

        String sql = "SELECT pa.allocation_id, pa.payment_id, pa.bill_id, pa.allocated_amount, " +
                     "       b.bill_no, b.bill_date, b.net_payable " +
                     "FROM payment_allocations pa " +
                     "JOIN bills b ON pa.bill_id = b.bill_id " +
                     "WHERE pa.payment_id = ? " +
                     "ORDER BY pa.allocation_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, paymentId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PaymentAllocation alloc = new PaymentAllocation();
                    alloc.setAllocationId(rs.getLong("allocation_id"));
                    alloc.setPaymentId(rs.getLong("payment_id"));
                    alloc.setBillId(rs.getLong("bill_id"));
                    alloc.setAllocatedAmount(rs.getBigDecimal("allocated_amount"));
                    alloc.setBillNo(rs.getString("bill_no"));

                    Date bDate = rs.getDate("bill_date");
                    if (bDate != null) {
                        alloc.setBillDate(bDate.toLocalDate());
                    }
                    alloc.setBillNetPayable(rs.getBigDecimal("net_payable"));

                    list.add(alloc);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error retrieving allocations for Payment ID: " + paymentId, e);
            throw new AppException("Failed to retrieve payment allocations", e);
        }

        return list;
    }

    @Override
    public List<PaymentAllocation> findByBillId(Long billId) {
        List<PaymentAllocation> list = new ArrayList<>();
        if (billId == null) {
            return list;
        }

        String sql = "SELECT pa.allocation_id, pa.payment_id, pa.bill_id, pa.allocated_amount " +
                     "FROM payment_allocations pa " +
                     "WHERE pa.bill_id = ? " +
                     "ORDER BY pa.allocation_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, billId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PaymentAllocation alloc = new PaymentAllocation();
                    alloc.setAllocationId(rs.getLong("allocation_id"));
                    alloc.setPaymentId(rs.getLong("payment_id"));
                    alloc.setBillId(rs.getLong("bill_id"));
                    alloc.setAllocatedAmount(rs.getBigDecimal("allocated_amount"));
                    list.add(alloc);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error retrieving allocations for Bill ID: " + billId, e);
            throw new AppException("Failed to retrieve allocations for bill", e);
        }

        return list;
    }

    @Override
    public BigDecimal getTotalAllocatedForBill(Connection conn, Long billId) {
        if (billId == null) {
            return BigDecimal.ZERO;
        }

        String sql = "SELECT COALESCE(SUM(allocated_amount), 0) FROM payment_allocations WHERE bill_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal total = rs.getBigDecimal(1);
                    return total != null ? total : BigDecimal.ZERO;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error getting total allocated for Bill ID: " + billId, e);
            throw new AppException("Failed to check allocated amount for bill", e);
        }

        return BigDecimal.ZERO;
    }

    @Override
    public List<EligibleBillItem> getEligibleBillsForFarmer(Long farmerId) {
        List<EligibleBillItem> list = new ArrayList<>();
        if (farmerId == null) {
            return list;
        }

        String sql = "SELECT b.bill_id, b.bill_no, b.bill_date, b.net_payable, " +
                     "       COALESCE(pa.allocated, 0) AS already_allocated " +
                     "FROM bills b " +
                     "LEFT JOIN (" +
                     "    SELECT bill_id, SUM(allocated_amount) AS allocated " +
                     "    FROM payment_allocations " +
                     "    GROUP BY bill_id" +
                     ") pa ON b.bill_id = pa.bill_id " +
                     "WHERE b.farmer_id = ? AND b.status = 'FINALIZED' " +
                     "  AND (b.net_payable - COALESCE(pa.allocated, 0)) > 0 " +
                     "ORDER BY b.bill_date ASC, b.bill_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, farmerId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Long billId = rs.getLong("bill_id");
                    String billNo = rs.getString("bill_no");
                    LocalDate date = rs.getDate("bill_date").toLocalDate();
                    BigDecimal netPayable = rs.getBigDecimal("net_payable");
                    BigDecimal alreadyAllocated = rs.getBigDecimal("already_allocated");

                    list.add(new EligibleBillItem(billId, billNo, date, netPayable, alreadyAllocated));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error retrieving eligible bills for Farmer ID: " + farmerId, e);
            throw new AppException("Failed to retrieve eligible bills for farmer", e);
        }

        return list;
    }

    @Override
    public BigDecimal getTotalAllocatedForFarmer(Long farmerId) {
        if (farmerId == null) {
            return BigDecimal.ZERO;
        }

        String sql = "SELECT COALESCE(SUM(pa.allocated_amount), 0) " +
                     "FROM payment_allocations pa " +
                     "JOIN payments p ON pa.payment_id = p.payment_id " +
                     "WHERE p.farmer_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, farmerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    BigDecimal total = rs.getBigDecimal(1);
                    return total != null ? total : BigDecimal.ZERO;
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error calculating total allocated for farmer: " + farmerId, e);
        }

        return BigDecimal.ZERO;
    }
}
