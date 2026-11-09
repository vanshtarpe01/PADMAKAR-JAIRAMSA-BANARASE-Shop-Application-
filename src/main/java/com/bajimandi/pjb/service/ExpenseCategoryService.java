package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.ExpenseCategoryDao;
import com.bajimandi.pjb.dao.ExpenseCategoryDaoImpl;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.ExpenseCategory;
import com.bajimandi.pjb.validation.ExpenseCategoryValidator;
import com.bajimandi.pjb.validation.ValidationResult;

import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service managing expense category master records, validations, duplicate name detection,
 * reference integrity protection, deactivation, and audit logging.
 */
public class ExpenseCategoryService {

    private static final Logger LOGGER = Logger.getLogger(ExpenseCategoryService.class.getName());
    private static final String MODULE_NAME = "EXPENSE_MANAGEMENT";

    private final ExpenseCategoryDao expenseCategoryDao;
    private final AuditLogDAO auditLogDAO;

    public ExpenseCategoryService() {
        this(new ExpenseCategoryDaoImpl(), new AuditLogDAOImpl());
    }

    public ExpenseCategoryService(ExpenseCategoryDao expenseCategoryDao, AuditLogDAO auditLogDAO) {
        this.expenseCategoryDao = expenseCategoryDao;
        this.auditLogDAO = auditLogDAO;
    }

    /**
     * Registers a new expense category after validation and duplicate name checking.
     *
     * @param category The category to register.
     * @return Saved category with generated ID.
     */
    public ExpenseCategory registerCategory(ExpenseCategory category) {
        ValidationResult validation = ExpenseCategoryValidator.validate(category);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        if (expenseCategoryDao.existsByName(category.getCategoryName(), null)) {
            throw new IllegalArgumentException("An expense category with name '" + category.getCategoryName().trim() + "' already exists.");
        }

        ExpenseCategory saved = expenseCategoryDao.save(category);

        // Audit log
        Long currentUserId = UserSession.getInstance().getUserId();
        String newJson = String.format("{\"id\":%d,\"name\":\"%s\",\"status\":\"%s\"}",
                saved.getId(), escapeJson(saved.getCategoryName()), saved.getStatus());

        auditLogDAO.log(new AuditLog(currentUserId, "EXPENSE_CATEGORY_CREATED", MODULE_NAME,
                String.valueOf(saved.getId()), null, newJson, "Registered new expense category: " + saved.getCategoryName()));

        LOGGER.info("Expense category registered successfully: " + saved.getCategoryName() + " (ID: " + saved.getId() + ")");
        return saved;
    }

    /**
     * Updates an existing expense category after validation and duplicate name checking.
     *
     * @param category The category to update.
     * @return true if updated.
     */
    public boolean updateCategory(ExpenseCategory category) {
        if (category.getId() == null) {
            throw new IllegalArgumentException("Cannot update expense category without ID");
        }

        ValidationResult validation = ExpenseCategoryValidator.validate(category);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Validation failed: " + validation.getAllErrorsJoined());
        }

        if (expenseCategoryDao.existsByName(category.getCategoryName(), category.getId())) {
            throw new IllegalArgumentException("Another expense category with name '" + category.getCategoryName().trim() + "' already exists.");
        }

        Optional<ExpenseCategory> oldOpt = expenseCategoryDao.findById(category.getId());
        String oldJson = null;
        if (oldOpt.isPresent()) {
            ExpenseCategory old = oldOpt.get();
            oldJson = String.format("{\"name\":\"%s\",\"status\":\"%s\"}",
                    escapeJson(old.getCategoryName()), old.getStatus());
        }

        boolean updated = expenseCategoryDao.update(category);
        if (updated) {
            Long currentUserId = UserSession.getInstance().getUserId();
            String newJson = String.format("{\"name\":\"%s\",\"status\":\"%s\"}",
                    escapeJson(category.getCategoryName()), category.getStatus());

            auditLogDAO.log(new AuditLog(currentUserId, "EXPENSE_CATEGORY_UPDATED", MODULE_NAME,
                    String.valueOf(category.getId()), oldJson, newJson, "Updated expense category: " + category.getCategoryName()));
        }

        return updated;
    }

    /**
     * Deactivates an expense category (sets status = INACTIVE).
     * Inactive categories cannot be selected for new mandi bills.
     *
     * @param categoryId The category ID.
     * @return true if deactivated.
     */
    public boolean deactivateCategory(Long categoryId) {
        Optional<ExpenseCategory> catOpt = expenseCategoryDao.findById(categoryId);
        if (catOpt.isEmpty()) {
            throw new IllegalArgumentException("Expense category not found with ID: " + categoryId);
        }

        ExpenseCategory category = catOpt.get();
        boolean success = expenseCategoryDao.updateStatus(categoryId, "INACTIVE");
        if (success) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "EXPENSE_CATEGORY_DEACTIVATED", MODULE_NAME,
                    String.valueOf(categoryId), "Deactivated expense category: " + category.getCategoryName());
        }

        return success;
    }

    /**
     * Reactivates an inactive expense category (sets status = ACTIVE).
     *
     * @param categoryId The category ID.
     * @return true if reactivated.
     */
    public boolean reactivateCategory(Long categoryId) {
        Optional<ExpenseCategory> catOpt = expenseCategoryDao.findById(categoryId);
        if (catOpt.isEmpty()) {
            throw new IllegalArgumentException("Expense category not found with ID: " + categoryId);
        }

        ExpenseCategory category = catOpt.get();
        boolean success = expenseCategoryDao.updateStatus(categoryId, "ACTIVE");
        if (success) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "EXPENSE_CATEGORY_REACTIVATED", MODULE_NAME,
                    String.valueOf(categoryId), "Reactivated expense category: " + category.getCategoryName());
        }

        return success;
    }

    /**
     * Permanently deletes an expense category if not referenced by any mandi bills.
     *
     * @param categoryId The category ID.
     * @return true if deleted.
     */
    public boolean deleteCategory(Long categoryId) {
        Optional<ExpenseCategory> catOpt = expenseCategoryDao.findById(categoryId);
        if (catOpt.isEmpty()) {
            throw new IllegalArgumentException("Expense category not found with ID: " + categoryId);
        }

        if (expenseCategoryDao.isExpenseCategoryInUse(categoryId)) {
            throw new IllegalStateException("Cannot delete expense category: It is referenced by existing mandi bills. You can deactivate it instead.");
        }

        ExpenseCategory category = catOpt.get();
        boolean deleted = expenseCategoryDao.delete(categoryId);
        if (deleted) {
            Long currentUserId = UserSession.getInstance().getUserId();
            auditLogDAO.logEvent(currentUserId, "EXPENSE_CATEGORY_DELETED", MODULE_NAME,
                    String.valueOf(categoryId), "Deleted unused expense category: " + category.getCategoryName());
        }

        return deleted;
    }

    public boolean isCategoryInUse(Long categoryId) {
        return expenseCategoryDao.isExpenseCategoryInUse(categoryId);
    }

    public Optional<ExpenseCategory> getCategoryById(Long id) {
        return expenseCategoryDao.findById(id);
    }

    public Optional<ExpenseCategory> getCategoryByName(String name) {
        return expenseCategoryDao.findByName(name);
    }

    public List<ExpenseCategory> getAllCategories() {
        return expenseCategoryDao.findAll();
    }

    public List<ExpenseCategory> getAllActiveCategories() {
        return expenseCategoryDao.findAllActive();
    }

    public List<ExpenseCategory> searchCategories(String query, String statusFilter, String sortBy) {
        return expenseCategoryDao.search(query, statusFilter, sortBy);
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ");
    }
}

