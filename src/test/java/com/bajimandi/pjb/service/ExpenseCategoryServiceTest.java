package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.ExpenseCategoryDao;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.ExpenseCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ExpenseCategoryService Unit Tests")
class ExpenseCategoryServiceTest {

    private StubExpenseCategoryDao stubDao;
    private StubAuditLogDao stubAuditDao;
    private ExpenseCategoryService expenseCategoryService;

    @BeforeEach
    void setUp() {
        stubDao = new StubExpenseCategoryDao();
        stubAuditDao = new StubAuditLogDao();
        expenseCategoryService = new ExpenseCategoryService(stubDao, stubAuditDao);
    }

    @Test
    @DisplayName("registerCategory should validate, save, and log audit entry")
    void testRegisterCategorySuccess() {
        ExpenseCategory cat = new ExpenseCategory("Hamali", "हमाली", "Loading charges", "ACTIVE");
        ExpenseCategory saved = expenseCategoryService.registerCategory(cat);

        assertNotNull(saved.getId());
        assertEquals("Hamali", saved.getCategoryName());
        assertTrue(saved.isActive());

        assertEquals(1, stubAuditDao.loggedAudits.size());
        AuditLog audit = stubAuditDao.loggedAudits.get(0);
        assertEquals("EXPENSE_CATEGORY_CREATED", audit.getActionType());
        assertEquals("EXPENSE_MANAGEMENT", audit.getModuleName());
        assertEquals(String.valueOf(saved.getId()), audit.getRecordId());
    }

    @Test
    @DisplayName("registerCategory should fail on invalid validation")
    void testRegisterCategoryValidationFailure() {
        ExpenseCategory invalid = new ExpenseCategory("", "हमाली");
        assertThrows(IllegalArgumentException.class, () -> expenseCategoryService.registerCategory(invalid));
    }

    @Test
    @DisplayName("registerCategory should fail if category name already exists")
    void testRegisterCategoryDuplicateName() {
        ExpenseCategory existing = new ExpenseCategory("Mapai", "तोलाई");
        expenseCategoryService.registerCategory(existing);

        ExpenseCategory duplicate = new ExpenseCategory("mapai", "मापाई");
        assertThrows(IllegalArgumentException.class, () -> expenseCategoryService.registerCategory(duplicate));
    }

    @Test
    @DisplayName("updateCategory should update and log audit trail")
    void testUpdateCategorySuccess() {
        ExpenseCategory cat = new ExpenseCategory("Vehicle Rent", "भाडे");
        ExpenseCategory saved = expenseCategoryService.registerCategory(cat);

        saved.setCategoryName("Freight / Vehicle Rent");
        saved.setMarathiName("वाहतूक गाडी भाडे");
        boolean updated = expenseCategoryService.updateCategory(saved);

        assertTrue(updated);
        assertEquals(2, stubAuditDao.loggedAudits.size());
        AuditLog updateAudit = stubAuditDao.loggedAudits.get(1);
        assertEquals("EXPENSE_CATEGORY_UPDATED", updateAudit.getActionType());
    }

    @Test
    @DisplayName("updateCategory should reject duplicate name of another category")
    void testUpdateCategoryDuplicateName() {
        ExpenseCategory c1 = expenseCategoryService.registerCategory(new ExpenseCategory("Hamali", "हमाली"));
        ExpenseCategory c2 = expenseCategoryService.registerCategory(new ExpenseCategory("Mapai", "मापाई"));

        c2.setCategoryName("Hamali");
        assertThrows(IllegalArgumentException.class, () -> expenseCategoryService.updateCategory(c2));
    }

    @Test
    @DisplayName("deactivateCategory should set status to INACTIVE and log event")
    void testDeactivateCategory() {
        ExpenseCategory cat = expenseCategoryService.registerCategory(new ExpenseCategory("Vehicle Slip", "पावती"));
        boolean deactivated = expenseCategoryService.deactivateCategory(cat.getId());

        assertTrue(deactivated);
        ExpenseCategory updated = expenseCategoryService.getCategoryById(cat.getId()).orElseThrow();
        assertEquals("INACTIVE", updated.getStatus());
        assertFalse(updated.isActive());

        assertTrue(stubAuditDao.loggedEvents.stream().anyMatch(e -> "EXPENSE_CATEGORY_DEACTIVATED".equals(e.getActionType())));
    }

