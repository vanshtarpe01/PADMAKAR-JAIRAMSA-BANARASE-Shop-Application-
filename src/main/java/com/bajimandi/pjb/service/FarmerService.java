package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.FarmerDao;
import com.bajimandi.pjb.dao.FarmerDaoImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerFinancialSummary;
import com.bajimandi.pjb.model.FarmerLedgerItem;
import com.bajimandi.pjb.validation.FarmerValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service orchestrating Farmer business logic, validations, duplicate detection,
 * financial summaries, deactivation rules, and audit trail generation.
 */
public class FarmerService {

    private static final Logger LOGGER = Logger.getLogger(FarmerService.class.getName());
    private static final String MODULE_NAME = "FARMER_MANAGEMENT";
    private static final FarmerService INSTANCE = new FarmerService();

    private final FarmerDao farmerDao;
    private final AuditLogDAO auditLogDAO;

    public static FarmerService getInstance() {
        return INSTANCE;
    }

    public FarmerService() {
        this(new FarmerDaoImpl(), new AuditLogDAOImpl());
    }

    public FarmerService(FarmerDao farmerDao, AuditLogDAO auditLogDAO) {
        this.farmerDao = farmerDao;
        this.auditLogDAO = auditLogDAO;
    }

    /**
     * Registers a new farmer after input validation.
     *
     * @param farmer The farmer entity to save.
     * @return Saved farmer with generated ID.
     */
    public Farmer registerFarmer(Farmer farmer) {
        ValidationResult validation = FarmerValidator.validate(farmer);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        Farmer saved = farmerDao.save(farmer);

        // Audit log
        Long currentUserId = UserSession.getInstance().getUserId();

        String newJson = String.format("{\"id\":%d,\"name\":\"%s\",\"mobile\":\"%s\",\"village\":\"%s\",\"status\":\"%s\"}",
                saved.getId(), escapeJson(saved.getName()), escapeJson(saved.getMobile()),
                escapeJson(saved.getVillage()), saved.getStatus());

        auditLogDAO.log(new AuditLog(currentUserId, "FARMER_CREATED", MODULE_NAME,
                String.valueOf(saved.getId()), null, newJson, "Registered new farmer: " + saved.getName()));

        LOGGER.info("Farmer registered successfully: " + saved.getName() + " (ID: " + saved.getId() + ")");
        return saved;
    }

    /**
     * Updates existing farmer details.
     *
     * @param farmer The farmer entity with updated values.
     * @return true if updated successfully.
     */
    public boolean updateFarmer(Farmer farmer) {
        if (farmer.getId() == null) {
            throw new IllegalArgumentException("Cannot update farmer without ID");
        }

        ValidationResult validation = FarmerValidator.validate(farmer);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        Optional<Farmer> oldFarmerOpt = farmerDao.findById(farmer.getId());
        String oldJson = null;
        if (oldFarmerOpt.isPresent()) {
            Farmer old = oldFarmerOpt.get();
            oldJson = String.format("{\"name\":\"%s\",\"mobile\":\"%s\",\"village\":\"%s\",\"status\":\"%s\"}",
                    escapeJson(old.getName()), escapeJson(old.getMobile()),
                    escapeJson(old.getVillage()), old.getStatus());
        }

        boolean updated = farmerDao.update(farmer);

        if (updated) {
            Long currentUserId = UserSession.getInstance().getUserId();

            String newJson = String.format("{\"name\":\"%s\",\"mobile\":\"%s\",\"village\":\"%s\",\"status\":\"%s\"}",
                    escapeJson(farmer.getName()), escapeJson(farmer.getMobile()),
                    escapeJson(farmer.getVillage()), farmer.getStatus());

            auditLogDAO.log(new AuditLog(currentUserId, "FARMER_UPDATED", MODULE_NAME,
                    String.valueOf(farmer.getId()), oldJson, newJson, "Updated farmer details: " + farmer.getName()));
        }

        return updated;
    }

    /**
     * Checks if similar farmers exist by mobile number or name.
     *
     * @param farmer The farmer to check.
     * @return List of potential duplicate farmers.
     */
    public List<Farmer> checkDuplicates(Farmer farmer) {
        if (farmer == null) {
            return List.of();
        }
        return farmerDao.findDuplicates(farmer.getName(), farmer.getMobile(), farmer.getId());
    }

