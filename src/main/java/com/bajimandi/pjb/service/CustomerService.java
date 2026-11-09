package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.CustomerDao;
import com.bajimandi.pjb.dao.CustomerDaoImpl;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerActivityItem;
import com.bajimandi.pjb.model.CustomerFinancialSummary;
import com.bajimandi.pjb.validation.CustomerValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing Customer business logic, validations, duplicate detection,
 * credit limits, financial summaries, and audit trail generation.
 */
public class CustomerService {

    private static final Logger LOGGER = Logger.getLogger(CustomerService.class.getName());
    private static final String MODULE_NAME = "CUSTOMER_MANAGEMENT";

    private static final CustomerService INSTANCE = new CustomerService();

    private final CustomerDao customerDao;
    private final AuditLogDAO auditLogDAO;

    public static CustomerService getInstance() {
        return INSTANCE;
    }

    public CustomerService() {
        this(new CustomerDaoImpl(), new AuditLogDAOImpl());
    }

    public CustomerService(CustomerDao customerDao, AuditLogDAO auditLogDAO) {
        this.customerDao = customerDao;
        this.auditLogDAO = auditLogDAO;
    }

    /**
     * Registers a new customer after input validation and logs audit records.
     *
     * @param customer The customer entity to save.
     * @return Saved customer with generated customer_id.
     */
    public Customer registerCustomer(Customer customer) {
        ValidationResult validation = CustomerValidator.validate(customer);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        // Save customer
        Customer saved = customerDao.save(customer);

        // Audit log: CUSTOMER_CREATED
        Long currentUserId = UserSession.getInstance().getUserId();
        auditLogDAO.logEvent(currentUserId, "CUSTOMER_CREATED", MODULE_NAME,
                String.valueOf(saved.getId()),
                String.format("Registered customer '%s' (%s) with opening balance: ₹ %.2f",
                        saved.getName(), saved.getCustomerCode(), saved.getOpeningBalance().doubleValue()));

        // Audit log: CUSTOMER_OPENING_BALANCE_SET (if opening balance > 0)
        if (saved.getOpeningBalance() != null && saved.getOpeningBalance().compareTo(BigDecimal.ZERO) > 0) {
            auditLogDAO.logEvent(currentUserId, "CUSTOMER_OPENING_BALANCE_SET", MODULE_NAME,
                    String.valueOf(saved.getId()),
                    String.format("Initial opening outstanding balance set to ₹ %.2f (Date: %s)",
                            saved.getOpeningBalance().doubleValue(), saved.getFormattedOpeningBalanceDate()));
        }

        // Audit log: CUSTOMER_CREDIT_LIMIT_CHANGED (if credit limit is configured)
        if (saved.getCreditLimit() != null) {
            auditLogDAO.logEvent(currentUserId, "CUSTOMER_CREDIT_LIMIT_CHANGED", MODULE_NAME,
                    String.valueOf(saved.getId()),
                    String.format("Initial credit limit configured: ₹ %.2f", saved.getCreditLimit().doubleValue()));
        }

        LOGGER.info("Customer registered successfully: " + saved.getName() + " (ID: " + saved.getId() + ")");
        return saved;
    }

    /**
     * Updates an existing customer's information, detects credit limit and opening balance changes,
     * and writes structured audit logs.
     *
     * @param customer The updated customer entity.
     * @return true if updated successfully.
     */
    public boolean updateCustomer(Customer customer) {
        if (customer == null || customer.getId() == null) {
            throw new IllegalArgumentException("Customer and customer ID cannot be null for update");
        }

        ValidationResult validation = CustomerValidator.validate(customer);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        Optional<Customer> existingOpt = customerDao.findById(customer.getId());
        if (existingOpt.isEmpty()) {
            throw new IllegalArgumentException("Customer not found with ID: " + customer.getId());
        }
        Customer existing = existingOpt.get();

        boolean updated = customerDao.update(customer);
        if (updated) {
            Long currentUserId = UserSession.getInstance().getUserId();

            // Check if credit limit changed
            BigDecimal oldLimit = existing.getCreditLimit();
            BigDecimal newLimit = customer.getCreditLimit();
            if (!Objects.equals(oldLimit, newLimit)) {
                String oldStr = oldLimit != null ? "₹ " + oldLimit : "None";
                String newStr = newLimit != null ? "₹ " + newLimit : "None";
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_CREDIT_LIMIT_CHANGED", MODULE_NAME,
                        String.valueOf(customer.getId()),
                        String.format("Credit limit changed from %s to %s for %s", oldStr, newStr, customer.getName()));
            }

            // Check if opening balance changed
            BigDecimal oldOpening = existing.getOpeningBalance();
            BigDecimal newOpening = customer.getOpeningBalance();
            if (oldOpening.compareTo(newOpening) != 0) {
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_OPENING_BALANCE_SET", MODULE_NAME,
                        String.valueOf(customer.getId()),
                        String.format("Opening balance corrected from ₹ %.2f to ₹ %.2f for %s",
                                oldOpening.doubleValue(), newOpening.doubleValue(), customer.getName()));
            }

