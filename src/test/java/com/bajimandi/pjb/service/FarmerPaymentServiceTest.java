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
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FarmerPaymentService Comprehensive Unit Tests")
class FarmerPaymentServiceTest {

    private StubFarmerPaymentDAO stubPaymentDAO;
    private StubPaymentAllocationDAO stubAllocationDAO;
    private StubFarmerDao stubFarmerDao;
    private StubFarmerBillDAO stubBillDAO;
    private StubAuditLogDao stubAuditLogDao;
    private FarmerPaymentService paymentService;

    private Farmer activeFarmer1;
    private Farmer activeFarmer2;
    private Farmer inactiveFarmer;

    @BeforeEach
    void setUp() {
        stubPaymentDAO = new StubFarmerPaymentDAO();
        stubAllocationDAO = new StubPaymentAllocationDAO();
        stubFarmerDao = new StubFarmerDao();
        stubBillDAO = new StubFarmerBillDAO();
        stubAuditLogDao = new StubAuditLogDao();

        Connection dummyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("getAutoCommit".equals(method.getName())) return true;
                    if ("isClosed".equals(method.getName())) return false;
                    return null;
                }
        );

        paymentService = new FarmerPaymentService(
                stubPaymentDAO,
                stubAllocationDAO,
                stubFarmerDao,
                stubBillDAO,
                stubAuditLogDao,
                () -> dummyConn
        );

        // Prepopulate farmers
        activeFarmer1 = new Farmer();
        activeFarmer1.setId(10L);
        activeFarmer1.setName("Ramesh Patil");
        activeFarmer1.setStatus("ACTIVE");
        stubFarmerDao.farmers.put(10L, activeFarmer1);

        activeFarmer2 = new Farmer();
        activeFarmer2.setId(20L);
        activeFarmer2.setName("Suresh Jadhav");
        activeFarmer2.setStatus("ACTIVE");
        stubFarmerDao.farmers.put(20L, activeFarmer2);

        inactiveFarmer = new Farmer();
        inactiveFarmer.setId(99L);
        inactiveFarmer.setName("Kishor Shinde");
        inactiveFarmer.setStatus("INACTIVE");
        stubFarmerDao.farmers.put(99L, inactiveFarmer);
    }

    // --- 1. Record Cash Payment ---
    @Test
    @DisplayName("Requirement 1: Record Cash Payment successfully")
    void testRecordCashPayment() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");
        payment.setNotes("Cash paid at mandi counter");

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals("CASH", saved.getPaymentMode());
        assertEquals(new BigDecimal("5000.00"), saved.getAmount());
        assertEquals(new BigDecimal("5000.00"), saved.getUnallocatedAdvance());
        assertEquals("PAY-00001", saved.getPaymentNumber());
        assertTrue(stubAuditLogDao.actions.contains("PAYMENT_CREATED"));
    }

    // --- 2. Record UPI Payment ---
    @Test
    @DisplayName("Requirement 2: Record UPI Payment successfully with UTR reference")
    void testRecordUpiPayment() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("12500.00"));
        payment.setPaymentMode("UPI");
        payment.setReferenceNumber("UPI-418291028471");

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals("UPI", saved.getPaymentMode());
        assertEquals("UPI-418291028471", saved.getReferenceNumber());
    }

    // --- 3. Record Bank Payment ---
    @Test
    @DisplayName("Requirement 3: Record Bank Payment successfully with Cheque / NEFT")
    void testRecordBankPayment() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("25000.00"));
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("CHQ-882910");

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals("BANK", saved.getPaymentMode());
        assertEquals("CHQ-882910", saved.getReferenceNumber());
    }

    // --- 4. Allocate One Payment to One Bill ---
    @Test
    @DisplayName("Requirement 4: Allocate one payment to one bill")
    void testAllocateOnePaymentToOneBill() {
        FarmerBill bill = createFinalizedBill(100L, 10L, "BILL-00100", new BigDecimal("8000.00"));

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("8000.00"));
        payment.setPaymentMode("CASH");

        PaymentAllocation alloc = new PaymentAllocation(bill.getId(), new BigDecimal("8000.00"));
        payment.setAllocations(List.of(alloc));

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("8000.00"), saved.getAllocatedAmount());
        assertEquals(0, saved.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
        assertEquals(1, saved.getAllocations().size());
        assertEquals(bill.getId(), saved.getAllocations().get(0).getBillId());
        assertTrue(stubAuditLogDao.actions.contains("PAYMENT_ALLOCATED"));
    }

    // --- 5. Allocate One Payment to Multiple Bills ---
    @Test
    @DisplayName("Requirement 5: Allocate one payment across multiple bills")
    void testAllocateOnePaymentToMultipleBills() {
        FarmerBill bill1 = createFinalizedBill(101L, 10L, "BILL-00101", new BigDecimal("10000.00"));
        FarmerBill bill2 = createFinalizedBill(102L, 10L, "BILL-00102", new BigDecimal("7000.00"));

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("17000.00"));
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("NEFT-991823");

        PaymentAllocation alloc1 = new PaymentAllocation(bill1.getId(), new BigDecimal("10000.00"));
        PaymentAllocation alloc2 = new PaymentAllocation(bill2.getId(), new BigDecimal("7000.00"));
        payment.setAllocations(List.of(alloc1, alloc2));

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("17000.00"), saved.getAllocatedAmount());
        assertEquals(0, saved.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
        assertEquals(2, saved.getAllocations().size());
    }

    // --- 6. Make Multiple Payments Against One Bill ---
    @Test
    @DisplayName("Requirement 6: Make multiple sequential payments against one bill")
    void testMakeMultiplePaymentsAgainstOneBill() {
        FarmerBill bill = createFinalizedBill(103L, 10L, "BILL-00103", new BigDecimal("15000.00"));

        // First payment: ₹ 7,000
        FarmerPayment payment1 = new FarmerPayment();
        payment1.setFarmerId(10L);
        payment1.setPaymentDate(LocalDate.now());
        payment1.setAmount(new BigDecimal("7000.00"));
        payment1.setPaymentMode("CASH");
        payment1.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("7000.00"))));
        paymentService.recordPayment(payment1);

        assertEquals(new BigDecimal("7000.00"), stubAllocationDAO.getTotalAllocatedForBill(null, bill.getId()));

        // Second payment: ₹ 8,000
        FarmerPayment payment2 = new FarmerPayment();
        payment2.setFarmerId(10L);
        payment2.setPaymentDate(LocalDate.now());
        payment2.setAmount(new BigDecimal("8000.00"));
        payment2.setPaymentMode("UPI");
        payment2.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("8000.00"))));
        paymentService.recordPayment(payment2);

        assertEquals(new BigDecimal("15000.00"), stubAllocationDAO.getTotalAllocatedForBill(null, bill.getId()));
    }

    // --- 7. Record Partial Payment ---
    @Test
    @DisplayName("Requirement 7: Record a partial payment leaving balance on the bill")
    void testRecordPartialPayment() {
        FarmerBill bill = createFinalizedBill(104L, 10L, "BILL-00104", new BigDecimal("20000.00"));

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("6000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("6000.00"))));

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("6000.00"), saved.getAllocatedAmount());
        assertEquals(0, saved.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));

        BigDecimal remainingDue = bill.getNetPayable().subtract(stubAllocationDAO.getTotalAllocatedForBill(null, bill.getId()));
        assertEquals(new BigDecimal("14000.00"), remainingDue);
    }

    // --- 8. Record Full Payment ---
    @Test
    @DisplayName("Requirement 8: Record full payment clearing bill completely")
    void testRecordFullPayment() {
        FarmerBill bill = createFinalizedBill(105L, 10L, "BILL-00105", new BigDecimal("12500.00"));

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("12500.00"));
        payment.setPaymentMode("UPI");
        payment.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("12500.00"))));

        paymentService.recordPayment(payment);

        BigDecimal remainingDue = bill.getNetPayable().subtract(stubAllocationDAO.getTotalAllocatedForBill(null, bill.getId()));
        assertEquals(0, remainingDue.compareTo(BigDecimal.ZERO));
    }

    // --- 9. Record Advance Payment with No Bill Allocation ---
    @Test
    @DisplayName("Requirement 9: Record advance payment with no bill allocations")
    void testRecordAdvancePaymentWithNoBillAllocation() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("30000.00"));
        payment.setPaymentMode("BANK");
        payment.setAllocations(Collections.emptyList());

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals(0, saved.getAllocatedAmount().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("30000.00"), saved.getUnallocatedAdvance());
        assertTrue(saved.getAllocations().isEmpty());
    }

    // --- 10. Verify Unallocated Amount Appears as Advance ---
    @Test
    @DisplayName("Requirement 10: Unallocated amount in partial allocation appears as advance")
    void testUnallocatedAmountAppearsAsAdvance() {
        FarmerBill bill = createFinalizedBill(106L, 10L, "BILL-00106", new BigDecimal("5000.00"));

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("9000.00")); // 9000 disbursed, 5000 allocated, 4000 advance
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("5000.00"))));

        FarmerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("5000.00"), saved.getAllocatedAmount());
        assertEquals(new BigDecimal("4000.00"), saved.getUnallocatedAdvance());
    }

    // --- 11. Verify Over-Allocation is Rejected ---
    @Test
    @DisplayName("Requirement 11: Allocation exceeding remaining bill balance is rejected")
    void testOverAllocationIsRejected() {
        FarmerBill bill = createFinalizedBill(107L, 10L, "BILL-00107", new BigDecimal("5000.00"));

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("8000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("6000.00")))); // Exceeds 5000

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("exceeds remaining balance"));
    }

    // --- 12. Verify Another Farmer's Bill Cannot be Selected ---
    @Test
    @DisplayName("Requirement 12: Cannot allocate payment to another farmer's bill")
    void testAnotherFarmersBillCannotBeSelected() {
        // Bill belongs to Farmer 20L
        FarmerBill bill = createFinalizedBill(108L, 20L, "BILL-00108", new BigDecimal("5000.00"));

        // Payment is for Farmer 10L
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new PaymentAllocation(bill.getId(), new BigDecimal("5000.00"))));

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("does not belong to farmer"));
    }

    // --- 13. Verify Cancelled Bills Cannot Receive Allocations ---
    @Test
    @DisplayName("Requirement 13: Cancelled or Draft bills cannot receive allocations")
    void testCancelledBillsCannotReceiveAllocations() {
        FarmerBill cancelledBill = createFinalizedBill(109L, 10L, "BILL-00109", new BigDecimal("5000.00"));
        cancelledBill.setStatus("CANCELLED");

        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(10L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new PaymentAllocation(cancelledBill.getId(), new BigDecimal("5000.00"))));

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("CANCELLED"));
    }

    // --- 14. Verify Inactive Farmer is Rejected ---
    @Test
    @DisplayName("Requirement 14: Payment to inactive farmer is rejected")
    void testInactiveFarmerRejected() {
        FarmerPayment payment = new FarmerPayment();
        payment.setFarmerId(99L); // Inactive farmer
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("inactive farmer"));
    }

    // --- 15. Verify Historical Payment Immutability ---
    @Test
    @DisplayName("Requirement 15: FarmerPaymentDAO does not expose silent delete or edit methods")
    void testHistoricalPaymentImmutability() {
        // Verify FarmerPaymentDAO interface guarantees immutability
        boolean hasDelete = Arrays.stream(FarmerPaymentDAO.class.getMethods())
                .anyMatch(m -> m.getName().toLowerCase().contains("delete") || m.getName().toLowerCase().contains("update"));
        assertFalse(hasDelete, "FarmerPaymentDAO must not expose silent update or delete methods");
    }

    // --- Helper Methods ---

    private FarmerBill createFinalizedBill(Long billId, Long farmerId, String billNo, BigDecimal netPayable) {
        FarmerBill bill = new FarmerBill();
        bill.setId(billId);
        bill.setFarmerId(farmerId);
        bill.setBillNo(billNo);
        bill.setBillDate(LocalDate.now());
        bill.setNetPayable(netPayable);
        bill.setStatus("FINALIZED");
        bill.setFinalizedAt(LocalDateTime.now());
        stubBillDAO.bills.put(billId, bill);
        return bill;
    }

    // --- Stub DAOs ---

    static class StubFarmerPaymentDAO implements FarmerPaymentDAO {
        final Map<Long, FarmerPayment> payments = new HashMap<>();
        private long idGen = 1L;

        @Override
        public FarmerPayment save(Connection conn, FarmerPayment payment) {
            payment.setPaymentId(idGen++);
            payments.put(payment.getPaymentId(), payment);
            return payment;
        }

        @Override
        public Optional<FarmerPayment> findById(Long paymentId) {
            return Optional.ofNullable(payments.get(paymentId));
        }

        @Override
        public List<FarmerPayment> search(String query, Long farmerId, String mode, LocalDate fromDate, LocalDate toDate, String sortBy) {
            return new ArrayList<>(payments.values());
        }

        @Override
        public BigDecimal getTotalPaymentsAmount() {
            return payments.values().stream()
                    .map(FarmerPayment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Override
        public BigDecimal getTodayPaymentsAmount() {
            LocalDate today = LocalDate.now();
            return payments.values().stream()
                    .filter(p -> Objects.equals(p.getPaymentDate(), today))
                    .map(FarmerPayment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Override
        public BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate) {
            return getTotalPaymentsAmount();
        }

        @Override
        public boolean hasPaymentsForFarmer(Long farmerId) {
            return payments.values().stream().anyMatch(p -> Objects.equals(p.getFarmerId(), farmerId));
        }
    }

    static class StubPaymentAllocationDAO implements PaymentAllocationDAO {
        final List<PaymentAllocation> allocations = new ArrayList<>();
        private long idGen = 100L;

        @Override
        public void saveAll(Connection conn, Long paymentId, List<PaymentAllocation> allocList) {
            for (PaymentAllocation a : allocList) {
                a.setAllocationId(idGen++);
                a.setPaymentId(paymentId);
                allocations.add(a);
            }
        }

        @Override
        public List<PaymentAllocation> findByPaymentId(Long paymentId) {
            List<PaymentAllocation> result = new ArrayList<>();
            for (PaymentAllocation a : allocations) {
                if (Objects.equals(a.getPaymentId(), paymentId)) {
                    result.add(a);
                }
            }
            return result;
        }

        @Override
        public List<PaymentAllocation> findByBillId(Long billId) {
            List<PaymentAllocation> result = new ArrayList<>();
            for (PaymentAllocation a : allocations) {
                if (Objects.equals(a.getBillId(), billId)) {
                    result.add(a);
                }
            }
            return result;
        }

        @Override
        public BigDecimal getTotalAllocatedForBill(Connection conn, Long billId) {
            return allocations.stream()
                    .filter(a -> Objects.equals(a.getBillId(), billId))
                    .map(PaymentAllocation::getAllocatedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Override
        public List<EligibleBillItem> getEligibleBillsForFarmer(Long farmerId) {
            return new ArrayList<>();
        }

        @Override
        public BigDecimal getTotalAllocatedForFarmer(Long farmerId) {
            return BigDecimal.ZERO;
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

    static class StubFarmerBillDAO implements FarmerBillDAO {
        final Map<Long, FarmerBill> bills = new HashMap<>();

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
            return Optional.empty();
        }

        @Override
        public List<FarmerBill> search(String query, Long farmerId, String statusFilter, LocalDate fromDate, LocalDate toDate, String sortBy) {
            return new ArrayList<>(bills.values());
        }

        @Override
        public boolean existsByBillNo(String billNo, Long excludeBillId) {
            return false;
        }

        @Override
        public FarmerBill save(Connection conn, FarmerBill bill) {
            return bill;
        }

        @Override
        public boolean update(Connection conn, FarmerBill bill) {
            return false;
        }

        @Override
        public boolean updateStatus(Connection conn, Long billId, String status, LocalDateTime finalizedAt) {
            return false;
        }

        @Override
        public boolean delete(Connection conn, Long billId) {
            return false;
        }

        @Override
        public boolean hasAllocatedPayments(Long billId) {
            return false;
        }

        @Override
        public BigDecimal getAllocatedPaymentAmount(Long billId) {
            return BigDecimal.ZERO;
        }

        @Override
        public long getNextSequence(Connection conn, String prefix, String yearMonth) {
            return 1;
        }
    }

    static class StubAuditLogDao implements AuditLogDAO {
        final List<String> actions = new ArrayList<>();

        @Override
        public void log(AuditLog log) {
            actions.add(log.getActionType());
        }

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
            actions.add(actionType);
        }
    }
}

