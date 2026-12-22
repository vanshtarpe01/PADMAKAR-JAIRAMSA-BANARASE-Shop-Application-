package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.validation.CustomerSaleValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing Customer Sales, Draft workflows, Credit checks,
 * Finalization transactions, and Cancellation protections.
 */
public class CustomerSalesService {

    private static final Logger LOGGER = Logger.getLogger(CustomerSalesService.class.getName());
    private static final String MODULE_NAME = "CUSTOMER_SALES";

    private static final CustomerSalesService INSTANCE = new CustomerSalesService();

    private final CustomerSaleDAO customerSaleDAO;
    private final CustomerSaleItemDAO customerSaleItemDAO;
    private final CustomerDao customerDao;
    private final CommodityDao commodityDao;
    private final AuditLogDAO auditLogDAO;
    private final CustomerSaleCalculationService calculationService;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    public static CustomerSalesService getInstance() {
        return INSTANCE;
    }

    public CustomerSalesService() {
        this(new CustomerSaleDAOImpl(),
             new CustomerSaleItemDAOImpl(),
             new CustomerDaoImpl(),
             new CommodityDaoImpl(),
             new AuditLogDAOImpl(),
             CustomerSaleCalculationService.getInstance(),
             DatabaseConfig::getConnection);
    }

    public CustomerSalesService(CustomerSaleDAO customerSaleDAO,
                                CustomerSaleItemDAO customerSaleItemDAO,
                                CustomerDao customerDao,
                                CommodityDao commodityDao,
                                AuditLogDAO auditLogDAO,
                                CustomerSaleCalculationService calculationService,
                                ConnectionSupplier connectionSupplier) {
        this.customerSaleDAO = customerSaleDAO;
        this.customerSaleItemDAO = customerSaleItemDAO;
        this.customerDao = customerDao;
        this.commodityDao = commodityDao;
        this.auditLogDAO = auditLogDAO;
        this.calculationService = calculationService;
        this.connectionSupplier = connectionSupplier;
    }

    /**
     * Checks if a prospective sale will exceed the customer's credit limit.
     */
    public CreditCheckResult checkCreditLimit(Long customerId, BigDecimal newSaleNetTotal) {
        CustomerFinancialSummary summary = customerDao.getFinancialSummary(customerId);
        BigDecimal currentOutstanding = summary.getOutstandingBalance();
        BigDecimal limit = summary.getCreditLimit();

        return new CreditCheckResult(limit, currentOutstanding, newSaleNetTotal);
    }

    /**
     * Recalculates line totals, gross total, and net total for an invoice in-memory.
     */
    public void recalculateInvoiceTotals(CustomerSale sale) {
        if (sale == null) return;

        if (sale.getItems() != null) {
            for (CustomerSaleItem item : sale.getItems()) {
                if (item != null) {
                    BigDecimal lineTotal = calculationService.calculateLineTotal(
                            item.getBagCount(),
                            item.getQuantityKg(),
                            item.getRatePer10Kg(),
                            item.getRateUnitEnum()
                    );
                    item.setLineTotal(lineTotal);
                }
            }
        }

        BigDecimal gross = calculationService.calculateGrossTotal(sale.getItems());
        sale.setGrossTotal(gross);

        BigDecimal discount = sale.getDiscountAmount() != null ? sale.getDiscountAmount() : BigDecimal.ZERO;
        BigDecimal net = calculationService.calculateNetTotal(gross, discount);
        sale.setNetTotal(net);
    }

    /**
     * Saves a new customer sale as a DRAFT.
     */
    public CustomerSale createDraft(CustomerSale sale) {
        if (sale == null) throw new IllegalArgumentException("Customer sale cannot be null");

        // Validate
        recalculateInvoiceTotals(sale);
        ValidationResult validation = CustomerSaleValidator.validate(sale);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        // Verify customer exists and is active
        Customer customer = customerDao.findById(sale.getCustomerId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + sale.getCustomerId()));
        if (!customer.isActive()) {
            throw new IllegalStateException("Cannot create invoice for inactive customer: " + customer.getName());
        }

        sale.setStatus("DRAFT");
        sale.setCreatedAt(LocalDateTime.now());