            // General update audit
            auditLogDAO.logEvent(currentUserId, "CUSTOMER_UPDATED", MODULE_NAME,
                    String.valueOf(customer.getId()),
                    "Updated profile details for customer '" + customer.getName() + "'");
        }

        return updated;
    }

    /**
     * Deactivates a customer account. Preserves all historical transactions.
     *
     * @param customerId Target customer ID.
     * @return true if status was updated.
     */
    public boolean deactivateCustomer(Long customerId) {
        Optional<Customer> existingOpt = customerDao.findById(customerId);
        if (existingOpt.isEmpty()) {
            throw new IllegalArgumentException("Customer not found with ID: " + customerId);
        }

        boolean updated = customerDao.updateStatus(customerId, "INACTIVE");
        if (updated) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "CUSTOMER_DEACTIVATED", MODULE_NAME,
                    String.valueOf(customerId),
                    "Deactivated customer account: " + existingOpt.get().getName());
        }
        return updated;
    }

    /**
     * Reactivates an inactive customer account.
     *
     * @param customerId Target customer ID.
     * @return true if status was updated.
     */
    public boolean reactivateCustomer(Long customerId) {
        Optional<Customer> existingOpt = customerDao.findById(customerId);
        if (existingOpt.isEmpty()) {
            throw new IllegalArgumentException("Customer not found with ID: " + customerId);
        }

        boolean updated = customerDao.updateStatus(customerId, "ACTIVE");
        if (updated) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "CUSTOMER_REACTIVATED", MODULE_NAME,
                    String.valueOf(customerId),
                    "Reactivated customer account: " + existingOpt.get().getName());
        }
        return updated;
    }

    /**
     * Checks if a new sale amount will exceed the customer's configured credit limit.
     *
     * @param customerId    Target customer ID.
     * @param newSaleAmount Proposed produce sale net amount.
     * @return true if allowed without warning; false if limit is configured and exceeded.
     */
    public boolean isSaleAllowedUnderCreditLimit(Long customerId, BigDecimal newSaleAmount) {
        CustomerFinancialSummary summary = customerDao.getFinancialSummary(customerId);
        if (!summary.hasCreditLimit()) {
            return true; // No configured limit
        }

        BigDecimal saleAmt = (newSaleAmount != null) ? newSaleAmount : BigDecimal.ZERO;
        BigDecimal projectedOutstanding = summary.getOutstandingBalance().add(saleAmt);
        return projectedOutstanding.compareTo(summary.getCreditLimit()) <= 0;
    }

    /**
     * Calculates projected outstanding for a prospective sale.
     *
     * @param customerId    Target customer ID.
     * @param newSaleAmount Proposed produce sale net amount.
     * @return Projected outstanding balance.
     */
    public BigDecimal getProjectedOutstanding(Long customerId, BigDecimal newSaleAmount) {
        CustomerFinancialSummary summary = customerDao.getFinancialSummary(customerId);
        BigDecimal saleAmt = (newSaleAmount != null) ? newSaleAmount : BigDecimal.ZERO;
        return summary.getOutstandingBalance().add(saleAmt).setScale(2, RoundingMode.HALF_UP);
    }

    public List<Customer> searchCustomers(String query, String statusFilter, String balanceFilter,
                                         String sortBy, int offset, int limit) {
        return customerDao.search(query, statusFilter, balanceFilter, sortBy, offset, limit);
    }

    public int countFiltered(String query, String statusFilter, String balanceFilter) {
        return customerDao.countFiltered(query, statusFilter, balanceFilter);
    }

    public Optional<Customer> getCustomerById(Long customerId) {
        return customerDao.findById(customerId);
    }

    public List<Customer> getAllActiveCustomers() {
        return customerDao.findAllActive();
    }

    public List<Customer> getActiveCustomers() {
        return customerDao.findAllActive();
    }

    public List<Customer> getAllCustomers() {
        return customerDao.findAll();
    }

    public List<Customer> findDuplicates(String name, String mobile, Long excludeCustomerId) {
        return customerDao.findDuplicates(name, mobile, excludeCustomerId);
    }

    public CustomerFinancialSummary getFinancialSummary(Long customerId) {
        return customerDao.getFinancialSummary(customerId);
    }

    public List<CustomerActivityItem> getRecentActivities(Long customerId, int limit) {
        return customerDao.getRecentActivities(customerId, limit);
    }

    public boolean hasFinancialHistory(Long customerId) {
        return customerDao.hasSalesOrReceipts(customerId);
    }
}

