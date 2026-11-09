package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.CommodityDao;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Commodity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CommodityService Unit Tests")
class CommodityServiceTest {

    private StubCommodityDao stubDao;
    private StubAuditLogDao stubAuditDao;
    private CommodityService commodityService;

    @BeforeEach
    void setUp() {
        stubDao = new StubCommodityDao();
        stubAuditDao = new StubAuditLogDao();
        commodityService = new CommodityService(stubDao, stubAuditDao);
    }

    @Test
    @DisplayName("registerCommodity should validate, save, and log audit entry")
    void testRegisterCommoditySuccess() {
        Commodity c = new Commodity("Wheat", "गहू", "KG", "ACTIVE");
        Commodity saved = commodityService.registerCommodity(c);

        assertNotNull(saved.getId());
        assertEquals("Wheat", saved.getName());
        assertTrue(saved.isActive());

        assertEquals(1, stubAuditDao.loggedAudits.size());
        AuditLog audit = stubAuditDao.loggedAudits.get(0);
        assertEquals("COMMODITY_CREATED", audit.getActionType());
        assertEquals("COMMODITY_MANAGEMENT", audit.getModuleName());
        assertEquals(String.valueOf(saved.getId()), audit.getRecordId());
    }

    @Test
    @DisplayName("registerCommodity should fail on invalid validation")
    void testRegisterCommodityValidationFailure() {
        Commodity invalid = new Commodity("", "गहू", "KG", "ACTIVE");
        assertThrows(IllegalArgumentException.class, () -> commodityService.registerCommodity(invalid));
    }

    @Test
    @DisplayName("registerCommodity should fail if commodity name already exists")
    void testRegisterCommodityDuplicateName() {
        Commodity existing = new Commodity("Soybean", "सोयाबीन", "KG", "ACTIVE");
        commodityService.registerCommodity(existing);

        Commodity duplicate = new Commodity("soybean", "सोयाबीन", "KG", "ACTIVE");
        assertThrows(IllegalArgumentException.class, () -> commodityService.registerCommodity(duplicate));
    }

    @Test
    @DisplayName("updateCommodity should update and log audit trail")
    void testUpdateCommoditySuccess() {
        Commodity c = new Commodity("Gram", "हरभरा", "KG", "ACTIVE");
        Commodity saved = commodityService.registerCommodity(c);

        saved.setMarathiName("चना / हरभरा");
        saved.setUnit("QUINTAL");
        boolean updated = commodityService.updateCommodity(saved);

        assertTrue(updated);
        assertEquals(2, stubAuditDao.loggedAudits.size());
        AuditLog updateAudit = stubAuditDao.loggedAudits.get(1);
        assertEquals("COMMODITY_UPDATED", updateAudit.getActionType());
    }

    @Test
    @DisplayName("updateCommodity should reject duplicate name of another commodity")
    void testUpdateCommodityDuplicateName() {
        Commodity c1 = commodityService.registerCommodity(new Commodity("Wheat", "गहू", "KG", "ACTIVE"));
        Commodity c2 = commodityService.registerCommodity(new Commodity("Maize", "मका", "KG", "ACTIVE"));

        c2.setName("Wheat");
        assertThrows(IllegalArgumentException.class, () -> commodityService.updateCommodity(c2));
    }

    @Test
    @DisplayName("deactivateCommodity should set status to INACTIVE and log event")
    void testDeactivateCommodity() {
        Commodity c = commodityService.registerCommodity(new Commodity("Tur", "तूर", "KG", "ACTIVE"));
        boolean deactivated = commodityService.deactivateCommodity(c.getId());

        assertTrue(deactivated);
        Commodity updated = commodityService.getCommodityById(c.getId()).orElseThrow();
        assertEquals("INACTIVE", updated.getStatus());
        assertFalse(updated.isActive());

        assertTrue(stubAuditDao.loggedEvents.stream().anyMatch(e -> "COMMODITY_DEACTIVATED".equals(e.getActionType())));
    }

