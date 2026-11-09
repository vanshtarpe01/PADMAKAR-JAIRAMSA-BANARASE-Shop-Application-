package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.CustomerSale;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for `customer_sales`.
 */
public interface CustomerSaleDAO {

    Optional<CustomerSale> findById(Long saleId);

    Optional<CustomerSale> findByIdForUpdate(Connection conn, Long saleId) throws SQLException;

    Optional<CustomerSale> findByInvoiceNo(String invoiceNo);

    String generateNextInvoiceNo(Connection conn) throws SQLException;

    CustomerSale save(Connection conn, CustomerSale sale) throws SQLException;

    boolean update(Connection conn, CustomerSale sale) throws SQLException;

    boolean updateStatus(Connection conn, Long saleId, String status, LocalDateTime finalizedAt) throws SQLException;

    boolean updateNotes(Connection conn, Long saleId, String notes) throws SQLException;

    boolean deleteDraft(Connection conn, Long saleId) throws SQLException;

    List<CustomerSale> search(String query, Long customerId, String statusFilter,
                             LocalDate fromDate, LocalDate toDate, String sortBy,
                             int offset, int limit);

    int countFiltered(String query, Long customerId, String statusFilter,
                      LocalDate fromDate, LocalDate toDate);

    BigDecimal getTotalAllocatedReceipts(Long saleId);

    boolean hasPaymentAllocations(Long saleId);

    BigDecimal getTodayFinalizedSalesTotal();

    int getTodayFinalizedSalesCount();

    int getDraftSalesCount();
}