    @Test
    @DisplayName("reactivateCategory should set status to ACTIVE and log event")
    void testReactivateCategory() {
        ExpenseCategory cat = expenseCategoryService.registerCategory(new ExpenseCategory("Adhat Charges", "अडत"));
        expenseCategoryService.deactivateCategory(cat.getId());

        boolean reactivated = expenseCategoryService.reactivateCategory(cat.getId());
        assertTrue(reactivated);

        ExpenseCategory updated = expenseCategoryService.getCategoryById(cat.getId()).orElseThrow();
        assertTrue(updated.isActive());
        assertTrue(stubAuditDao.loggedEvents.stream().anyMatch(e -> "EXPENSE_CATEGORY_REACTIVATED".equals(e.getActionType())));
    }

    @Test
    @DisplayName("deleteCategory should fail if category is in use by bills")
    void testDeleteCategoryInUse() {
        ExpenseCategory cat = expenseCategoryService.registerCategory(new ExpenseCategory("Other Expenses", "इतर खर्च"));
        stubDao.inUseSet.add(cat.getId());

        assertThrows(IllegalStateException.class, () -> expenseCategoryService.deleteCategory(cat.getId()));
    }

    @Test
    @DisplayName("deleteCategory should succeed if category is not in use")
    void testDeleteCategoryNotInUse() {
        ExpenseCategory cat = expenseCategoryService.registerCategory(new ExpenseCategory("Temporary Cess", "सेस"));

        boolean deleted = expenseCategoryService.deleteCategory(cat.getId());
        assertTrue(deleted);
        assertTrue(expenseCategoryService.getCategoryById(cat.getId()).isEmpty());
        assertTrue(stubAuditDao.loggedEvents.stream().anyMatch(e -> "EXPENSE_CATEGORY_DELETED".equals(e.getActionType())));
    }

    // --- In-Memory Stubs ---

    private static class StubExpenseCategoryDao implements ExpenseCategoryDao {
        private final Map<Long, ExpenseCategory> storage = new LinkedHashMap<>();
        private final Set<Long> inUseSet = new HashSet<>();
        private long idGen = 200L;

        @Override
        public Optional<ExpenseCategory> findById(Long id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override
        public Optional<ExpenseCategory> findByName(String name) {
            return storage.values().stream()
                    .filter(c -> c.getCategoryName() != null && c.getCategoryName().trim().equalsIgnoreCase(name.trim()))
                    .findFirst();
        }

        @Override
        public List<ExpenseCategory> findAll() {
            return new ArrayList<>(storage.values());
        }

        @Override
        public List<ExpenseCategory> findAllActive() {
            return storage.values().stream().filter(ExpenseCategory::isActive).toList();
        }

        @Override
        public List<ExpenseCategory> search(String query, String statusFilter, String sortBy) {
            return storage.values().stream()
                    .filter(c -> {
                        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter) && !statusFilter.equalsIgnoreCase(c.getStatus())) {
                            return false;
                        }
                        if (query != null && !query.isBlank()) {
                            String q = query.toLowerCase();
                            return (c.getCategoryName() != null && c.getCategoryName().toLowerCase().contains(q)) ||
                                   (c.getMarathiName() != null && c.getMarathiName().toLowerCase().contains(q));
                        }
                        return true;
                    })
                    .toList();
        }

        @Override
        public boolean existsByName(String name, Long excludeId) {
            return storage.values().stream()
                    .filter(c -> excludeId == null || !excludeId.equals(c.getId()))
                    .anyMatch(c -> c.getCategoryName() != null && c.getCategoryName().trim().equalsIgnoreCase(name.trim()));
        }

        @Override
        public boolean isExpenseCategoryInUse(Long categoryId) {
            return inUseSet.contains(categoryId);
        }

        @Override
        public ExpenseCategory save(ExpenseCategory category) {
            category.setId(++idGen);
            storage.put(category.getId(), category);
            return category;
        }

        @Override
        public boolean update(ExpenseCategory category) {
            if (storage.containsKey(category.getId())) {
                storage.put(category.getId(), category);
                return true;
            }
            return false;
        }

        @Override
        public boolean updateStatus(Long categoryId, String status) {
            ExpenseCategory c = storage.get(categoryId);
            if (c != null) {
                c.setStatus(status);
                return true;
            }
            return false;
        }

        @Override
        public boolean delete(Long categoryId) {
            return storage.remove(categoryId) != null;
        }
    }

    private static class StubAuditLogDao implements AuditLogDAO {
        final List<AuditLog> loggedAudits = new ArrayList<>();
        final List<AuditLog> loggedEvents = new ArrayList<>();

        @Override
        public void log(AuditLog log) {
            loggedAudits.add(log);
        }

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
            AuditLog log = new AuditLog(userId, actionType, moduleName, recordId, null, null, description);
            loggedEvents.add(log);
        }
    }
}
