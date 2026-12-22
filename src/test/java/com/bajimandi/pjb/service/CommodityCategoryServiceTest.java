package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.CommodityCategoryDAO;
import com.bajimandi.pjb.dao.CommodityDao;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.model.CommodityCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Commodity Category & Variety Service Tests")
class CommodityCategoryServiceTest {

    private FakeCategoryDAO fakeCategoryDAO;
    private FakeCommodityDAO fakeCommodityDAO;
    private FakeAuditDAO fakeAuditDAO;
    private CommodityCategoryService categoryService;

    @BeforeEach
    void setUp() {
        fakeCategoryDAO = new FakeCategoryDAO();
        fakeCommodityDAO = new FakeCommodityDAO();
        fakeAuditDAO = new FakeAuditDAO();
        categoryService = new CommodityCategoryService(fakeCategoryDAO, fakeCommodityDAO, fakeAuditDAO);
    }

    @Test
    @DisplayName("Should successfully create a new commodity variety")
    void testCreateCategorySuccess() {
        Commodity commodity = new Commodity();
        commodity.setId(1L);
        commodity.setName("Brinjal");
        commodity.setMarathiName("वांगे");
        fakeCommodityDAO.save(commodity);

        CommodityCategory toCreate = new CommodityCategory(1L, "Gavrani", "गावराणी", "Local breed");
        CommodityCategory created = categoryService.createCategory(toCreate);

        assertNotNull(created);
        assertNotNull(created.getCategoryId());
        assertEquals("Gavrani", created.getCategoryName());
        assertEquals("गावराणी", created.getMarathiName());
        assertTrue(created.isActive());
    }

    @Test
    @DisplayName("Should prevent creating duplicate variety under same commodity")
    void testDuplicateVarietyRejection() {
        Commodity commodity = new Commodity();
        commodity.setId(1L);
        commodity.setName("Brinjal");
        fakeCommodityDAO.save(commodity);

        CommodityCategory first = new CommodityCategory(1L, "Gavrani", "गावराणी", null);
        categoryService.createCategory(first);

        CommodityCategory duplicate = new CommodityCategory(1L, "Gavrani", "गावराणी", null);
        AppException ex = assertThrows(AppException.class, () -> categoryService.createCategory(duplicate));
        assertTrue(ex.getMessage().contains("already exists"), "Error should state variety already exists");
    }

    @Test
    @DisplayName("Should prevent deleting variety that has been used in transactions")
    void testPreventDeleteUsedVariety() {
        Commodity commodity = new Commodity();
        commodity.setId(1L);
        commodity.setName("Brinjal");
        fakeCommodityDAO.save(commodity);

        CommodityCategory cat = categoryService.createCategory(new CommodityCategory(1L, "Gavrani", "गावराणी", null));
        fakeCategoryDAO.setInUse(cat.getCategoryId(), true);

        AppException ex = assertThrows(AppException.class, () -> categoryService.deleteCategory(cat.getCategoryId()));
        assertTrue(ex.getMessage().contains("used in mandi bills"), "Should explain why deletion is blocked");
    }

    @Test
    @DisplayName("Should allow deactivating variety that is unused")
    void testDeactivateUnusedVariety() {
        Commodity commodity = new Commodity();
        commodity.setId(1L);
        commodity.setName("Brinjal");
        fakeCommodityDAO.save(commodity);

        CommodityCategory cat = categoryService.createCategory(new CommodityCategory(1L, "Gavrani", "गावराणी", null));
        fakeCategoryDAO.setInUse(cat.getCategoryId(), false);

        boolean result = categoryService.deleteCategory(cat.getCategoryId());
        assertTrue(result);

        Optional<CommodityCategory> fetched = categoryService.getCategoryById(cat.getCategoryId());
        assertTrue(fetched.isPresent());
        assertEquals("INACTIVE", fetched.get().getStatus());
    }