    /**
     * Deactivates a farmer (sets status = INACTIVE).
     * Prevents deactivation if unresolved financial balances exist unless explicitly confirmed.
     *
     * @param farmerId The farmer ID.
     * @param forceIfOutstandingBalance If true, allows deactivation even with pending balance.
     * @return true if deactivated.
     */
    public boolean deactivateFarmer(Long farmerId, boolean forceIfOutstandingBalance) {
        Optional<Farmer> farmerOpt = farmerDao.findById(farmerId);
        if (farmerOpt.isEmpty()) {
            throw new IllegalArgumentException("Farmer not found with ID: " + farmerId);
        }

        Farmer farmer = farmerOpt.get();
        FarmerFinancialSummary summary = farmerDao.getFinancialSummary(farmerId);

        if (summary.hasUnresolvedBalance() && !forceIfOutstandingBalance) {
            String msg = "Farmer " + farmer.getName() + " has an unresolved financial balance (" +
                    (summary.hasOutstandingDebt() ? "Outstanding Payable: " + summary.getFormattedOutstandingPayable() : "") +
                    (summary.hasUnallocatedAdvance() ? "Unallocated Advance: " + summary.getFormattedUnallocatedAdvance() : "") +
                    "). Deactivation requires explicit confirmation.";
            throw new IllegalStateException(msg);
        }

        boolean success = farmerDao.updateStatus(farmerId, "INACTIVE");
        if (success) {
            Long currentUserId = UserSession.getInstance().getUserId();

            String desc = "Deactivated farmer: " + farmer.getName() +
                    (summary.hasUnresolvedBalance() ? " (Forced with balance)" : "");

            auditLogDAO.logEvent(currentUserId, "FARMER_DEACTIVATED", MODULE_NAME,
                    String.valueOf(farmerId), desc);
        }

        return success;
    }

    /**
     * Reactivates an inactive farmer (sets status = ACTIVE).
     *
     * @param farmerId The farmer ID.
     * @return true if reactivated.
     */
    public boolean reactivateFarmer(Long farmerId) {
        Optional<Farmer> farmerOpt = farmerDao.findById(farmerId);
        if (farmerOpt.isEmpty()) {
            throw new IllegalArgumentException("Farmer not found with ID: " + farmerId);
        }

        Farmer farmer = farmerOpt.get();
        boolean success = farmerDao.updateStatus(farmerId, "ACTIVE");
        if (success) {
            Long currentUserId = UserSession.getInstance().getUserId();

            auditLogDAO.logEvent(currentUserId, "FARMER_REACTIVATED", MODULE_NAME,
                    String.valueOf(farmerId), "Reactivated farmer: " + farmer.getName());
        }

        return success;
    }

    /**
     * Checks if a new bill can be created for the given farmer.
     * Inactive farmers cannot have new bills created until reactivated.
     *
     * @param farmerId The farmer ID.
     * @return true if farmer is active.
     */
    public boolean canCreateBillForFarmer(Long farmerId) {
        return farmerDao.findById(farmerId)
                .map(Farmer::isActive)
                .orElse(false);
    }

    public Optional<Farmer> getFarmerById(Long id) {
        return farmerDao.findById(id);
    }

    public List<Farmer> getAllActiveFarmers() {
        return farmerDao.findAllActive();
    }

    public List<Farmer> searchFarmers(String query, String statusFilter, String sortBy, int page, int pageSize) {
        int offset = Math.max(0, (page - 1) * pageSize);
        return farmerDao.search(query, statusFilter, sortBy, offset, pageSize);
    }

    public int countFarmers(String query, String statusFilter) {
        return farmerDao.countFiltered(query, statusFilter);
    }

    public FarmerFinancialSummary getFinancialSummary(Long farmerId) {
        return farmerDao.getFinancialSummary(farmerId);
    }

    public List<FarmerLedgerItem> getLedger(Long farmerId, LocalDate fromDate, LocalDate toDate, String transactionType) {
        return farmerDao.getLedger(farmerId, fromDate, toDate, transactionType);
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ");
    }
}
