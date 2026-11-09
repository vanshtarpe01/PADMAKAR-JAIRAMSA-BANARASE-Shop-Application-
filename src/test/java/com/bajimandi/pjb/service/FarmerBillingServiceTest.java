package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FarmerBillingService Unit Tests")
class FarmerBillingServiceTest {

    private StubFarmerBillDAO stubBillDAO;
    private StubBillItemDAO stubItemDAO;
    private StubBillExpenseDAO stubExpenseDAO;
    private StubFarmerDao stubFarmerDao;
    private StubAuditLogDao stubAuditLogDao;
    private BillCalculationService calculationService;
    private FarmerBillingService billingService;

    @BeforeEach
    void setUp() {
        stubBillDAO = new StubFarmerBillDAO();
        stubItemDAO = new StubBillItemDAO();
        stubExpenseDAO = new StubBillExpenseDAO();
        stubFarmerDao = new StubFarmerDao();
        stubAuditLogDao = new StubAuditLogDao();
        calculationService = new BillCalculationService();

        // Create a dummy Connection proxy that ignores commit/rollback/close
        Connection dummyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("getAutoCommit".equals(method.getName())) return true;
                    if ("isClosed".equals(method.getName())) return false;
                    return null;
                }
        );

        billingService = new FarmerBillingService(
                stubBillDAO, stubItemDAO, stubExpenseDAO,
                stubFarmerDao, stubAuditLogDao, calculationService,
                () -> dummyConn
        );

        // Prepopulate an active farmer
        Farmer activeFarmer = new Farmer();
        activeFarmer.setId(10L);
        activeFarmer.setName("Pandurang Patil");
        activeFarmer.setStatus("ACTIVE");
        stubFarmerDao.farmers.put(10L, activeFarmer);

        // Prepopulate an inactive farmer
        Farmer inactiveFarmer = new Farmer();
        inactiveFarmer.setId(20L);
        inactiveFarmer.setName("Suresh Deshmukh");
        inactiveFarmer.setStatus("INACTIVE");
        stubFarmerDao.farmers.put(20L, inactiveFarmer);
    }

    @Test
    @DisplayName("saveDraft creates a new draft bill and logs audit")
    void testSaveDraftNew() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        BillItem item = new BillItem(1L, 10, new BigDecimal("500.000"), new BigDecimal("400.00")); // 20000.00
        bill.setItems(List.of(item));

        BillExpense exp = new BillExpense(1L, new BigDecimal("200.00"), "Hamali");
        bill.setExpenses(List.of(exp));

        FarmerBill saved = billingService.saveDraft(bill);

        assertNotNull(saved.getId());
        assertEquals("DRAFT", saved.getStatus());
        assertNotNull(saved.getBillNo());
        assertEquals(new BigDecimal("20000.00"), saved.getGrossTotal());
        assertEquals(new BigDecimal("200.00"), saved.getExpenseTotal());
        assertEquals(new BigDecimal("19800.00"), saved.getNetPayable());

        // Check audit log
        assertFalse(stubAuditLogDao.loggedAudits.isEmpty());
        AuditLog audit = stubAuditLogDao.loggedAudits.get(0);
        assertEquals("BILL_CREATED", audit.getActionType());
        assertEquals("BILLING_MANAGEMENT", audit.getModuleName());
    }

    @Test
    @DisplayName("saveDraft rejects bill creation for inactive farmer")
    void testSaveDraftInactiveFarmerRejected() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(20L); // Inactive farmer
        bill.setBillDate(LocalDate.now());

        assertThrows(IllegalStateException.class, () -> billingService.saveDraft(bill));
    }

    @Test
    @DisplayName("saveDraft rejects editing an already finalized bill")
    void testSaveDraftCannotEditFinalizedBill() {
        FarmerBill finalized = new FarmerBill();
        finalized.setId(100L);
        finalized.setBillNo("PJB-202611-0001");
        finalized.setFarmerId(10L);
        finalized.setStatus("FINALIZED");
        stubBillDAO.bills.put(100L, finalized);

        FarmerBill editAttempt = new FarmerBill();
        editAttempt.setId(100L);
        editAttempt.setFarmerId(10L);
        editAttempt.setBillDate(LocalDate.now());

        assertThrows(IllegalStateException.class, () -> billingService.saveDraft(editAttempt));
    }

    @Test
    @DisplayName("finalizeBill locks bill as FINALIZED, sets finalizedAt timestamp, and logs audit")
    void testFinalizeBillSuccess() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        BillItem item = new BillItem(1L, 10, new BigDecimal("600.000"), new BigDecimal("500.00")); // 30000.00
        bill.setItems(List.of(item));

        BillExpense exp = new BillExpense(1L, new BigDecimal("500.00"), "Transport");
        bill.setExpenses(List.of(exp));

        FarmerBill finalized = billingService.finalizeBill(bill);

        assertNotNull(finalized.getId());
        assertEquals("FINALIZED", finalized.getStatus());
        assertNotNull(finalized.getFinalizedAt());
        assertEquals(new BigDecimal("30000.00"), finalized.getGrossTotal());
        assertEquals(new BigDecimal("500.00"), finalized.getExpenseTotal());
        assertEquals(new BigDecimal("29500.00"), finalized.getNetPayable());

        // Check audit log
        assertEquals(1, stubAuditLogDao.loggedAudits.size());
        AuditLog audit = stubAuditLogDao.loggedAudits.get(0);
        assertEquals("BILL_FINALIZED", audit.getActionType());
    }

    @Test
    @DisplayName("finalizeBill rejects bill if expenses exceed gross total")
    void testFinalizeBillValidationFailure() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        BillItem item = new BillItem(1L, 1, new BigDecimal("10.000"), new BigDecimal("100.00")); // 100.00
        bill.setItems(List.of(item));

        BillExpense exp = new BillExpense(1L, new BigDecimal("500.00"), "Expenses"); // 500 > 100
        bill.setExpenses(List.of(exp));

        assertThrows(IllegalArgumentException.class, () -> billingService.finalizeBill(bill));
    }

    @Test
    @DisplayName("cancelBill marks bill CANCELLED and notes cancellation reason")
    void testCancelBillSuccess() {
        FarmerBill finalized = new FarmerBill();
        finalized.setId(200L);
        finalized.setBillNo("PJB-202611-0002");
        finalized.setFarmerId(10L);
        finalized.setStatus("FINALIZED");
        finalized.setNetPayable(new BigDecimal("15000.00"));
        stubBillDAO.bills.put(200L, finalized);

        boolean cancelled = billingService.cancelBill(200L, "Produce lot damaged in transit");
        assertTrue(cancelled);

        FarmerBill updated = stubBillDAO.bills.get(200L);
        assertEquals("CANCELLED", updated.getStatus());
        assertTrue(updated.getNotes().contains("Produce lot damaged in transit"));

        // Check audit log
        assertEquals(1, stubAuditLogDao.loggedAudits.size());
        assertEquals("BILL_CANCELLED", stubAuditLogDao.loggedAudits.get(0).getActionType());
    }

    @Test
    @DisplayName("cancelBill is blocked when allocated payments exist")
    void testCancelBillBlockedWhenAllocatedPaymentsExist() {
        FarmerBill finalized = new FarmerBill();
        finalized.setId(300L);
        finalized.setBillNo("PJB-202611-0003");
        finalized.setFarmerId(10L);
        finalized.setStatus("FINALIZED");
        stubBillDAO.bills.put(300L, finalized);

        // Simulate allocated payment of Rs 5000
        stubBillDAO.allocatedPayments.put(300L, new BigDecimal("5000.00"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> billingService.cancelBill(300L, "Cancelled by user"));
        assertTrue(ex.getMessage().contains("allocated farmer payments"));
    }

    @Test
    @DisplayName("deleteDraft deletes DRAFT bill successfully")
    void testDeleteDraftSuccess() {
        FarmerBill draft = new FarmerBill();
        draft.setId(400L);
        draft.setBillNo("PJB-202611-0004");
        draft.setFarmerId(10L);
        draft.setStatus("DRAFT");
        stubBillDAO.bills.put(400L, draft);

        boolean deleted = billingService.deleteDraft(400L);
        assertTrue(deleted);
        assertFalse(stubBillDAO.bills.containsKey(400L));
    }

    @Test
    @DisplayName("deleteDraft throws when attempting to delete FINALIZED bill")
    void testDeleteDraftCannotDeleteFinalized() {
        FarmerBill finalized = new FarmerBill();
        finalized.setId(500L);
        finalized.setBillNo("PJB-202611-0005");
        finalized.setFarmerId(10L);
        finalized.setStatus("FINALIZED");
        stubBillDAO.bills.put(500L, finalized);

        assertThrows(IllegalStateException.class, () -> billingService.deleteDraft(500L));
    }

    // --- Stubs ---

    static class StubFarmerBillDAO implements FarmerBillDAO {
        final Map<Long, FarmerBill> bills = new HashMap<>();
        final Map<Long, BigDecimal> allocatedPayments = new HashMap<>();
        private long idGen = 1000L;

        @Override
        public Optional<FarmerBill> findById(Long id) {
            return Optional.ofNullable(bills.get(id));
        }

        @Override
        public Optional<FarmerBill> findByIdForUpdate(Connection conn, Long id) {
            return Optional.ofNullable(bills.get(id));
        }

        @Override
        public Optional<FarmerBill> findByBillNo(String billNo) {
            return bills.values().stream().filter(b -> Objects.equals(b.getBillNo(), billNo)).findFirst();
        }

        @Override
        public boolean existsByBillNo(String billNo, Long excludeBillId) {
            return bills.values().stream()
                    .anyMatch(b -> Objects.equals(b.getBillNo(), billNo) && !Objects.equals(b.getId(), excludeBillId));
        }

        @Override
        public List<FarmerBill> search(String query, Long farmerId, String statusFilter, LocalDate fromDate, LocalDate toDate, String sortBy) {
            return new ArrayList<>(bills.values());
        }

        @Override
        public FarmerBill save(Connection conn, FarmerBill bill) {
            bill.setId(idGen++);
            bills.put(bill.getId(), bill);
            return bill;
        }

        @Override
        public boolean update(Connection conn, FarmerBill bill) {
            bills.put(bill.getId(), bill);
            return true;
        }

        @Override
        public boolean updateStatus(Connection conn, Long billId, String status, java.time.LocalDateTime finalizedAt) {
            FarmerBill b = bills.get(billId);
            if (b != null) {
                b.setStatus(status);
                b.setFinalizedAt(finalizedAt);
                return true;
            }
            return false;
        }

        @Override
        public boolean delete(Connection conn, Long billId) {
            return bills.remove(billId) != null;
        }

        @Override
        public boolean hasAllocatedPayments(Long billId) {
            BigDecimal amt = allocatedPayments.get(billId);
            return amt != null && amt.compareTo(BigDecimal.ZERO) > 0;
        }

        @Override
        public BigDecimal getAllocatedPaymentAmount(Long billId) {
            return allocatedPayments.getOrDefault(billId, BigDecimal.ZERO);
        }

        @Override
        public long getNextSequence(Connection conn, String prefix, String yearMonth) {
            return bills.size() + 1;
        }
    }

    static class StubBillItemDAO implements BillItemDAO {
        final Map<Long, List<BillItem>> itemsMap = new HashMap<>();
        private long idGen = 2000L;

        @Override
        public List<BillItem> findByBillId(Long billId) {
            return itemsMap.getOrDefault(billId, new ArrayList<>());
        }

        @Override
        public void saveAll(Connection conn, Long billId, List<BillItem> items) {
            for (BillItem item : items) {
                item.setBillId(billId);
                item.setId(idGen++);
            }
            itemsMap.put(billId, new ArrayList<>(items));
        }

        @Override
        public void deleteByBillId(Connection conn, Long billId) {
            itemsMap.remove(billId);
        }
    }

    static class StubBillExpenseDAO implements BillExpenseDAO {
        final Map<Long, List<BillExpense>> expensesMap = new HashMap<>();
        private long idGen = 3000L;

        @Override
        public List<BillExpense> findByBillId(Long billId) {
            return expensesMap.getOrDefault(billId, new ArrayList<>());
        }

        @Override
        public void saveAll(Connection conn, Long billId, List<BillExpense> expenses) {
            for (BillExpense exp : expenses) {
                exp.setBillId(billId);
                exp.setId(idGen++);
            }
            expensesMap.put(billId, new ArrayList<>(expenses));
        }

        @Override
        public void deleteByBillId(Connection conn, Long billId) {
            expensesMap.remove(billId);
        }
    }

    static class StubFarmerDao implements FarmerDao {
        final Map<Long, Farmer> farmers = new HashMap<>();

        @Override
        public Optional<Farmer> findById(Long id) {
            return Optional.ofNullable(farmers.get(id));
        }

        @Override
        public Optional<Farmer> findByCode(String farmerCode) {
            return Optional.empty();
        }

        @Override
        public List<Farmer> findAll() {
            return new ArrayList<>(farmers.values());
        }

        @Override
        public List<Farmer> findAllActive() {
            return farmers.values().stream().filter(Farmer::isActive).toList();
        }

        @Override
        public List<Farmer> search(String query) {
            return findAllActive();
        }

        @Override
        public List<Farmer> search(String query, String statusFilter, String sortBy, int offset, int limit) {
            return new ArrayList<>(farmers.values());
        }

        @Override
        public int countFiltered(String query, String statusFilter) {
            return farmers.size();
        }

        @Override
        public List<Farmer> findDuplicates(String name, String mobile, Long excludeFarmerId) {
            return List.of();
        }

        @Override
        public String generateNextFarmerCode() {
            return "F0001";
        }

        @Override
        public Farmer save(Farmer farmer) {
            farmer.setId(farmers.size() + 1L);
            farmers.put(farmer.getId(), farmer);
            return farmer;
        }

        @Override
        public boolean update(Farmer farmer) {
            farmers.put(farmer.getId(), farmer);
            return true;
        }

        @Override
        public boolean updateStatus(Long farmerId, String status) {
            Farmer f = farmers.get(farmerId);
            if (f != null) {
                f.setStatus(status);
                return true;
            }
            return false;
        }

        @Override
        public boolean softDelete(Long id) {
            return false;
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
            return FarmerFinancialSummary.empty();
        }

        @Override
        public List<FarmerLedgerItem> getLedger(Long farmerId, LocalDate fromDate, LocalDate toDate, String transactionType) {
            return List.of();
        }
    }

    static class StubAuditLogDao implements AuditLogDAO {
        final List<AuditLog> loggedAudits = new ArrayList<>();

        @Override
        public void log(AuditLog auditLog) {
            loggedAudits.add(auditLog);
        }

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
            loggedAudits.add(new AuditLog(userId, actionType, moduleName, recordId, null, null, description));
        }
    }
}

