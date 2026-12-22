package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.validation.CustomerPaymentValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing internal Customer Payments and Invoice Allocations.
 * Handles manual allocation, concurrency protection, transactional consistency,
 * strict validation, customer advance retention, and controlled payment reversals.
 */
public class CustomerPaymentService {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentService.class.getName());
    private static final String MODULE_NAME = "CUSTOMER_PAYMENT_MANAGEMENT";
    private static final CustomerPaymentService INSTANCE = new CustomerPaymentService();

    private final CustomerPaymentDAO paymentDAO;
    private final CustomerPaymentAllocationDAO allocationDAO;
    private final CustomerDao customerDao;
    private final CustomerSaleDAO customerSaleDAO;
    private final AuditLogDAO auditLogDAO;
    private final ConnectionSupplier connectionSupplier;

    public static CustomerPaymentService getInstance() {
        return INSTANCE;
    }

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    public CustomerPaymentService() {
        this(new CustomerPaymentDAOImpl(), new CustomerPaymentAllocationDAOImpl(),
             new CustomerDaoImpl(), new CustomerSaleDAOImpl(), new AuditLogDAOImpl(),
             DatabaseConfig::getConnection);
    }

    public CustomerPaymentService(CustomerPaymentDAO paymentDAO, CustomerPaymentAllocationDAO allocationDAO,
                                  CustomerDao customerDao, CustomerSaleDAO customerSaleDAO,
                                  AuditLogDAO auditLogDAO) {
        this(paymentDAO, allocationDAO, customerDao, customerSaleDAO, auditLogDAO, DatabaseConfig::getConnection);
    }

    public CustomerPaymentService(CustomerPaymentDAO paymentDAO, CustomerPaymentAllocationDAO allocationDAO,
                                  CustomerDao customerDao, CustomerSaleDAO customerSaleDAO,
                                  AuditLogDAO auditLogDAO, ConnectionSupplier connectionSupplier) {
        this.paymentDAO = paymentDAO;
        this.allocationDAO = allocationDAO;
        this.customerDao = customerDao;
        this.customerSaleDAO = customerSaleDAO;
        this.auditLogDAO = auditLogDAO;
        this.connectionSupplier = (connectionSupplier != null) ? connectionSupplier : DatabaseConfig::getConnection;
    }

    /**
     * Records an internal customer payment with manual invoice allocations transactionally.
     * Uses row-level locks on affected sales inside the JDBC transaction to prevent
     * concurrent over-allocation.
     *
     * @param payment The customer payment and allocation details.
     * @return Saved payment with generated ID and audit recorded.
     */
    public CustomerPayment recordPayment(CustomerPayment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Customer payment cannot be null.");
        }

        // 1. Validate payment fields
        ValidationResult validation = CustomerPaymentValidator.validatePayment(payment);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Customer payment validation failed: " + validation.getAllErrorsJoined());
        }

        // 2. Validate customer exists and is active
        Optional<Customer> customerOpt = customerDao.findById(payment.getCustomerId());
        if (customerOpt.isEmpty()) {
            throw new IllegalArgumentException("Customer not found with ID: " + payment.getCustomerId());
        }
        Customer customer = customerOpt.get();
        if (!customer.isActive()) {
            throw new IllegalStateException("Cannot record payment for inactive customer: " + customer.getName() + " (" + customer.getCustomerCode() + ").");
        }

        payment.setCustomerName(customer.getName());
        payment.setCustomerBusiness(customer.getBusinessName());
        payment.setCustomerVillage(customer.getVillage());
        payment.setCustomerMobile(customer.getMobile());

        // 3. Filter allocations with positive amounts
        List<CustomerPaymentAllocation> validAllocations = new ArrayList<>();
        if (payment.getAllocations() != null) {
            for (CustomerPaymentAllocation alloc : payment.getAllocations()) {
                if (alloc != null && alloc.getAllocatedAmount() != null && alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
                    validAllocations.add(alloc);
                }
            }
        }

        // 4. Atomic Transaction with Concurrency Row-Locking
        try (Connection conn = connectionSupplier.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                BigDecimal totalAllocatedInTx = BigDecimal.ZERO;

                // Concurrency & limit checks per invoice
                for (CustomerPaymentAllocation alloc : validAllocations) {
                    Long saleId = alloc.getSaleId();

                    // Lock the sale record with FOR UPDATE via DAO
                    Optional<CustomerSale> lockedSaleOpt = customerSaleDAO.findByIdForUpdate(conn, saleId);
                    if (lockedSaleOpt.isEmpty()) {
                        throw new IllegalArgumentException("Sale invoice not found with ID: " + saleId);
                    }

                    CustomerSale lockedSale = lockedSaleOpt.get();
                    String invoiceNo = lockedSale.getInvoiceNo();
                    Long saleCustomerId = lockedSale.getCustomerId();
                    BigDecimal netTotal = lockedSale.getNetTotal();
                    String status = lockedSale.getStatus();

                    // Check invoice belongs to the selected customer
                    if (!Objects.equals(saleCustomerId, payment.getCustomerId())) {
                        throw new IllegalStateException("Invoice #" + invoiceNo + " does not belong to customer " + customer.getName() + ".");
                    }

                    // Check invoice is FINALIZED
                    if (!"FINALIZED".equalsIgnoreCase(status)) {
                        throw new IllegalStateException("Cannot allocate payment to Invoice #" + invoiceNo + " because its status is " + status + ".");
                    }

                    // Recheck total currently allocated to this invoice inside locked transaction
                    BigDecimal currentAllocated = allocationDAO.getTotalAllocatedForSale(conn, saleId);
                    BigDecimal remaining = netTotal.subtract(currentAllocated).max(BigDecimal.ZERO);

                    if (alloc.getAllocatedAmount().compareTo(remaining) > 0) {
                        String msg = String.format("Allocation of ₹ %.2f exceeds remaining balance of ₹ %.2f for Invoice #%s.",
                                alloc.getAllocatedAmount().doubleValue(), remaining.doubleValue(), invoiceNo);
                        throw new IllegalStateException(msg);
                    }

                    alloc.setInvoiceNo(invoiceNo);
                    alloc.setInvoiceNetTotal(netTotal);
                    alloc.setInvoiceAlreadyAllocated(currentAllocated);

                    totalAllocatedInTx = totalAllocatedInTx.add(alloc.getAllocatedAmount());
                }

                // Verify total allocations do not exceed payment amount
                if (totalAllocatedInTx.compareTo(payment.getAmount()) > 0) {
                    throw new IllegalStateException(String.format("Total allocations (₹ %.2f) exceed payment amount (₹ %.2f).",
                            totalAllocatedInTx.doubleValue(), payment.getAmount().doubleValue()));
                }

                // 5. Insert payment record
                paymentDAO.save(conn, payment);

                // 6. Insert allocations
                if (!validAllocations.isEmpty()) {
                    allocationDAO.saveAll(conn, payment.getPaymentId(), validAllocations);
                }
                payment.setAllocations(validAllocations);

                // 7. Audit Logging
                conn.commit();

                Long currentUserId = UserSession.getInstance().getUserId();
                BigDecimal unallocatedAdvance = payment.getUnallocatedAdvance();

                String auditJson = String.format("{\"paymentId\":%d,\"customerId\":%d,\"amount\":%.2f,\"mode\":\"%s\",\"allocated\":%.2f,\"advance\":%.2f}",
                        payment.getPaymentId(), payment.getCustomerId(), payment.getAmount().doubleValue(),
                        payment.getPaymentMode(), totalAllocatedInTx.doubleValue(), unallocatedAdvance.doubleValue());

                auditLogDAO.log(new AuditLog(currentUserId, "CUSTOMER_PAYMENT_CREATED", MODULE_NAME,
                        String.valueOf(payment.getPaymentId()), null, auditJson,
                        String.format("Recorded payment of ₹ %.2f from customer %s (%s) via %s. Allocated: ₹ %.2f, Advance: ₹ %.2f",
                                payment.getAmount().doubleValue(), customer.getName(), customer.getCustomerCode(),
                                payment.getPaymentMode(), totalAllocatedInTx.doubleValue(), unallocatedAdvance.doubleValue())));

                if (!validAllocations.isEmpty()) {
                    auditLogDAO.log(new AuditLog(currentUserId, "CUSTOMER_PAYMENT_ALLOCATED", MODULE_NAME,
                            String.valueOf(payment.getPaymentId()), null,
                            String.format("{\"allocationsCount\":%d,\"totalAllocated\":%.2f}", validAllocations.size(), totalAllocatedInTx.doubleValue()),
                            String.format("Allocated ₹ %.2f across %d finalized invoice(s) for Payment ID %d",
                                    totalAllocatedInTx.doubleValue(), validAllocations.size(), payment.getPaymentId())));
                }

                LOGGER.info("Customer payment saved and committed successfully: ID " + payment.getPaymentId());
                return payment;

            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed recording customer payment, transaction rolled back: " + e.getMessage(), e);
                if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                }
                throw new AppException("Failed to record customer payment: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database connection error while recording customer payment: " + e.getMessage(), e);
            throw new AppException("Database error while recording customer payment", e);
        }
    }

    /**
     * Performs a controlled reversal of a recorded payment.
     * Preserves original payment history, marks status as REVERSED, records reason,
     * and re-establishes invoice pending balances.
     *
     * @param paymentId Payment ID to reverse.
     * @param userId    User requesting reversal.
     * @param reason    Mandatory reversal explanation.
     * @return true if successfully reversed.
     */
    public boolean reversePayment(Long paymentId, Long userId, String reason) {
        ValidationResult val = CustomerPaymentValidator.validateReversal(paymentId, userId, reason);
        if (!val.isValid()) {
            throw new IllegalArgumentException("Payment reversal validation failed: " + val.getAllErrorsJoined());
        }

        Optional<CustomerPayment> paymentOpt = paymentDAO.findById(paymentId);
        if (paymentOpt.isEmpty()) {
            throw new IllegalArgumentException("Customer payment not found with ID: " + paymentId);
        }

        CustomerPayment payment = paymentOpt.get();
        if (payment.isReversed()) {
            throw new IllegalStateException("Customer payment #" + payment.getPaymentNumber() + " is already reversed.");
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                // 1. Mark payment as reversed in database
                boolean reversed = paymentDAO.reversePayment(conn, paymentId, userId, reason);
                if (!reversed) {
                    throw new SQLException("Reversal failed, payment not in ACTIVE state.");
                }

                conn.commit();

                // 2. Audit Logging after commit
                String escapedReason = reason.trim().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
                String auditJson = String.format("{\"paymentId\":%d,\"reversedBy\":%d,\"reason\":\"%s\",\"originalAmount\":%.2f}",
                        paymentId, userId, escapedReason, payment.getAmount().doubleValue());

                auditLogDAO.log(new AuditLog(userId, "CUSTOMER_PAYMENT_REVERSED", MODULE_NAME,
                        String.valueOf(paymentId),
                        String.format("{\"status\":\"ACTIVE\",\"amount\":%.2f}", payment.getAmount().doubleValue()),
                        auditJson,
                        String.format("Reversed payment #%s of ₹ %.2f for customer %s. Reason: %s",
                                payment.getPaymentNumber(), payment.getAmount().doubleValue(),
                                payment.getCustomerName(), reason)));

                LOGGER.info("Customer payment #" + payment.getPaymentNumber() + " reversed successfully.");
                return true;

            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed reversing customer payment, rolled back: " + e.getMessage(), e);
                if (e instanceof RuntimeException) throw (RuntimeException) e;
                throw new AppException("Failed to reverse customer payment: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database error during payment reversal: " + e.getMessage(), e);
            throw new AppException("Database error during payment reversal", e);
        }
    }

    /**
     * Retrieves eligible finalized sale invoices for manual allocation.
     *
     * @param customerId Customer ID.
     * @return List of eligible invoices with pending balances.
     */
    public List<EligibleSaleInvoiceItem> getEligibleInvoicesForCustomer(Long customerId) {
        if (customerId == null) return Collections.emptyList();
        return allocationDAO.getEligibleInvoicesForCustomer(customerId);
    }

    /**
     * Retrieves a payment by ID, including its allocations.
     *
     * @param paymentId Receipt ID.
     * @return Optional containing payment if found.
     */
    public Optional<CustomerPayment> getPaymentById(Long paymentId) {
        Optional<CustomerPayment> opt = paymentDAO.findById(paymentId);
        opt.ifPresent(p -> p.setAllocations(allocationDAO.findByPaymentId(p.getPaymentId())));
        return opt;
    }

    /**
     * Searches customer payments matching multi-field criteria.
     */
    public List<CustomerPayment> searchPayments(String query, Long customerId, String paymentMode,
                                               String status, LocalDate fromDate, LocalDate toDate, String sortBy) {
        return paymentDAO.search(query, customerId, paymentMode, status, fromDate, toDate, sortBy);
    }

    /**
     * Retrieves customer financial summary.
     */
    public CustomerFinancialSummary getCustomerFinancialSummary(Long customerId) {
        return customerDao.getFinancialSummary(customerId);
    }
}

