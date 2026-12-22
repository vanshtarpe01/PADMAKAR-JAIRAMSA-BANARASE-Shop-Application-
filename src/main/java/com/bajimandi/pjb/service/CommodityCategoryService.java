package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.CommodityCategoryDAO;
import com.bajimandi.pjb.dao.CommodityCategoryDAOImpl;
import com.bajimandi.pjb.dao.CommodityDao;
import com.bajimandi.pjb.dao.CommodityDaoImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.model.CommodityCategory;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service orchestrating business operations for Commodity Categories / Varieties.
 */
public class CommodityCategoryService {

    private static final Logger LOGGER = Logger.getLogger(CommodityCategoryService.class.getName());
    private static final String MODULE_NAME = "COMMODITY_CATEGORIES";

    private final CommodityCategoryDAO categoryDAO;
    private final CommodityDao commodityDAO;
    private final AuditLogDAO auditLogDAO;

    public CommodityCategoryService() {
        this(new CommodityCategoryDAOImpl(), new CommodityDaoImpl(), new AuditLogDAOImpl());
    }

    public CommodityCategoryService(CommodityCategoryDAO categoryDAO, CommodityDao commodityDAO, AuditLogDAO auditLogDAO) {
        this.categoryDAO = categoryDAO;
        this.commodityDAO = commodityDAO;
        this.auditLogDAO = auditLogDAO;
    }

    public Optional<CommodityCategory> getCategoryById(Long categoryId) {
        return categoryDAO.findById(categoryId);
    }

    public List<CommodityCategory> getCategoriesByCommodity(Long commodityId, boolean activeOnly) {
        return categoryDAO.findByCommodityId(commodityId, activeOnly);
    }

    public List<CommodityCategory> getActiveCategoriesByCommodity(Long commodityId) {
        return getCategoriesByCommodity(commodityId, true);
    }

    public List<CommodityCategory> searchCategories(String query, Long commodityId, String status) {
        return categoryDAO.findAll(query, commodityId, status);
    }

    public CommodityCategory createCategory(CommodityCategory category) {
        validateCategory(category, true);

        CommodityCategory created = categoryDAO.create(category);

        Long userId = UserSession.getInstance().getUserId();
        auditLogDAO.log(new AuditLog(userId, "CREATE_CATEGORY", MODULE_NAME,
                String.valueOf(created.getCategoryId()), null,
                String.format("{\"commodityId\":%d,\"name\":\"%s\"}", created.getCommodityId(), created.getCategoryName()),
                "Created commodity variety: " + created.getCategoryName()));

        LOGGER.info("Created commodity category: " + created.getCategoryName() + " for commodity ID " + created.getCommodityId());
        return created;
    }

    public CommodityCategory updateCategory(CommodityCategory category) {
        if (category == null || category.getCategoryId() == null) {
            throw new IllegalArgumentException("Cannot update category without valid ID");
        }

        validateCategory(category, false);

        boolean updated = categoryDAO.update(category);
        if (!updated) {
            throw new AppException("Failed to update commodity category in database.");
        }

        Long userId = UserSession.getInstance().getUserId();
        auditLogDAO.log(new AuditLog(userId, "UPDATE_CATEGORY", MODULE_NAME,
                String.valueOf(category.getCategoryId()), null,
                String.format("{\"name\":\"%s\",\"status\":\"%s\"}", category.getCategoryName(), category.getStatus()),
                "Updated commodity variety: " + category.getCategoryName()));

        LOGGER.info("Updated commodity category: " + category.getCategoryName() + " (ID: " + category.getCategoryId() + ")");
        return category;
    }

    public boolean setStatus(Long categoryId, String status) {
        if (categoryId == null) return false;

        String upper = (status != null) ? status.toUpperCase() : "ACTIVE";
        boolean ok = categoryDAO.updateStatus(categoryId, upper);
        if (ok) {
            Long userId = UserSession.getInstance().getUserId();
            auditLogDAO.log(new AuditLog(userId, "TOGGLE_STATUS", MODULE_NAME,
                    String.valueOf(categoryId), null,
                    String.format("{\"newStatus\":\"%s\"}", upper),
                    "Category status updated to: " + upper));
        }
        return ok;
    }

    public boolean deleteCategory(Long categoryId) {
        if (categoryId == null) return false;

        if (categoryDAO.isCategoryInUse(categoryId)) {
            throw new AppException("Cannot delete category because it has been used in mandi bills or sales. Please deactivate it instead.");
        }

        // Soft-deactivate if in use, or set status to INACTIVE
        return setStatus(categoryId, "INACTIVE");
    }

    private void validateCategory(CommodityCategory category, boolean isNew) {
        if (category == null) {
            throw new IllegalArgumentException("Category cannot be null");
        }
        if (category.getCommodityId() == null) {
            throw new AppException("Parent Commodity is required.");
        }
        if (category.getCategoryName() == null || category.getCategoryName().isBlank()) {
            throw new AppException("Category / Variety name is required.");
        }

        // Verify parent commodity exists
        Optional<Commodity> comm = commodityDAO.findById(category.getCommodityId());
        if (comm.isEmpty()) {
            throw new AppException("Selected parent commodity does not exist.");
        }

        // Check for duplicate name under the same commodity
        Long excludeId = isNew ? null : category.getCategoryId();
        if (categoryDAO.existsByName(category.getCommodityId(), category.getCategoryName(), excludeId)) {
            throw new AppException(String.format("A variety named '%s' already exists for %s.",
                    category.getCategoryName(), comm.get().getName()));
        }
    }
}
