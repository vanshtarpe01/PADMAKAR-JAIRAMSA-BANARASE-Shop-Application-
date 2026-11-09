package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.FarmerPayment;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for Farmer Payments (`payments` table).
 */
public interface FarmerPaymentDAO {

    FarmerPayment save(Connection conn, FarmerPayment payment);

    Optional<FarmerPayment> findById(Long paymentId);

    List<FarmerPayment> search(String query, Long farmerId, String paymentMode,
                               LocalDate fromDate, LocalDate toDate, String sortBy);

    BigDecimal getTotalPaymentsAmount();

    BigDecimal getTodayPaymentsAmount();

    BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate);

    boolean hasPaymentsForFarmer(Long farmerId);
}

