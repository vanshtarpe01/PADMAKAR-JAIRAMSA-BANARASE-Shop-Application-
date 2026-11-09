package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.CustomerPaymentAllocation;
import com.bajimandi.pjb.model.EligibleSaleInvoiceItem;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;

/**
 * Data Access Object interface for Customer Payment Allocations (`customer_payment_allocations` table).
 */
public interface CustomerPaymentAllocationDAO {

    /**
     * Batch inserts allocations for a customer payment inside an active transaction.
     *
     * @param conn        Active JDBC connection.
     * @param paymentId   Receipt ID.
     * @param allocations List of allocations to insert.
     */
    void saveAll(Connection conn, Long paymentId, List<CustomerPaymentAllocation> allocations);

    /**
     * Retrieves all allocations recorded under a specific customer payment.
     *
     * @param paymentId Receipt ID.
     * @return List of CustomerPaymentAllocation objects with joined invoice details.
     */
    List<CustomerPaymentAllocation> findByPaymentId(Long paymentId);

    /**
     * Retrieves all allocations recorded against a specific sale invoice.
     *
     * @param saleId Customer sale ID.
     * @return List of CustomerPaymentAllocation objects.
     */
    List<CustomerPaymentAllocation> findBySaleId(Long saleId);

    /**
     * Returns the total valid allocated amount for a sale invoice inside an active transaction.
     * Excludes allocations belonging to reversed payments.
     *
     * @param conn   Active JDBC connection.
     * @param saleId Sale invoice ID.
     * @return Total active allocated BigDecimal.
     */
    BigDecimal getTotalAllocatedForSale(Connection conn, Long saleId);

    /**
     * Returns the total valid allocated amount for a sale invoice.
     * Excludes allocations belonging to reversed payments.
     *
     * @param saleId Sale invoice ID.
     * @return Total active allocated BigDecimal.
     */
    BigDecimal getTotalAllocatedForSale(Long saleId);

    /**
     * Retrieves all eligible finalized customer sales with pending balance > 0 for a customer.
     *
     * @param customerId Target customer ID.
     * @return List of EligibleSaleInvoiceItem objects sorted by sale date ASC.
     */
    List<EligibleSaleInvoiceItem> getEligibleInvoicesForCustomer(Long customerId);

    /**
     * Returns total valid allocations across all invoices for a customer.
     * Excludes allocations belonging to reversed payments.
     *
     * @param customerId Customer ID.
     * @return Total allocated amount.
     */
    BigDecimal getTotalAllocatedForCustomer(Long customerId);
}

