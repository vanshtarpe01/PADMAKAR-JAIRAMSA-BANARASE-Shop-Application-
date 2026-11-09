package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerActivityItem;
import com.bajimandi.pjb.model.CustomerFinancialSummary;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for Customer / Buyer entities.
 * Maps directly to the `customers` database table in `bajimandi_db`.
 */
public interface CustomerDao {

    Optional<Customer> findById(Long id);

    Optional<Customer> findByCode(String customerCode);

    List<Customer> findAll();

    List<Customer> findAllActive();

    List<Customer> search(String query);

    List<Customer> search(String query, String statusFilter, String balanceFilter, String sortBy, int offset, int limit);

    int countFiltered(String query, String statusFilter, String balanceFilter);

    String generateNextCustomerCode();

    Customer save(Customer customer);

    boolean update(Customer customer);

    boolean updateStatus(Long customerId, String status);

    boolean hasSalesOrReceipts(Long customerId);

    List<Customer> findDuplicates(String name, String mobile, Long excludeCustomerId);

    CustomerFinancialSummary getFinancialSummary(Long customerId);

    List<CustomerActivityItem> getRecentActivities(Long customerId, int limit);

    // Backward-compatibility methods
    boolean updateBalance(Long customerId, BigDecimal newBalance);

    boolean adjustBalance(Long customerId, BigDecimal delta);

    boolean softDelete(Long id);
}
