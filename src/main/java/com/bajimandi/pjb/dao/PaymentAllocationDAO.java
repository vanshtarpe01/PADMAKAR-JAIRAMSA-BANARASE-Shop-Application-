package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.EligibleBillItem;
import com.bajimandi.pjb.model.PaymentAllocation;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;

/**
 * Data Access Object interface for Farmer Payment Allocations (`payment_allocations` table).
 */
public interface PaymentAllocationDAO {

    void saveAll(Connection conn, Long paymentId, List<PaymentAllocation> allocations);

    List<PaymentAllocation> findByPaymentId(Long paymentId);

    List<PaymentAllocation> findByBillId(Long billId);

    BigDecimal getTotalAllocatedForBill(Connection conn, Long billId);

    List<EligibleBillItem> getEligibleBillsForFarmer(Long farmerId);

    BigDecimal getTotalAllocatedForFarmer(Long farmerId);
}

