package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.validation.PaymentValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing Farmer Payments and Bill Allocations.
 * Handles manual allocation, concurrency protection, transactional consistency,
 * strict validation, advance retention, and audit trails.
 */
public class FarmerPaymentService {

    private static final Logger LOGGER = Logger.getLogger(FarmerPaymentService.class.getName());
    private static final String MODULE_NAME = "PAYMENT_MANAGEMENT";
    private static final FarmerPaymentService INSTANCE = new FarmerPaymentService();

    private final FarmerPaymentDAO paymentDAO;
    private final PaymentAllocationDAO allocationDAO;
    private final FarmerDao farmerDao;
    private final FarmerBillDAO farmerBillDAO;
    private final AuditLogDAO auditLogDAO;
    private final ConnectionSupplier connectionSupplier;

    public static FarmerPaymentService getInstance() {
        return INSTANCE;
    }

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    public FarmerPaymentService() {
        this(new FarmerPaymentDAOImpl(), new PaymentAllocationDAOImpl(),
             new FarmerDaoImpl(), new FarmerBillDAOImpl(), new AuditLogDAOImpl(),
             DatabaseConfig::getConnection);
    }

    public FarmerPaymentService(FarmerPaymentDAO paymentDAO, PaymentAllocationDAO allocationDAO,
                                FarmerDao farmerDao, FarmerBillDAO farmerBillDAO,
                                AuditLogDAO auditLogDAO) {
        this(paymentDAO, allocationDAO, farmerDao, farmerBillDAO, auditLogDAO, DatabaseConfig::getConnection);
    }

    public FarmerPaymentService(FarmerPaymentDAO paymentDAO, PaymentAllocationDAO allocationDAO,
                                FarmerDao farmerDao, FarmerBillDAO farmerBillDAO,
                                AuditLogDAO auditLogDAO, ConnectionSupplier connectionSupplier) {
        this.paymentDAO = paymentDAO;
        this.allocationDAO = allocationDAO;
        this.farmerDao = farmerDao;
        this.farmerBillDAO = farmerBillDAO;
        this.auditLogDAO = auditLogDAO;
        this.connectionSupplier = (connectionSupplier != null) ? connectionSupplier : DatabaseConfig::getConnection;
    }

    /**
     * Records a farmer payment with manual bill allocations transactionally.
     * Uses row-level locks on affected bills inside the JDBC transaction to prevent
     * concurrent over-allocation.
     *
     * @param payment The farmer payment and allocation details.
     * @return Saved payment with generated IDs and audit recorded.
     */
    public FarmerPayment recordPayment(FarmerPayment payment) {
        if (payment == null) {
            throw new IllegalArgumentException("Payment cannot be null");
        }

        // 1. Validate payment fields
        ValidationResult validation = PaymentValidator.validatePayment(payment);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Payment validation failed: " + validation.getAllErrorsJoined());
        }

        // 2. Validate farmer is registered and active
        Optional<Farmer> farmerOpt = farmerDao.findById(payment.getFarmerId());
        if (farmerOpt.isEmpty()) {
            throw new IllegalArgumentException("Farmer not found with ID: " + payment.getFarmerId());
        }
        Farmer farmer = farmerOpt.get();
        if (!farmer.isActive()) {
            throw new IllegalStateException("Cannot record payment for inactive farmer: " + farmer.getName() + " (" + farmer.getFarmerCode() + ").");
        }

        payment.setFarmerName(farmer.getName());
        payment.setFarmerVillage(farmer.getVillage());
        payment.setFarmerMobile(farmer.getMobile());

