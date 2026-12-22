package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerBill;
import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.util.DateTimeUtil;
import com.bajimandi.pjb.validation.BillValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service managing Farmer Mandi Billing (Patti) lifecycle, live calculations,
 * atomic multi-table JDBC transactions, draft persistence, finalization, cancellation safety,
 * and immutable audit trail generation.
 */
public class FarmerBillingService {

    private static final Logger LOGGER = Logger.getLogger(FarmerBillingService.class.getName());
    private static final String MODULE_NAME = "BILLING_MANAGEMENT";

    private final FarmerBillDAO farmerBillDAO;
    private final BillItemDAO billItemDAO;
    private final BillExpenseDAO billExpenseDAO;
    private final FarmerDao farmerDao;
    private final AuditLogDAO auditLogDAO;
    private final BillCalculationService calculationService;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection getConnection() throws SQLException;
    }

    public FarmerBillingService() {
        this(new FarmerBillDAOImpl(), new BillItemDAOImpl(), new BillExpenseDAOImpl(),
             new FarmerDaoImpl(), new AuditLogDAOImpl(), new BillCalculationService(),
             DatabaseConfig::getConnection);
    }

    public FarmerBillingService(FarmerBillDAO farmerBillDAO, BillItemDAO billItemDAO, BillExpenseDAO billExpenseDAO,
                                FarmerDao farmerDao, AuditLogDAO auditLogDAO, BillCalculationService calculationService) {
        this(farmerBillDAO, billItemDAO, billExpenseDAO, farmerDao, auditLogDAO, calculationService, DatabaseConfig::getConnection);
    }

    public FarmerBillingService(FarmerBillDAO farmerBillDAO, BillItemDAO billItemDAO, BillExpenseDAO billExpenseDAO,
                                FarmerDao farmerDao, AuditLogDAO auditLogDAO, BillCalculationService calculationService,
                                ConnectionSupplier connectionSupplier) {
        this.farmerBillDAO = farmerBillDAO;
        this.billItemDAO = billItemDAO;
        this.billExpenseDAO = billExpenseDAO;
        this.farmerDao = farmerDao;
        this.auditLogDAO = auditLogDAO;
        this.calculationService = calculationService;
        this.connectionSupplier = (connectionSupplier != null) ? connectionSupplier : DatabaseConfig::getConnection;
    }

    /**
     * Saves or updates a farmer bill as DRAFT.
     * Draft bills do NOT affect farmer payable balances, ledger records, or financial statistics.
     *
     * @param bill The bill to save as draft.
     * @return Saved bill with generated IDs and totals.
     */
    public FarmerBill saveDraft(FarmerBill bill) {
        if (bill == null) {
            throw new IllegalArgumentException("Bill cannot be null");
        }

        // 1. Validate farmer active state
        validateFarmerActive(bill.getFarmerId());

        // 2. Validate draft inputs
        ValidationResult validation = BillValidator.validateDraft(bill);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Draft validation failed: " + validation.getAllErrorsJoined());
        }

        // 3. Recalculate totals
        calculationService.recalculateBill(bill);
        bill.setStatus("DRAFT");

        // 4. Atomic transaction
        try (Connection conn = connectionSupplier.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                // Ensure unique bill number
                if (bill.getBillNo() == null || bill.getBillNo().isBlank()) {
                    bill.setBillNo(generateNextBillNumber(conn, bill.getBillDate()));
                } else if (farmerBillDAO.existsByBillNo(bill.getBillNo(), bill.getId())) {
                    bill.setBillNo(generateNextBillNumber(conn, bill.getBillDate()));
                }

                boolean isNew = (bill.getId() == null);
                if (isNew) {
                    farmerBillDAO.save(conn, bill);
                    billItemDAO.saveAll(conn, bill.getId(), bill.getItems());
                    billExpenseDAO.saveAll(conn, bill.getId(), bill.getExpenses());

                    Long currentUserId = UserSession.getInstance().getUserId();
                    auditLogDAO.log(new AuditLog(currentUserId, "BILL_CREATED", MODULE_NAME,
                            String.valueOf(bill.getId()), null,
                            String.format("{\"billNo\":\"%s\",\"status\":\"DRAFT\",\"netPayable\":%.2f}", bill.getBillNo(), bill.getNetPayable().doubleValue()),
                            "Created draft bill #" + bill.getBillNo()));
                } else {
                    Optional<FarmerBill> existingOpt = farmerBillDAO.findById(bill.getId());
                    if (existingOpt.isEmpty()) {
                        throw new IllegalArgumentException("Bill not found with ID: " + bill.getId());
                    }
                    FarmerBill existing = existingOpt.get();
                    if (!existing.isDraft()) {
                        throw new IllegalStateException("Only DRAFT bills can be edited. Bill #" + existing.getBillNo() + " is " + existing.getStatus());
                    }

                    farmerBillDAO.update(conn, bill);
                    billItemDAO.deleteByBillId(conn, bill.getId());
                    billItemDAO.saveAll(conn, bill.getId(), bill.getItems());

                    billExpenseDAO.deleteByBillId(conn, bill.getId());
                    billExpenseDAO.saveAll(conn, bill.getId(), bill.getExpenses());

                    Long currentUserId = UserSession.getInstance().getUserId();
                    auditLogDAO.log(new AuditLog(currentUserId, "DRAFT_UPDATED", MODULE_NAME,
                            String.valueOf(bill.getId()),
                            String.format("{\"netPayable\":%.2f}", existing.getNetPayable().doubleValue()),
                            String.format("{\"netPayable\":%.2f}", bill.getNetPayable().doubleValue()),
                            "Updated draft bill #" + bill.getBillNo()));
                }

                conn.commit();
                LOGGER.info("Draft bill saved successfully: " + bill.getBillNo() + " (ID: " + bill.getId() + ")");
                return bill;

            } catch (IllegalStateException | IllegalArgumentException e) {
                conn.rollback();
                throw e;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed saving draft bill, rolled back transaction: " + e.getMessage(), e);
                throw new AppException("Failed to save draft bill: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database error during draft save", e);
            throw new AppException("Database error saving draft bill: " + e.getMessage(), e);
        }
    }

    /**
     * Finalizes a bill (पक्की पट्टी).
     * Finalized bills become permanently locked and immediately credit the farmer's payable balance.
     *
     * @param bill The bill to finalize.
     * @return Finalized bill with updated status and finalizedAt timestamp.
     */
    public FarmerBill finalizeBill(FarmerBill bill) {
        if (bill == null) {
            throw new IllegalArgumentException("Bill cannot be null");
        }

        // 1. Verify farmer is active
        validateFarmerActive(bill.getFarmerId());

        // 2. Recalculate all totals server-side
        calculationService.recalculateBill(bill);

        // 3. Strict finalization validation
        ValidationResult validation = BillValidator.validateForFinalization(bill);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Finalization validation failed: " + validation.getAllErrorsJoined());
        }

        // 4. Atomic transaction
        try (Connection conn = connectionSupplier.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                if (bill.getId() == null) {
                    if (bill.getBillNo() == null || bill.getBillNo().isBlank()
                            || farmerBillDAO.existsByBillNo(bill.getBillNo(), null)) {
                        bill.setBillNo(generateNextBillNumber(conn, bill.getBillDate()));
                    }
                    bill.setStatus("FINALIZED");
                    bill.setFinalizedAt(LocalDateTime.now());

                    farmerBillDAO.save(conn, bill);
                    billItemDAO.saveAll(conn, bill.getId(), bill.getItems());
                    billExpenseDAO.saveAll(conn, bill.getId(), bill.getExpenses());
                } else {
                    Optional<FarmerBill> existingOpt = farmerBillDAO.findById(bill.getId());
                    if (existingOpt.isEmpty()) {
                        throw new IllegalArgumentException("Bill not found with ID: " + bill.getId());
                    }
                    FarmerBill existing = existingOpt.get();
                    if (!existing.isDraft()) {
                        throw new IllegalStateException("Bill #" + existing.getBillNo() + " is already " + existing.getStatus() + " and cannot be re-finalized.");
                    }

                    bill.setStatus("FINALIZED");
                    bill.setFinalizedAt(LocalDateTime.now());

                    farmerBillDAO.update(conn, bill);
                    billItemDAO.deleteByBillId(conn, bill.getId());
                    billItemDAO.saveAll(conn, bill.getId(), bill.getItems());

                    billExpenseDAO.deleteByBillId(conn, bill.getId());
                    billExpenseDAO.saveAll(conn, bill.getId(), bill.getExpenses());
                }

                conn.commit();

                // Audit log after commit so failed transactions do not leave orphan audit records
                Long currentUserId = UserSession.getInstance().getUserId();
                String safeBillNo = bill.getBillNo() != null ? bill.getBillNo().replace("\"", "\\\"") : "";
                String newJson = String.format("{\"billNo\":\"%s\",\"farmerId\":%d,\"gross\":%.2f,\"expenses\":%.2f,\"netPayable\":%.2f,\"status\":\"FINALIZED\"}",
                        safeBillNo, bill.getFarmerId(), bill.getGrossTotal().doubleValue(),
                        bill.getExpenseTotal().doubleValue(), bill.getNetPayable().doubleValue());

                auditLogDAO.log(new AuditLog(currentUserId, "BILL_FINALIZED", MODULE_NAME,
                        String.valueOf(bill.getId()),
                        "{\"status\":\"DRAFT\"}", newJson,
                        "Finalized mandi bill #" + bill.getBillNo() + " for Net Payable ₹ " + bill.getNetPayable()));

                LOGGER.info("Bill finalized successfully: #" + bill.getBillNo() + " for Farmer ID: " + bill.getFarmerId());
                return bill;

            } catch (IllegalStateException | IllegalArgumentException e) {
                conn.rollback();
                throw e;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed finalizing bill, rolled back transaction: " + e.getMessage(), e);
                throw new AppException("Failed to finalize bill: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database error during finalization", e);
            throw new AppException("Database error finalizing bill: " + e.getMessage(), e);
        }
    }

    /**
     * Cancels an existing finalized bill with an explicit reason.
     * Prevents cancellation if payments have been allocated to the bill.
     *
     * @param billId             The bill ID.
     * @param cancellationReason Mandatory reason for cancelling the bill.
     * @return true if cancelled.
     */
    public boolean cancelBill(Long billId, String cancellationReason) {
        if (billId == null) {
            throw new IllegalArgumentException("Bill ID cannot be null");
        }
        if (cancellationReason == null || cancellationReason.trim().isBlank()) {
            throw new IllegalArgumentException("Cancellation reason is mandatory.");
        }

        Optional<FarmerBill> billOpt = farmerBillDAO.findById(billId);
        if (billOpt.isEmpty()) {
            throw new IllegalArgumentException("Bill not found with ID: " + billId);
        }

        FarmerBill bill = billOpt.get();
        if (!bill.isFinalized()) {
            throw new IllegalStateException("Only FINALIZED bills can be cancelled. Bill #" + bill.getBillNo() + " is " + bill.getStatus());
        }

        // Check if allocated payments exist
        if (farmerBillDAO.hasAllocatedPayments(billId)) {
            BigDecimal allocated = farmerBillDAO.getAllocatedPaymentAmount(billId);
            String errorMsg = String.format("Cannot cancel Bill #%s: It has ₹ %.2f in allocated farmer payments. " +
                    "Allocated payments must be reversed or unallocated before this bill can be cancelled.",
                    bill.getBillNo(), allocated.doubleValue());
            throw new IllegalStateException(errorMsg);
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String timestampStr = DateTimeUtil.format(LocalDateTime.now());
                String cancelNote = "[CANCELLED on " + timestampStr + ": " + cancellationReason.trim() + "]";
                String updatedNotes = (bill.getNotes() != null && !bill.getNotes().isBlank())
                        ? bill.getNotes() + "\n" + cancelNote : cancelNote;

                bill.setStatus("CANCELLED");
                bill.setNotes(updatedNotes);

                farmerBillDAO.update(conn, bill);

                conn.commit();

                Long currentUserId = UserSession.getInstance().getUserId();
                String cleanReason = cancellationReason.trim();
                String escapedReason = cleanReason.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
                String desc = "Cancelled Bill #" + bill.getBillNo() + ". Reason: " + cleanReason;

                auditLogDAO.log(new AuditLog(currentUserId, "BILL_CANCELLED", MODULE_NAME,
                        String.valueOf(bill.getId()),
                        "{\"status\":\"FINALIZED\",\"netPayable\":" + bill.getNetPayable() + "}",
                        "{\"status\":\"CANCELLED\",\"reason\":\"" + escapedReason + "\"}",
                        desc));

                LOGGER.info("Bill #" + bill.getBillNo() + " cancelled successfully.");
                return true;

            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed cancelling bill, rolled back: " + e.getMessage(), e);
                throw new AppException("Failed to cancel bill: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database error during cancellation", e);
            throw new AppException("Database error cancelling bill: " + e.getMessage(), e);
        }
    }

    /**
     * Deletes a draft bill permanently. Finalized or cancelled bills cannot be deleted.
     *
     * @param billId The bill ID.
     * @return true if deleted.
     */
    public boolean deleteDraft(Long billId) {
        if (billId == null) {
            return false;
        }

        Optional<FarmerBill> billOpt = farmerBillDAO.findById(billId);
        if (billOpt.isEmpty()) {
            return false;
        }

        FarmerBill bill = billOpt.get();
        if (!bill.isDraft()) {
            throw new IllegalStateException("Only DRAFT bills can be deleted. Bill #" + bill.getBillNo() + " is " + bill.getStatus());
        }

        try (Connection conn = connectionSupplier.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                billItemDAO.deleteByBillId(conn, billId);
                billExpenseDAO.deleteByBillId(conn, billId);
                boolean deleted = farmerBillDAO.delete(conn, billId);

                Long currentUserId = UserSession.getInstance().getUserId();
                auditLogDAO.logEvent(currentUserId, "BILL_DELETED", MODULE_NAME,
                        String.valueOf(billId), "Deleted draft bill #" + bill.getBillNo());

                conn.commit();
                return deleted;
            } catch (Exception e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Failed deleting draft bill, rolled back: " + e.getMessage(), e);
                throw new AppException("Failed to delete draft bill: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(originalAutoCommit);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database error during draft deletion", e);
            throw new AppException("Database error deleting draft bill: " + e.getMessage(), e);
        }
    }

    public Optional<FarmerBill> getBillById(Long billId) {
        if (billId == null) return Optional.empty();
        Optional<FarmerBill> billOpt = farmerBillDAO.findById(billId);
        billOpt.ifPresent(bill -> {
            bill.setItems(billItemDAO.findByBillId(billId));
            bill.setExpenses(billExpenseDAO.findByBillId(billId));
        });
        return billOpt;
    }

    public Optional<FarmerBill> getBillByBillNo(String billNo) {
        if (billNo == null || billNo.isBlank()) return Optional.empty();
        Optional<FarmerBill> billOpt = farmerBillDAO.findByBillNo(billNo);
        billOpt.ifPresent(bill -> {
            bill.setItems(billItemDAO.findByBillId(bill.getId()));
            bill.setExpenses(billExpenseDAO.findByBillId(bill.getId()));
        });
        return billOpt;
    }

    public List<FarmerBill> searchBills(String query, Long farmerId, String statusFilter,
                                        LocalDate fromDate, LocalDate toDate, String sortBy) {
        return farmerBillDAO.search(query, farmerId, statusFilter, fromDate, toDate, sortBy);
    }

    public boolean hasAllocatedPayments(Long billId) {
        return farmerBillDAO.hasAllocatedPayments(billId);
    }

    public BigDecimal getAllocatedPaymentAmount(Long billId) {
        return farmerBillDAO.getAllocatedPaymentAmount(billId);
    }

    /**
     * Generates a collision-safe unique bill number:
     * Format: <PREFIX><YYYYMM>-<0001> (e.g. PJB-202611-0001)
     */
    public String generateNextBillNumber(LocalDate date) {
        try (Connection conn = connectionSupplier.getConnection()) {
            return generateNextBillNumber(conn, date);
        } catch (SQLException e) {
            String fallback = "BILL-" + DateTimeFormatter.ofPattern("yyyyMMdd").format(date != null ? date : LocalDate.now())
                    + "-" + (System.currentTimeMillis() % 10000);
            LOGGER.log(Level.WARNING, "Connection error generating bill number, using timestamp fallback: " + fallback, e);
            return fallback;
        }
    }

    private String generateNextBillNumber(Connection conn, LocalDate date) {
        LocalDate d = (date != null) ? date : LocalDate.now();
        String yearMonth = DateTimeFormatter.ofPattern("yyyyMM").format(d);

        String prefix = "BILL-";
        try {
            ShopSettings settings = ShopSettingsService.getInstance().getShopSettings();
            if (settings != null && settings.getBillPrefix() != null && !settings.getBillPrefix().isBlank()) {
                prefix = settings.getBillPrefix().trim().toUpperCase();
                if (!prefix.endsWith("-")) {
                    prefix += "-";
                }
            }
        } catch (Exception e) {
            LOGGER.fine("Using default bill prefix: " + e.getMessage());
        }

        long nextSeq = farmerBillDAO.getNextSequence(conn, prefix, yearMonth);
        String candidate = String.format("%s%s-%04d", prefix, yearMonth, nextSeq);

        // Collision avoidance loop
        int retries = 0;
        while (farmerBillDAO.existsByBillNo(candidate, null) && retries < 100) {
            nextSeq++;
            candidate = String.format("%s%s-%04d", prefix, yearMonth, nextSeq);
            retries++;
        }

        return candidate;
    }

    private void validateFarmerActive(Long farmerId) {
        if (farmerId == null) {
            throw new IllegalArgumentException("Farmer must be selected.");
        }
        Optional<Farmer> farmerOpt = farmerDao.findById(farmerId);
        if (farmerOpt.isEmpty()) {
            throw new IllegalArgumentException("Farmer not found with ID: " + farmerId);
        }
        Farmer f = farmerOpt.get();
        if (!f.isActive()) {
            throw new IllegalStateException("Cannot create or modify bills for inactive farmer: " + f.getName() + " (" + f.getFormattedCode() + "). Please reactivate the farmer first.");
        }
    }
}