        try (Connection conn = connectionSupplier.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (sale.getInvoiceNo() == null || sale.getInvoiceNo().isBlank()) {
                    sale.setInvoiceNo(customerSaleDAO.generateNextInvoiceNo(conn));
                }

                CustomerSale saved = customerSaleDAO.save(conn, sale);
                customerSaleItemDAO.saveAll(conn, saved.getSaleId(), sale.getItems());
                saved.setItems(new ArrayList<>(sale.getItems()));

                conn.commit();

                // Audit log: CUSTOMER_SALE_CREATED
                Long currentUserId = UserSession.getInstance().getUserId();
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_CREATED", MODULE_NAME,
                        String.valueOf(saved.getSaleId()),
                        String.format("Created draft customer sales invoice %s for buyer '%s' (Gross: ₹ %.2f, Net: ₹ %.2f)",
                                saved.getInvoiceNo(), customer.getName(), saved.getGrossTotal().doubleValue(), saved.getNetTotal().doubleValue()));

                LOGGER.info("Draft customer sale created: " + saved.getInvoiceNo() + " (ID: " + saved.getSaleId() + ")");
                return saved;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed saving draft customer sale", e);
                throw new RuntimeException("Failed saving draft customer sale: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database connection failure: " + e.getMessage(), e);
        }
    }

    /**
     * Updates an existing DRAFT customer sale.
     */
    public CustomerSale updateDraft(CustomerSale sale) {
        if (sale == null || sale.getSaleId() == null) {
            throw new IllegalArgumentException("Customer sale and sale ID cannot be null for update");
        }

        CustomerSale existing = customerSaleDAO.findById(sale.getSaleId())
                .orElseThrow(() -> new IllegalArgumentException("Customer sale not found with ID: " + sale.getSaleId()));

        if (!existing.isDraft()) {
            throw new IllegalStateException("Only DRAFT customer sales can be modified. Finalized invoices are read-only.");
        }

        recalculateInvoiceTotals(sale);
        ValidationResult validation = CustomerSaleValidator.validate(sale);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        Customer customer = customerDao.findById(sale.getCustomerId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + sale.getCustomerId()));
        if (!customer.isActive()) {
            throw new IllegalStateException("Cannot assign invoice to inactive customer: " + customer.getName());
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            conn.setAutoCommit(false);
            try {
                customerSaleDAO.update(conn, sale);
                customerSaleItemDAO.deleteBySaleId(conn, sale.getSaleId());
                customerSaleItemDAO.saveAll(conn, sale.getSaleId(), sale.getItems());

                conn.commit();

                // Audit log: CUSTOMER_SALE_DRAFT_UPDATED
                Long currentUserId = UserSession.getInstance().getUserId();
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_DRAFT_UPDATED", MODULE_NAME,
                        String.valueOf(sale.getSaleId()),
                        String.format("Updated draft customer sales invoice %s for buyer '%s' (Net Total: ₹ %.2f)",
                                sale.getInvoiceNo(), customer.getName(), sale.getNetTotal().doubleValue()));

                LOGGER.info("Draft customer sale updated: " + sale.getInvoiceNo());
                return sale;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed updating draft customer sale: " + sale.getSaleId(), e);
                throw new RuntimeException("Failed updating draft customer sale: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error: " + e.getMessage(), e);
        }
    }

    /**
     * Finalizes an existing DRAFT customer sale.
     * Enforces credit limit checks and atomic JDBC transaction.
     *
     * @param saleId               ID of the draft sale.
     * @param overrideCreditLimit  Whether the shop owner explicitly authorized overriding credit ceiling.
     * @param overrideReason       Required reason if credit limit was exceeded and overridden.
     * @return Finalized CustomerSale.
     */
    public CustomerSale finalizeSale(Long saleId, boolean overrideCreditLimit, String overrideReason) {
        if (saleId == null) throw new IllegalArgumentException("Sale ID cannot be null");

        CustomerSale sale = getSaleById(saleId)
                .orElseThrow(() -> new IllegalArgumentException("Customer sale not found with ID: " + saleId));

        if (!sale.isDraft()) {
            throw new IllegalStateException("Only DRAFT sales can be finalized. Current status: " + sale.getStatus());
        }

        return executeFinalizeSale(sale, overrideCreditLimit, overrideReason);
    }

    /**
     * Atomically updates a DRAFT customer sale and finalizes it in a single transaction.
     */
    public CustomerSale updateAndFinalizeDraft(CustomerSale draft, boolean overrideCreditLimit, String overrideReason) {
        if (draft == null || draft.getSaleId() == null) {
            throw new IllegalArgumentException("Existing draft sale with valid ID is required.");
        }
        CustomerSale existing = customerSaleDAO.findById(draft.getSaleId())
                .orElseThrow(() -> new IllegalArgumentException("Customer sale not found with ID: " + draft.getSaleId()));
        if (!existing.isDraft()) {
            throw new IllegalStateException("Only DRAFT sales can be finalized. Current status: " + existing.getStatus());
        }
        if (draft.getInvoiceNo() == null || draft.getInvoiceNo().isBlank()) {
            draft.setInvoiceNo(existing.getInvoiceNo());
        }
        return executeFinalizeSale(draft, overrideCreditLimit, overrideReason);
    }

    /**
     * Creates and finalizes a customer sale in a single atomic transaction.
     */
    public CustomerSale createAndFinalize(CustomerSale sale, boolean overrideCreditLimit, String overrideReason) {
        if (sale == null) throw new IllegalArgumentException("Customer sale cannot be null");

        recalculateInvoiceTotals(sale);
        ValidationResult validation = CustomerSaleValidator.validate(sale);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        Customer customer = customerDao.findById(sale.getCustomerId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + sale.getCustomerId()));
        if (!customer.isActive()) {
            throw new IllegalStateException("Cannot finalize sale for inactive customer: " + customer.getName());
        }

        // Check Credit Limit
        CreditCheckResult creditCheck = checkCreditLimit(sale.getCustomerId(), sale.getNetTotal());
        if (creditCheck.isExceeded()) {
            if (!overrideCreditLimit) {
                throw new IllegalStateException(String.format(
                        "Credit limit exceeded! Customer limit: ₹ %s, Current outstanding: ₹ %s, New sale: ₹ %s, Projected outstanding: ₹ %s. Excess: ₹ %s.",
                        creditCheck.getFormattedCreditLimit(),
                        creditCheck.getFormattedCurrentOutstanding(),
                        sale.getFormattedNetTotal(),
                        creditCheck.getFormattedProjectedOutstanding(),
                        creditCheck.getFormattedExcessAmount()));
            }
            if (overrideReason == null || overrideReason.trim().isBlank()) {
                throw new IllegalArgumentException("An explicit override reason is mandatory when credit limit is exceeded.");
            }
        }

        String prevInvoiceNo = sale.getInvoiceNo();
        String prevStatus = sale.getStatus();
        LocalDateTime prevFinalizedAt = sale.getFinalizedAt();

        try (Connection conn = connectionSupplier.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (sale.getInvoiceNo() == null || sale.getInvoiceNo().isBlank()) {
                    sale.setInvoiceNo(customerSaleDAO.generateNextInvoiceNo(conn));
                }

                LocalDateTime now = LocalDateTime.now();
                sale.setStatus("FINALIZED");
                sale.setFinalizedAt(now);

                CustomerSale saved = customerSaleDAO.save(conn, sale);
                customerSaleItemDAO.saveAll(conn, saved.getSaleId(), sale.getItems());
                saved.setItems(new ArrayList<>(sale.getItems()));

                conn.commit();

                Long currentUserId = UserSession.getInstance().getUserId();

                // Log credit override if applicable
                if (creditCheck.isExceeded() && overrideCreditLimit) {
                    auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_CREDIT_OVERRIDE", MODULE_NAME,
                            String.valueOf(saved.getSaleId()),
                            String.format("Credit limit of ₹ %s overridden for %s on invoice %s. Reason: %s (Projected: ₹ %s)",
                                    creditCheck.getFormattedCreditLimit(), customer.getName(), saved.getInvoiceNo(),
                                    overrideReason.trim(), creditCheck.getFormattedProjectedOutstanding()));
                }

                // Log finalization
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_FINALIZED", MODULE_NAME,
                        String.valueOf(saved.getSaleId()),
                        String.format("Finalized customer sales invoice %s for buyer '%s' with %d items (Gross: ₹ %.2f, Discount: ₹ %.2f, Net: ₹ %.2f)",
                                saved.getInvoiceNo(), customer.getName(), saved.getItems().size(),
                                saved.getGrossTotal().doubleValue(), saved.getDiscountAmount().doubleValue(), saved.getNetTotal().doubleValue()));

                LOGGER.info("Customer sale finalized successfully: " + saved.getInvoiceNo() + " (ID: " + saved.getSaleId() + ")");
                return saved;
            } catch (Exception e) {
                sale.setInvoiceNo(prevInvoiceNo);
                sale.setStatus(prevStatus);
                sale.setFinalizedAt(prevFinalizedAt);
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed finalizing customer sale", e);
                throw new RuntimeException("Failed finalizing customer sale: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error: " + e.getMessage(), e);
        }
    }

    private CustomerSale executeFinalizeSale(CustomerSale sale, boolean overrideCreditLimit, String overrideReason) {
        recalculateInvoiceTotals(sale);
        ValidationResult validation = CustomerSaleValidator.validate(sale);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        Customer customer = customerDao.findById(sale.getCustomerId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + sale.getCustomerId()));
        if (!customer.isActive()) {
            throw new IllegalStateException("Cannot finalize sale for inactive customer: " + customer.getName());
        }

        CreditCheckResult creditCheck = checkCreditLimit(sale.getCustomerId(), sale.getNetTotal());
        if (creditCheck.isExceeded()) {
            if (!overrideCreditLimit) {
                throw new IllegalStateException(String.format(
                        "Credit limit exceeded! Customer limit: ₹ %s, Current outstanding: ₹ %s, New sale: ₹ %s, Projected outstanding: ₹ %s. Excess: ₹ %s.",
                        creditCheck.getFormattedCreditLimit(),
                        creditCheck.getFormattedCurrentOutstanding(),
                        sale.getFormattedNetTotal(),
                        creditCheck.getFormattedProjectedOutstanding(),
                        creditCheck.getFormattedExcessAmount()));
            }
            if (overrideReason == null || overrideReason.trim().isBlank()) {
                throw new IllegalArgumentException("An explicit override reason is mandatory when credit limit is exceeded.");
            }
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            conn.setAutoCommit(false);
            try {
                LocalDateTime now = LocalDateTime.now();
                customerSaleDAO.update(conn, sale);
                customerSaleItemDAO.deleteBySaleId(conn, sale.getSaleId());
                customerSaleItemDAO.saveAll(conn, sale.getSaleId(), sale.getItems());
                customerSaleDAO.updateStatus(conn, sale.getSaleId(), "FINALIZED", now);

                conn.commit();

                sale.setStatus("FINALIZED");
                sale.setFinalizedAt(now);

                Long currentUserId = UserSession.getInstance().getUserId();

                if (creditCheck.isExceeded() && overrideCreditLimit) {
                    auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_CREDIT_OVERRIDE", MODULE_NAME,
                            String.valueOf(sale.getSaleId()),
                            String.format("Credit limit of ₹ %s overridden for %s on invoice %s. Reason: %s (Projected: ₹ %s)",
                                    creditCheck.getFormattedCreditLimit(), customer.getName(), sale.getInvoiceNo(),
                                    overrideReason.trim(), creditCheck.getFormattedProjectedOutstanding()));
                }

                auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_FINALIZED", MODULE_NAME,
                        String.valueOf(sale.getSaleId()),
                        String.format("Finalized customer sales invoice %s for buyer '%s' (Net Total: ₹ %.2f)",
                                sale.getInvoiceNo(), customer.getName(), sale.getNetTotal().doubleValue()));

                LOGGER.info("Finalized customer sale: " + sale.getInvoiceNo());
                return sale;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed finalizing customer sale ID: " + sale.getSaleId(), e);
                throw new RuntimeException("Failed finalizing customer sale: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error: " + e.getMessage(), e);
        }
    }

    /**
     * Cancels a finalized customer sales invoice.
     * Protected: Cannot cancel if valid receipt allocations exist in `customer_payment_allocations`.
     */
    public boolean cancelSale(Long saleId, String cancellationReason) {
        if (saleId == null) throw new IllegalArgumentException("Sale ID cannot be null");
        if (cancellationReason == null || cancellationReason.trim().isBlank()) {
            throw new IllegalArgumentException("Cancellation reason is required.");
        }

        CustomerSale sale = customerSaleDAO.findById(saleId)
                .orElseThrow(() -> new IllegalArgumentException("Customer sale not found with ID: " + saleId));

        if (!sale.isFinalized()) {
            throw new IllegalStateException("Only FINALIZED customer sales can be cancelled. Current status: " + sale.getStatus());
        }

        // Check if any payment receipt has been allocated to this invoice
        if (customerSaleDAO.hasPaymentAllocations(saleId)) {
            BigDecimal allocated = customerSaleDAO.getTotalAllocatedReceipts(saleId);
            throw new IllegalStateException(String.format(
                    "Cannot cancel invoice %s: Active payment allocations exist (₹ %.2f allocated). Allocations must be reversed in Phase 12 before cancellation.",
                    sale.getInvoiceNo(), allocated.doubleValue()));
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            conn.setAutoCommit(false);
            try {
                customerSaleDAO.updateStatus(conn, saleId, "CANCELLED", null);

                String updatedNotes = (sale.getNotes() != null && !sale.getNotes().isBlank())
                        ? sale.getNotes() + " | CANCELLED: " + cancellationReason.trim()
                        : "CANCELLED: " + cancellationReason.trim();
                customerSaleDAO.updateNotes(conn, saleId, updatedNotes);

                conn.commit();

                Long currentUserId = UserSession.getInstance().getUserId();
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_CANCELLED", MODULE_NAME,
                        String.valueOf(saleId),
                        String.format("Cancelled customer sales invoice %s for %s. Reason: %s",
                                sale.getInvoiceNo(), sale.getCustomerName(), cancellationReason.trim()));

                LOGGER.info("Customer sale cancelled: " + sale.getInvoiceNo());
                return true;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed cancelling customer sale ID: " + saleId, e);
                throw new RuntimeException("Failed cancelling customer sale: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error: " + e.getMessage(), e);
        }
    }

    /**
     * Deletes a DRAFT customer sale. Finalized or Cancelled sales cannot be deleted.
     */
    public boolean deleteDraft(Long saleId) {
        if (saleId == null) throw new IllegalArgumentException("Sale ID cannot be null");

        CustomerSale sale = customerSaleDAO.findById(saleId)
                .orElseThrow(() -> new IllegalArgumentException("Customer sale not found with ID: " + saleId));

        if (!sale.isDraft()) {
            throw new IllegalStateException("Only DRAFT sales can be deleted. Finalized invoices must be cancelled.");
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            conn.setAutoCommit(false);
            try {
                customerSaleItemDAO.deleteBySaleId(conn, saleId);
                boolean deleted = customerSaleDAO.deleteDraft(conn, saleId);

                conn.commit();

                Long currentUserId = UserSession.getInstance().getUserId();
                auditLogDAO.logEvent(currentUserId, "CUSTOMER_SALE_DELETED", MODULE_NAME,
                        String.valueOf(saleId),
                        String.format("Deleted draft customer sales invoice %s", sale.getInvoiceNo()));

                LOGGER.info("Deleted draft customer sale: " + sale.getInvoiceNo());
                return deleted;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed deleting draft sale ID: " + saleId, e);
                throw new RuntimeException("Failed deleting draft customer sale: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Database error: " + e.getMessage(), e);
        }
    }

    public Optional<CustomerSale> getSaleById(Long saleId) {
        Optional<CustomerSale> saleOpt = customerSaleDAO.findById(saleId);
        saleOpt.ifPresent(sale -> {
            List<CustomerSaleItem> items = customerSaleItemDAO.findBySaleId(saleId);
            sale.setItems(items);

            // Fetch live customer financial details
            if (sale.getCustomerId() != null) {
                CustomerFinancialSummary summary = customerDao.getFinancialSummary(sale.getCustomerId());
                sale.setCustomerCurrentOutstanding(summary.getOutstandingBalance());
                sale.setCustomerAdvance(summary.getCustomerAdvance());
                sale.setCustomerCreditLimit(summary.getCreditLimit());
            }
            sale.computeDynamicPaymentStatus();
        });
        return saleOpt;
    }

    public Optional<CustomerSale> getSaleByInvoiceNo(String invoiceNo) {
        Optional<CustomerSale> saleOpt = customerSaleDAO.findByInvoiceNo(invoiceNo);
        saleOpt.ifPresent(sale -> {
            List<CustomerSaleItem> items = customerSaleItemDAO.findBySaleId(sale.getSaleId());
            sale.setItems(items);
            if (sale.getCustomerId() != null) {
                CustomerFinancialSummary summary = customerDao.getFinancialSummary(sale.getCustomerId());
                sale.setCustomerCurrentOutstanding(summary.getOutstandingBalance());
                sale.setCustomerAdvance(summary.getCustomerAdvance());
                sale.setCustomerCreditLimit(summary.getCreditLimit());
            }
            sale.computeDynamicPaymentStatus();
        });
        return saleOpt;
    }

    public List<CustomerSale> searchSales(String query, Long customerId, String statusFilter,
                                          LocalDate fromDate, LocalDate toDate, String sortBy,
                                          int offset, int limit) {
        return customerSaleDAO.search(query, customerId, statusFilter, fromDate, toDate, sortBy, offset, limit);
    }

    public int countFiltered(String query, Long customerId, String statusFilter,
                             LocalDate fromDate, LocalDate toDate) {
        return customerSaleDAO.countFiltered(query, customerId, statusFilter, fromDate, toDate);
    }

    public BigDecimal getTodayFinalizedSalesTotal() {
        return customerSaleDAO.getTodayFinalizedSalesTotal();
    }

    public int getTodayFinalizedSalesCount() {
        return customerSaleDAO.getTodayFinalizedSalesCount();
    }

    public int getDraftSalesCount() {
        return customerSaleDAO.getDraftSalesCount();
    }

    public List<Commodity> getAllActiveCommodities() {
        return commodityDao.findAllActive();
    }

    public List<Customer> getAllActiveCustomers() {
        return customerDao.findAllActive();
    }
}
