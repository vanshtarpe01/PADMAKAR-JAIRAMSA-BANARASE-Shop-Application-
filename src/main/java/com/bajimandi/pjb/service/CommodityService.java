package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.CommodityDao;
import com.bajimandi.pjb.dao.CommodityDaoImpl;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.validation.CommodityValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service managing commodity master records, validations, duplicate name detection,
 * reference integrity protection, deactivation, and audit logging.
 */
public class CommodityService {

    private static final Logger LOGGER = Logger.getLogger(CommodityService.class.getName());
    private static final String MODULE_NAME = "COMMODITY_MANAGEMENT";

    private final CommodityDao commodityDao;
    private final AuditLogDAO auditLogDAO;

    public CommodityService() {
        this(new CommodityDaoImpl(), new AuditLogDAOImpl());
    }

    public CommodityService(CommodityDao commodityDao, AuditLogDAO auditLogDAO) {
        this.commodityDao = commodityDao;
        this.auditLogDAO = auditLogDAO;
    }

    /**
     * Registers a new commodity after validation and duplicate name checking.
     *
     * @param commodity The commodity to register.
     * @return Saved commodity with generated ID.
     */
    public Commodity registerCommodity(Commodity commodity) {
        ValidationResult validation = CommodityValidator.validate(commodity);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        if (commodityDao.existsByName(commodity.getName(), null)) {
            throw new IllegalArgumentException("A commodity with name '" + commodity.getName().trim() + "' already exists.");
        }

        Commodity saved = commodityDao.save(commodity);

        // Audit log
        Long currentUserId = UserSession.getInstance().getUserId();
        String newJson = String.format("{\"id\":%d,\"name\":\"%s\",\"unit\":\"%s\",\"status\":\"%s\"}",
                saved.getId(), escapeJson(saved.getName()), escapeJson(saved.getUnit()), saved.getStatus());

        auditLogDAO.log(new AuditLog(currentUserId, "COMMODITY_CREATED", MODULE_NAME,
                String.valueOf(saved.getId()), null, newJson, "Registered new commodity: " + saved.getName()));

        LOGGER.info("Commodity registered successfully: " + saved.getName() + " (ID: " + saved.getId() + ")");
        return saved;
    }

    /**
     * Updates an existing commodity after validation and duplicate name checking.
     *
     * @param commodity The commodity to update.
     * @return true if updated.
     */
    public boolean updateCommodity(Commodity commodity) {
        if (commodity.getId() == null) {
            throw new IllegalArgumentException("Cannot update commodity without ID");
        }

        ValidationResult validation = CommodityValidator.validate(commodity);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        if (commodityDao.existsByName(commodity.getName(), commodity.getId())) {
            throw new IllegalArgumentException("Another commodity with name '" + commodity.getName().trim() + "' already exists.");
        }

        Optional<Commodity> oldOpt = commodityDao.findById(commodity.getId());
        String oldJson = null;
        if (oldOpt.isPresent()) {
            Commodity old = oldOpt.get();
            oldJson = String.format("{\"name\":\"%s\",\"unit\":\"%s\",\"status\":\"%s\"}",
                    escapeJson(old.getName()), escapeJson(old.getUnit()), old.getStatus());
        }

        boolean updated = commodityDao.update(commodity);
        if (updated) {
            Long currentUserId = UserSession.getInstance().getUserId();
            String newJson = String.format("{\"name\":\"%s\",\"unit\":\"%s\",\"status\":\"%s\"}",
                    escapeJson(commodity.getName()), escapeJson(commodity.getUnit()), commodity.getStatus());

            auditLogDAO.log(new AuditLog(currentUserId, "COMMODITY_UPDATED", MODULE_NAME,
                    String.valueOf(commodity.getId()), oldJson, newJson, "Updated commodity: " + commodity.getName()));
        }

        return updated;
    }

    /**
     * Deactivates a commodity (sets status = INACTIVE).
     * Inactive commodities cannot be selected for new mandi bills or sales.
     *
     * @param commodityId The commodity ID.
     * @return true if deactivated.
     */
    public boolean deactivateCommodity(Long commodityId) {
        Optional<Commodity> commOpt = commodityDao.findById(commodityId);
        if (commOpt.isEmpty()) {
            throw new IllegalArgumentException("Commodity not found with ID: " + commodityId);
        }

        Commodity commodity = commOpt.get();
        boolean success = commodityDao.updateStatus(commodityId, "INACTIVE");
        if (success) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "COMMODITY_DEACTIVATED", MODULE_NAME,
                    String.valueOf(commodityId), "Deactivated commodity: " + commodity.getName());
        }

        return success;
    }

    /**
     * Reactivates an inactive commodity (sets status = ACTIVE).
     *
     * @param commodityId The commodity ID.
     * @return true if reactivated.
     */
    public boolean reactivateCommodity(Long commodityId) {
        Optional<Commodity> commOpt = commodityDao.findById(commodityId);
        if (commOpt.isEmpty()) {
            throw new IllegalArgumentException("Commodity not found with ID: " + commodityId);
        }

        Commodity commodity = commOpt.get();
        boolean success = commodityDao.updateStatus(commodityId, "ACTIVE");
        if (success) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "COMMODITY_REACTIVATED", MODULE_NAME,
                    String.valueOf(commodityId), "Reactivated commodity: " + commodity.getName());
        }

        return success;
    }

    /**
     * Permanently deletes a commodity if not referenced by any mandi bills or sales.
     *
     * @param commodityId The commodity ID.
     * @return true if deleted.
     */
    public boolean deleteCommodity(Long commodityId) {
        Optional<Commodity> commOpt = commodityDao.findById(commodityId);
        if (commOpt.isEmpty()) {
            throw new IllegalArgumentException("Commodity not found with ID: " + commodityId);
        }

        if (commodityDao.isCommodityInUse(commodityId)) {
            throw new IllegalStateException("Cannot delete commodity: It is referenced by existing bills or customer sales. You can deactivate it instead.");
        }

        Commodity commodity = commOpt.get();
        boolean deleted = commodityDao.delete(commodityId);
        if (deleted) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "COMMODITY_DELETED", MODULE_NAME,
                    String.valueOf(commodityId), "Deleted unused commodity: " + commodity.getName());
        }

        return deleted;
    }

    public boolean isCommodityInUse(Long commodityId) {
        return commodityDao.isCommodityInUse(commodityId);
    }

    public Optional<Commodity> getCommodityById(Long id) {
        return commodityDao.findById(id);
    }

    public Optional<Commodity> getCommodityByName(String name) {
        return commodityDao.findByName(name);
    }

    public List<Commodity> getAllCommodities() {
        return commodityDao.findAll();
    }

    public List<Commodity> getAllActiveCommodities() {
        return commodityDao.findAllActive();
    }

    public List<Commodity> searchCommodities(String query, String statusFilter, String sortBy) {
        return commodityDao.search(query, statusFilter, sortBy);
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ");
    }
}

