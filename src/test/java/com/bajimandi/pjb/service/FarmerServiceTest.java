package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.FarmerDao;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerFinancialSummary;
import com.bajimandi.pjb.model.FarmerLedgerItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FarmerServiceTest {

    private StubFarmerDao stubFarmerDao;
    private StubAuditLogDao stubAuditLogDao;
    private FarmerService farmerService;

    @BeforeEach
    void setUp() {
        stubFarmerDao = new StubFarmerDao();
        stubAuditLogDao = new StubAuditLogDao();
        farmerService = new FarmerService(stubFarmerDao, stubAuditLogDao);
    }

    @Test
    @DisplayName("registerFarmer should validate, save, and log audit entry")
    void testRegisterFarmerSuccess() {
        Farmer farmer = new Farmer();
        farmer.setName("Kashinath Patil");
        farmer.setMobile("9822114477");
        farmer.setVillage("Shirpur");

        Farmer registered = farmerService.registerFarmer(farmer);

        assertNotNull(registered.getId());
        assertEquals("Kashinath Patil", registered.getName());
        assertTrue(registered.isActive());

        // Verify audit log
        assertEquals(1, stubAuditLogDao.loggedAudits.size());
        AuditLog audit = stubAuditLogDao.loggedAudits.get(0);
        assertEquals("FARMER_CREATED", audit.getActionType());
        assertEquals("FARMER_MANAGEMENT", audit.getModuleName());
        assertEquals(String.valueOf(registered.getId()), audit.getRecordId());
    }

    @Test
    @DisplayName("registerFarmer should throw on invalid inputs")
    void testRegisterFarmerValidationFailure() {
        Farmer emptyName = new Farmer();
        emptyName.setName("");
        emptyName.setVillage("Shirpur");

        assertThrows(IllegalArgumentException.class, () -> farmerService.registerFarmer(emptyName));

        Farmer invalidMobile = new Farmer();
        invalidMobile.setName("Valid Name");
        invalidMobile.setVillage("Shirpur");
        invalidMobile.setMobile("12345"); // Invalid phone

        assertThrows(IllegalArgumentException.class, () -> farmerService.registerFarmer(invalidMobile));
    }

    @Test
    @DisplayName("checkDuplicates should find farmers with matching name or mobile")
    void testCheckDuplicates() {
        Farmer existing = new Farmer();
        existing.setId(1L);
        existing.setName("Dinkar Shinde");
        existing.setMobile("9822001122");
        existing.setVillage("Pimpalgaon");
        stubFarmerDao.save(existing);

        Farmer candidateSameMobile = new Farmer();
        candidateSameMobile.setName("Sunil Shinde");
        candidateSameMobile.setMobile("9822001122");
        candidateSameMobile.setVillage("Pimpalgaon");

        List<Farmer> dupes = farmerService.checkDuplicates(candidateSameMobile);
        assertFalse(dupes.isEmpty());
        assertEquals("Dinkar Shinde", dupes.get(0).getName());

        Farmer candidateDifferent = new Farmer();
        candidateDifferent.setName("Gopalrao Deshmukh");
        candidateDifferent.setMobile("9822998877");
        candidateDifferent.setVillage("Dindori");

        List<Farmer> noDupes = farmerService.checkDuplicates(candidateDifferent);
        assertTrue(noDupes.isEmpty());
    }

    @Test
    @DisplayName("updateFarmer should validate, update DB, and log audit entry")
    void testUpdateFarmerSuccess() {
        Farmer existing = new Farmer();
        existing.setName("Bhaurao Patil");
        existing.setMobile("9822334455");
        existing.setVillage("Sinnar");
        Farmer saved = stubFarmerDao.save(existing);

        saved.setMobile("9822999999");
        saved.setVillage("Nashik Road");

        boolean updated = farmerService.updateFarmer(saved);
        assertTrue(updated);

        Farmer fromDb = stubFarmerDao.findById(saved.getId()).orElseThrow();
        assertEquals("9822999999", fromDb.getMobile());
        assertEquals("Nashik Road", fromDb.getVillage());

        assertEquals(1, stubAuditLogDao.loggedAudits.size());
        AuditLog audit = stubAuditLogDao.loggedAudits.get(0);
        assertEquals("FARMER_UPDATED", audit.getActionType());
    }

    @Test
    @DisplayName("deactivateFarmer should succeed if balance is zero")
    void testDeactivateZeroBalance() {
        Farmer farmer = new Farmer();
        farmer.setName("Pandurang More");
        farmer.setVillage("Niphad");
        Farmer saved = stubFarmerDao.save(farmer);

        stubFarmerDao.setFinancialSummary(saved.getId(), FarmerFinancialSummary.empty());

        boolean deactivated = farmerService.deactivateFarmer(saved.getId(), false);
        assertTrue(deactivated);

        Farmer fromDb = stubFarmerDao.findById(saved.getId()).orElseThrow();
        assertFalse(fromDb.isActive());
        assertEquals("INACTIVE", fromDb.getStatus());

        assertEquals(1, stubAuditLogDao.loggedEvents.size());
        assertEquals("FARMER_DEACTIVATED", stubAuditLogDao.loggedEvents.get(0).actionType);
    }

    @Test
    @DisplayName("deactivateFarmer should reject unforced deactivation if outstanding balance exists")
    void testDeactivateWithOutstandingBalanceWithoutForce() {
        Farmer farmer = new Farmer();
        farmer.setName("Vitthalrao Jagtap");
        farmer.setVillage("Yeola");
        Farmer saved = stubFarmerDao.save(farmer);

        // Pending balance of ₹ 15,000
        FarmerFinancialSummary summaryWithBalance = new FarmerFinancialSummary(
                new BigDecimal("15000.00"), 2, BigDecimal.ZERO, BigDecimal.ZERO
        );
        stubFarmerDao.setFinancialSummary(saved.getId(), summaryWithBalance);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                farmerService.deactivateFarmer(saved.getId(), false));

        assertTrue(ex.getMessage().contains("unresolved financial balance"));
        assertTrue(stubFarmerDao.findById(saved.getId()).orElseThrow().isActive());
    }

    @Test
    @DisplayName("deactivateFarmer should succeed when explicitly forced with outstanding balance")
    void testDeactivateWithOutstandingBalanceForced() {
        Farmer farmer = new Farmer();
        farmer.setName("Vitthalrao Jagtap");
        farmer.setVillage("Yeola");
        Farmer saved = stubFarmerDao.save(farmer);

        FarmerFinancialSummary summaryWithBalance = new FarmerFinancialSummary(
                new BigDecimal("15000.00"), 2, BigDecimal.ZERO, BigDecimal.ZERO
        );
        stubFarmerDao.setFinancialSummary(saved.getId(), summaryWithBalance);

        boolean deactivated = farmerService.deactivateFarmer(saved.getId(), true);
        assertTrue(deactivated);

        Farmer fromDb = stubFarmerDao.findById(saved.getId()).orElseThrow();
        assertFalse(fromDb.isActive());
    }

    @Test
    @DisplayName("reactivateFarmer should set status to ACTIVE and log audit")
    void testReactivateFarmer() {
        Farmer farmer = new Farmer();
        farmer.setName("Tukaram Gite");
        farmer.setVillage("Kalwan");
        farmer.setStatus("INACTIVE");
        Farmer saved = stubFarmerDao.save(farmer);

        boolean reactivated = farmerService.reactivateFarmer(saved.getId());
        assertTrue(reactivated);

        Farmer fromDb = stubFarmerDao.findById(saved.getId()).orElseThrow();
        assertTrue(fromDb.isActive());
        assertEquals("ACTIVE", fromDb.getStatus());

        assertEquals(1, stubAuditLogDao.loggedEvents.size());
        assertEquals("FARMER_REACTIVATED", stubAuditLogDao.loggedEvents.get(0).actionType);
    }

    @Test
    @DisplayName("canCreateBillForFarmer should only allow active farmers")
    void testCanCreateBillForFarmer() {
        Farmer activeFarmer = new Farmer();
        activeFarmer.setName("Active Shetkari");
        activeFarmer.setVillage("Chandwad");
        activeFarmer.setStatus("ACTIVE");
        Farmer savedActive = stubFarmerDao.save(activeFarmer);

        Farmer inactiveFarmer = new Farmer();
        inactiveFarmer.setName("Inactive Shetkari");
        inactiveFarmer.setVillage("Chandwad");
        inactiveFarmer.setStatus("INACTIVE");
        Farmer savedInactive = stubFarmerDao.save(inactiveFarmer);

        assertTrue(farmerService.canCreateBillForFarmer(savedActive.getId()));
        assertFalse(farmerService.canCreateBillForFarmer(savedInactive.getId()));
        assertFalse(farmerService.canCreateBillForFarmer(9999L));
    }

    @Test
    @DisplayName("Ledger running balance should calculate sequentially from bills and payments")
    void testLedgerRunningBalance() {
        Long farmerId = 55L;

        LocalDate day1 = LocalDate.of(2026, 4, 1);
        LocalDate day2 = LocalDate.of(2026, 4, 2);
        LocalDate day3 = LocalDate.of(2026, 4, 3);

        List<FarmerLedgerItem> mockLedger = List.of(
                // Bill: Net Payable ₹ 30,000 -> Running: 30,000
                new FarmerLedgerItem(day1, "BILL", "BILL-01", "Patti: Onion", BigDecimal.ZERO, new BigDecimal("30000.00"), new BigDecimal("30000.00")),
                // Payment: Cash ₹ 10,000 -> Running: 20,000
                new FarmerLedgerItem(day2, "PAYMENT", "PAY-01", "Cash", new BigDecimal("10000.00"), BigDecimal.ZERO, new BigDecimal("20000.00")),
                // Bill: Net Payable ₹ 15,000 -> Running: 35,000
                new FarmerLedgerItem(day3, "BILL", "BILL-02", "Patti: Tomato", BigDecimal.ZERO, new BigDecimal("15000.00"), new BigDecimal("35000.00"))
        );

        stubFarmerDao.setLedger(farmerId, mockLedger);

        List<FarmerLedgerItem> retrieved = farmerService.getLedger(farmerId, null, null, "ALL");
        assertEquals(3, retrieved.size());
        assertEquals(new BigDecimal("30000.00"), retrieved.get(0).getRunningBalance());
        assertEquals(new BigDecimal("20000.00"), retrieved.get(1).getRunningBalance());
        assertEquals(new BigDecimal("35000.00"), retrieved.get(2).getRunningBalance());
    }

    // --- Stub In-Memory Implementations for Isolated Unit Testing ---

    private static class StubFarmerDao implements FarmerDao {
        private final Map<Long, Farmer> database = new HashMap<>();
        private final Map<Long, FarmerFinancialSummary> summaries = new HashMap<>();
        private final Map<Long, List<FarmerLedgerItem>> ledgers = new HashMap<>();
        private long idGen = 1;

        @Override
        public Optional<Farmer> findById(Long id) {
            return Optional.ofNullable(database.get(id));
        }

        @Override
        public Optional<Farmer> findByCode(String farmerCode) {
            return database.values().stream()
                    .filter(f -> f.getFarmerCode().equalsIgnoreCase(farmerCode))
                    .findFirst();
        }

        @Override
        public List<Farmer> findAll() {
            return new ArrayList<>(database.values());
        }

        @Override
        public List<Farmer> findAllActive() {
            return database.values().stream().filter(Farmer::isActive).toList();
        }

        @Override
        public List<Farmer> search(String query) {
            return findAllActive();
        }

        @Override
        public List<Farmer> search(String query, String statusFilter, String sortBy, int offset, int limit) {
            return database.values().stream()
                    .filter(f -> statusFilter == null || "ALL".equalsIgnoreCase(statusFilter) || f.getStatus().equalsIgnoreCase(statusFilter))
                    .skip(offset)
                    .limit(limit)
                    .toList();
        }

        @Override
        public int countFiltered(String query, String statusFilter) {
            return (int) database.values().stream()
                    .filter(f -> statusFilter == null || "ALL".equalsIgnoreCase(statusFilter) || f.getStatus().equalsIgnoreCase(statusFilter))
                    .count();
        }

        @Override
        public List<Farmer> findDuplicates(String name, String mobile, Long excludeFarmerId) {
            return database.values().stream()
                    .filter(f -> excludeFarmerId == null || !f.getId().equals(excludeFarmerId))
                    .filter(f -> (mobile != null && !mobile.isBlank() && mobile.equals(f.getMobile()))
                            || (name != null && !name.isBlank() && name.equalsIgnoreCase(f.getName())))
                    .toList();
        }

        @Override
        public String generateNextFarmerCode() {
            return String.format("F%04d", idGen);
        }

        @Override
        public Farmer save(Farmer farmer) {
            if (farmer.getId() == null) {
                farmer.setId(idGen++);
            }
            database.put(farmer.getId(), farmer);
            return farmer;
        }

        @Override
        public boolean update(Farmer farmer) {
            if (database.containsKey(farmer.getId())) {
                database.put(farmer.getId(), farmer);
                return true;
            }
            return false;
        }

        @Override
        public boolean updateStatus(Long farmerId, String status) {
            Farmer f = database.get(farmerId);
            if (f != null) {
                f.setStatus(status);
                return true;
            }
            return false;
        }

        @Override
        public boolean softDelete(Long id) {
            return updateStatus(id, "INACTIVE");
        }

        @Override
        public boolean updateBalance(Long farmerId, BigDecimal newBalance) {
            return true;
        }

        @Override
        public boolean adjustBalance(Long farmerId, BigDecimal delta) {
            return true;
        }

        @Override
        public FarmerFinancialSummary getFinancialSummary(Long farmerId) {
            return summaries.getOrDefault(farmerId, FarmerFinancialSummary.empty());
        }

        public void setFinancialSummary(Long farmerId, FarmerFinancialSummary summary) {
            summaries.put(farmerId, summary);
        }

        @Override
        public List<FarmerLedgerItem> getLedger(Long farmerId, LocalDate fromDate, LocalDate toDate, String transactionType) {
            return ledgers.getOrDefault(farmerId, List.of());
        }

        public void setLedger(Long farmerId, List<FarmerLedgerItem> items) {
            ledgers.put(farmerId, items);
        }
    }

    private static class StubAuditLogDao implements AuditLogDAO {
        final List<AuditLog> loggedAudits = new ArrayList<>();
        final List<EventRecord> loggedEvents = new ArrayList<>();

        @Override
        public void log(AuditLog auditLog) {
            loggedAudits.add(auditLog);
        }

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
            loggedEvents.add(new EventRecord(userId, actionType, moduleName, recordId, description));
        }

        static class EventRecord {
            final Long userId;
            final String actionType;
            final String moduleName;
            final String recordId;
            final String description;

            EventRecord(Long userId, String actionType, String moduleName, String recordId, String description) {
                this.userId = userId;
                this.actionType = actionType;
                this.moduleName = moduleName;
                this.recordId = recordId;
                this.description = description;
            }
        }
    }
}

