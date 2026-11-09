package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.FarmerBill;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for Farmer Bills (`bills` table).
 */
public interface FarmerBillDAO {

    Optional<FarmerBill> findById(Long billId);

    Optional<FarmerBill> findByIdForUpdate(Connection conn, Long billId);

    Optional<FarmerBill> findByBillNo(String billNo);

    List<FarmerBill> search(String query, Long farmerId, String statusFilter,
                            LocalDate fromDate, LocalDate toDate, String sortBy);

    boolean existsByBillNo(String billNo, Long excludeBillId);

    FarmerBill save(Connection conn, FarmerBill bill);

    boolean update(Connection conn, FarmerBill bill);

    boolean updateStatus(Connection conn, Long billId, String status, LocalDateTime finalizedAt);

    boolean delete(Connection conn, Long billId);

    boolean hasAllocatedPayments(Long billId);

    BigDecimal getAllocatedPaymentAmount(Long billId);

    long getNextSequence(Connection conn, String prefix, String yearMonth);
}