    @Test
    @DisplayName("Should retrieve active categories by commodity ID")
    void testGetActiveCategoriesByCommodity() {
        Commodity commodity = new Commodity();
        commodity.setId(1L);
        commodity.setName("Brinjal");
        fakeCommodityDAO.save(commodity);

        categoryService.createCategory(new CommodityCategory(1L, "Gavrani", "गावराणी", null));
        CommodityCategory cat2 = categoryService.createCategory(new CommodityCategory(1L, "Aghori", "आगोरी", null));

        // Deactivate cat2
        categoryService.setStatus(cat2.getCategoryId(), "INACTIVE");

        List<CommodityCategory> activeList = categoryService.getActiveCategoriesByCommodity(1L);
        assertEquals(1, activeList.size());
        assertEquals("Gavrani", activeList.get(0).getCategoryName());
    }

    // --- Fake In-Memory DAOs ---

    private static class FakeCategoryDAO implements CommodityCategoryDAO {
        private final Map<Long, CommodityCategory> storage = new HashMap<>();
        private final Set<Long> inUseSet = new HashSet<>();
        private long seq = 1;

        void setInUse(Long id, boolean inUse) {
            if (inUse) inUseSet.add(id);
            else inUseSet.remove(id);
        }

        @Override
        public Optional<CommodityCategory> findById(Long categoryId) {
            return Optional.ofNullable(storage.get(categoryId));
        }

        @Override
        public List<CommodityCategory> findByCommodityId(Long commodityId, boolean activeOnly) {
            List<CommodityCategory> list = new ArrayList<>();
            for (CommodityCategory c : storage.values()) {
                if (c.getCommodityId().equals(commodityId)) {
                    if (!activeOnly || c.isActive()) {
                        list.add(c);
                    }
                }
            }
            return list;
        }

        @Override
        public List<CommodityCategory> findAll(String query, Long commodityId, String status) {
            return new ArrayList<>(storage.values());
        }

        @Override
        public CommodityCategory create(CommodityCategory category) {
            category.setCategoryId(seq++);
            storage.put(category.getCategoryId(), category);
            return category;
        }

        @Override
        public boolean update(CommodityCategory category) {
            storage.put(category.getCategoryId(), category);
            return true;
        }

        @Override
        public boolean updateStatus(Long categoryId, String status) {
            CommodityCategory c = storage.get(categoryId);
            if (c != null) {
                c.setStatus(status);
                return true;
            }
            return false;
        }

        @Override
        public boolean existsByName(Long commodityId, String name, Long excludeId) {
            for (CommodityCategory c : storage.values()) {
                if (c.getCommodityId().equals(commodityId) && c.getCategoryName().equalsIgnoreCase(name)) {
                    if (excludeId == null || !c.getCategoryId().equals(excludeId)) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public boolean isCategoryInUse(Long categoryId) {
            return inUseSet.contains(categoryId);
        }
    }

    private static class FakeCommodityDAO implements CommodityDao {
        private final Map<Long, Commodity> storage = new HashMap<>();

        @Override
        public Optional<Commodity> findById(Long id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override
        public Optional<Commodity> findByName(String name) {
            return storage.values().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst();
        }

        @Override
        public List<Commodity> findAll() { return new ArrayList<>(storage.values()); }

        @Override
        public List<Commodity> findAllActive() { return new ArrayList<>(storage.values()); }

        @Override
        public List<Commodity> search(String query, String statusFilter, String sortBy) { return new ArrayList<>(storage.values()); }

        @Override
        public boolean existsByName(String name, Long excludeId) { return false; }

        @Override
        public boolean isCommodityInUse(Long commodityId) { return false; }

        @Override
        public Commodity save(Commodity commodity) {
            storage.put(commodity.getId(), commodity);
            return commodity;
        }

        @Override
        public boolean update(Commodity commodity) {
            storage.put(commodity.getId(), commodity);
            return true;
        }

        @Override
        public boolean updateStatus(Long commodityId, String status) { return true; }

        @Override
        public boolean softDelete(Long id) { return true; }

        @Override
        public boolean delete(Long commodityId) { return true; }
    }

    private static class FakeAuditDAO implements AuditLogDAO {
        @Override
        public void log(AuditLog log) {}

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {}
    }
}