    @Test
    @DisplayName("reactivateCommodity should set status to ACTIVE and log event")
    void testReactivateCommodity() {
        Commodity c = commodityService.registerCommodity(new Commodity("Moong", "मूग", "KG", "ACTIVE"));
        commodityService.deactivateCommodity(c.getId());

        boolean reactivated = commodityService.reactivateCommodity(c.getId());
        assertTrue(reactivated);

        Commodity updated = commodityService.getCommodityById(c.getId()).orElseThrow();
        assertTrue(updated.isActive());
        assertTrue(stubAuditDao.loggedEvents.stream().anyMatch(e -> "COMMODITY_REACTIVATED".equals(e.getActionType())));
    }

    @Test
    @DisplayName("deleteCommodity should fail if commodity is in use by bills or sales")
    void testDeleteCommodityInUse() {
        Commodity c = commodityService.registerCommodity(new Commodity("Urad", "उडीद", "KG", "ACTIVE"));
        stubDao.inUseSet.add(c.getId());

        assertThrows(IllegalStateException.class, () -> commodityService.deleteCommodity(c.getId()));
    }

    @Test
    @DisplayName("deleteCommodity should succeed if commodity is not in use")
    void testDeleteCommodityNotInUse() {
        Commodity c = commodityService.registerCommodity(new Commodity("Groundnut", "भुईमूग", "KG", "ACTIVE"));

        boolean deleted = commodityService.deleteCommodity(c.getId());
        assertTrue(deleted);
        assertTrue(commodityService.getCommodityById(c.getId()).isEmpty());
        assertTrue(stubAuditDao.loggedEvents.stream().anyMatch(e -> "COMMODITY_DELETED".equals(e.getActionType())));
    }

    // --- In-Memory Stubs ---

    private static class StubCommodityDao implements CommodityDao {
        private final Map<Long, Commodity> storage = new LinkedHashMap<>();
        private final Set<Long> inUseSet = new HashSet<>();
        private long idGen = 100L;

        @Override
        public Optional<Commodity> findById(Long id) {
            return Optional.ofNullable(storage.get(id));
        }

        @Override
        public Optional<Commodity> findByName(String name) {
            return storage.values().stream()
                    .filter(c -> c.getName() != null && c.getName().trim().equalsIgnoreCase(name.trim()))
                    .findFirst();
        }

        @Override
        public List<Commodity> findAll() {
            return new ArrayList<>(storage.values());
        }

        @Override
        public List<Commodity> findAllActive() {
            return storage.values().stream().filter(Commodity::isActive).toList();
        }

        @Override
        public List<Commodity> search(String query, String statusFilter, String sortBy) {
            return storage.values().stream()
                    .filter(c -> {
                        if (statusFilter != null && !"ALL".equalsIgnoreCase(statusFilter) && !statusFilter.equalsIgnoreCase(c.getStatus())) {
                            return false;
                        }
                        if (query != null && !query.isBlank()) {
                            String q = query.toLowerCase();
                            return (c.getName() != null && c.getName().toLowerCase().contains(q)) ||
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
                    .anyMatch(c -> c.getName() != null && c.getName().trim().equalsIgnoreCase(name.trim()));
        }

        @Override
        public boolean isCommodityInUse(Long commodityId) {
            return inUseSet.contains(commodityId);
        }

        @Override
        public Commodity save(Commodity commodity) {
            commodity.setId(++idGen);
            storage.put(commodity.getId(), commodity);
            return commodity;
        }

        @Override
        public boolean update(Commodity commodity) {
            if (storage.containsKey(commodity.getId())) {
                storage.put(commodity.getId(), commodity);
                return true;
            }
            return false;
        }

        @Override
        public boolean updateStatus(Long commodityId, String status) {
            Commodity c = storage.get(commodityId);
            if (c != null) {
                c.setStatus(status);
                return true;
            }
            return false;
        }

        @Override
        public boolean softDelete(Long id) {
            return updateStatus(id, "INACTIVE");
        }

        @Override
        public boolean delete(Long commodityId) {
            return storage.remove(commodityId) != null;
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