        // 3. Filter allocations with positive amounts
        List<PaymentAllocation> validAllocations = new ArrayList<>();
        if (payment.getAllocations() != null) {
            for (PaymentAllocation alloc : payment.getAllocations()) {
                if (alloc != null && alloc.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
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

                // Concurrency & limit checks per bill
                for (PaymentAllocation alloc : validAllocations) {
                    Long billId = alloc.getBillId();

                    // Lock the bill record with FOR UPDATE via DAO
                    Optional<FarmerBill> lockedBillOpt = farmerBillDAO.findByIdForUpdate(conn, billId);
                    if (lockedBillOpt.isEmpty()) {
                        throw new IllegalArgumentException("Bill not found with ID: " + billId);
                    }

                    FarmerBill lockedBill = lockedBillOpt.get();
                    String billNo = lockedBill.getBillNo();
                    Long billFarmerId = lockedBill.getFarmerId();
                    BigDecimal netPayable = lockedBill.getNetPayable();
                    String status = lockedBill.getStatus();

                    // Check bill belongs to same farmer
                    if (!Objects.equals(billFarmerId, payment.getFarmerId())) {
                        throw new IllegalStateException("Bill #" + billNo + " does not belong to farmer " + farmer.getName() + ".");
                    }

                    // Check bill is FINALIZED
                    if (!"FINALIZED".equalsIgnoreCase(status)) {
                        throw new IllegalStateException("Cannot allocate payment to Bill #" + billNo + " because its status is " + status + ".");
                    }

                    // Recheck total currently allocated to this bill inside locked transaction
                    BigDecimal currentAllocated = allocationDAO.getTotalAllocatedForBill(conn, billId);
                    BigDecimal remaining = netPayable.subtract(currentAllocated).max(BigDecimal.ZERO);

                    if (alloc.getAllocatedAmount().compareTo(remaining) > 0) {
                        String msg = String.format("Allocation of ₹ %.2f exceeds remaining balance of ₹ %.2f for Bill #%s.",
                                alloc.getAllocatedAmount().doubleValue(), remaining.doubleValue(), billNo);
                        throw new IllegalStateException(msg);
                    }

                    alloc.setBillNo(billNo);
                    alloc.setBillNetPayable(netPayable);
                    alloc.setBillAlreadyAllocated(currentAllocated);

                    totalAllocatedInTx = totalAllocatedInTx.add(alloc.getAllocatedAmount());
                }

                // Verify total allocations do not exceed payment amount
                if (totalAllocatedInTx.compareTo(payment.getAmount()) > 0) {
                    throw new IllegalStateException(String.format("Total allocations (₹ %.2f) exceed payment amount (₹ %.2f).",
                            totalAllocatedInTx.doubleValue(), payment.getAmount().doubleValue()));
                }

                // 5. Insert payment record
                paymentDAO.save(conn, payment);

                // 6. Insert payment allocations
                if (!validAllocations.isEmpty()) {
                    allocationDAO.saveAll(conn, payment.getPaymentId(), validAllocations);
                }
                payment.setAllocations(validAllocations);

                // 7. Audit Logging
                Long currentUserId = UserSession.getInstance().getUserId();
                BigDecimal unallocatedAdvance = payment.getUnallocatedAdvance();

                String auditJson = String.format("{\"paymentId\":%d,\"farmerId\":%d,\"amount\":%.2f,\"mode\":\"%s\",\"allocated\":%.2f,\"advance\":%.2f}",
                        payment.getPaymentId(), payment.getFarmerId(), payment.getAmount().doubleValue(),
                        payment.getPaymentMode(), totalAllocatedInTx.doubleValue(), unallocatedAdvance.doubleValue());

                auditLogDAO.log(new AuditLog(currentUserId, "PAYMENT_CREATED", MODULE_NAME,
                        String.valueOf(payment.getPaymentId()), null, auditJson,
                        String.format("Disbursed payment of ₹ %.2f to farmer %s (%s) via %s. Allocated: ₹ %.2f, Advance: ₹ %.2f",
                                payment.getAmount().doubleValue(), farmer.getName(), farmer.getFarmerCode(),
                                payment.getPaymentMode(), totalAllocatedInTx.doubleValue(), unallocatedAdvance.doubleValue())));

                if (!validAllocations.isEmpty()) {
                    auditLogDAO.log(new AuditLog(currentUserId, "PAYMENT_ALLOCATED", MODULE_NAME,
                            String.valueOf(payment.getPaymentId()), null,
                            String.format("{\"allocationsCount\":%d,\"totalAllocated\":%.2f}", validAllocations.size(), totalAllocatedInTx.doubleValue()),
                            String.format("Allocated ₹ %.2f across %d finalized bill(s) for Payment ID %d",
                                    totalAllocatedInTx.doubleValue(), validAllocations.size(), payment.getPaymentId())));
                }

                // 8. Commit
                conn.commit();
                LOGGER.info("Payment saved and allocated successfully: ID " + payment.getPaymentId() +
                        " (₹ " + payment.getAmount() + ", allocated: ₹ " + totalAllocatedInTx + ", advance: ₹ " + unallocatedAdvance + ")");
                return payment;

            } catch (IllegalStateException | IllegalArgumentException e) {
                conn.rollback();
                throw e;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed saving payment, rolled back transaction: " + e.getMessage(), e);
                throw new AppException("Failed to save payment: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database error during payment save", e);
            throw new AppException("Database error saving payment: " + e.getMessage(), e);
        }
    }

    public Optional<FarmerPayment> getPaymentById(Long paymentId) {
        Optional<FarmerPayment> paymentOpt = paymentDAO.findById(paymentId);
        if (paymentOpt.isPresent()) {
            FarmerPayment p = paymentOpt.get();
            List<PaymentAllocation> allocations = allocationDAO.findByPaymentId(paymentId);
            p.setAllocations(allocations);
            return Optional.of(p);
        }
        return Optional.empty();
    }

    public List<PaymentAllocation> getAllocationsForPayment(Long paymentId) {
        if (paymentId == null) return List.of();
        return allocationDAO.findByPaymentId(paymentId);
    }

    public List<FarmerPayment> searchPayments(String query, Long farmerId, String paymentMode,
                                             LocalDate fromDate, LocalDate toDate, String sortBy) {
        List<FarmerPayment> payments = paymentDAO.search(query, farmerId, paymentMode, fromDate, toDate, sortBy);
        for (FarmerPayment p : payments) {
            List<PaymentAllocation> allocations = allocationDAO.findByPaymentId(p.getPaymentId());
            p.setAllocations(allocations);
        }
        return payments;
    }

    public List<EligibleBillItem> getEligibleBillsForFarmer(Long farmerId) {
        return allocationDAO.getEligibleBillsForFarmer(farmerId);
    }

    public FarmerFinancialSummary getFarmerFinancialSummary(Long farmerId) {
        return farmerDao.getFinancialSummary(farmerId);
    }

    public BigDecimal getTotalPaymentsAmount() {
        return paymentDAO.getTotalPaymentsAmount();
    }

    public BigDecimal getTodayPaymentsAmount() {
        return paymentDAO.getTodayPaymentsAmount();
    }

    public BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate) {
        return paymentDAO.getPeriodPaymentsAmount(fromDate, toDate);
    }
}
