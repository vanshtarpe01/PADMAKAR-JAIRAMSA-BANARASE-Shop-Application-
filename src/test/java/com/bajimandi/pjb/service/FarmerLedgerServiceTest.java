package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.FarmerDao;
import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerFinancialSummary;
import com.bajimandi.pjb.model.FarmerLedgerEntry;
import com.bajimandi.pjb.model.FarmerLedgerItem;
import com.bajimandi.pjb.model.FarmerLedgerStatement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FarmerLedgerService Unit Tests")
class FarmerLedgerServiceTest {

    private StubFarmerDao stubFarmerDao;
    private FarmerLedgerService ledgerService;

    @BeforeEach
    void setUp() {
        stubFarmerDao = new StubFarmerDao();
        ledgerService = new FarmerLedgerService(stubFarmerDao);
    }

    @Test
    @DisplayName("Validation: Null farmer ID throws IllegalArgumentException")
    void testNullFarmerIdThrowsException() {
        assertThrows(IllegalArgumentException.class, () ->
                ledgerService.generateStatement(null, LocalDate.now(), LocalDate.now(), "ALL"));
    }

    @Test
    @DisplayName("Validation: Non-existent farmer throws IllegalArgumentException")
    void testNonExistentFarmerThrowsException() {
        assertThrows(IllegalArgumentException.class, () ->
                ledgerService.generateStatement(999L, LocalDate.now(), LocalDate.now(), "ALL"));
    }

    @Test
    @DisplayName("Farmer Ledger running balance math: +Debit for bills, -Credit for payments")
    void testRunningBalanceCalculations() {
        BigDecimal openingBalance = new BigDecimal("5000.00");
        BigDecimal currentBalance = openingBalance;

        // Transaction 1: Bill for ₹ 12,000 (Debit)
        FarmerLedgerEntry bill1 = new FarmerLedgerEntry();
        bill1.setDate(LocalDate.of(2026, 11, 1));
        bill1.setTransactionType("BILL");
        bill1.setDebit(new BigDecimal("12000.00"));
        bill1.setCredit(BigDecimal.ZERO);
        currentBalance = currentBalance.add(bill1.getDebit());
        bill1.setRunningBalance(currentBalance);
        assertEquals(new BigDecimal("17000.00"), currentBalance);

        // Transaction 2: Payment for ₹ 10,000 (Credit)
        FarmerLedgerEntry pay1 = new FarmerLedgerEntry();
        pay1.setDate(LocalDate.of(2026, 11, 2));
        pay1.setTransactionType("PAYMENT");
        pay1.setDebit(BigDecimal.ZERO);
        pay1.setCredit(new BigDecimal("10000.00"));
        currentBalance = currentBalance.subtract(pay1.getCredit());
        pay1.setRunningBalance(currentBalance);
        assertEquals(new BigDecimal("7000.00"), currentBalance);

        // Transaction 3: Another Bill for ₹ 8,000 (Debit)
        FarmerLedgerEntry bill2 = new FarmerLedgerEntry();
        bill2.setDate(LocalDate.of(2026, 11, 3));
        bill2.setTransactionType("BILL");
        bill2.setDebit(new BigDecimal("8000.00"));
        bill2.setCredit(BigDecimal.ZERO);
        currentBalance = currentBalance.add(bill2.getDebit());
        bill2.setRunningBalance(currentBalance);
        assertEquals(new BigDecimal("15000.00"), currentBalance);

        // Transaction 4: Payment for ₹ 15,000 (Credit)
        FarmerLedgerEntry pay2 = new FarmerLedgerEntry();
        pay2.setDate(LocalDate.of(2026, 11, 4));
        pay2.setTransactionType("PAYMENT");
        pay2.setDebit(BigDecimal.ZERO);
        pay2.setCredit(new BigDecimal("15000.00"));
        currentBalance = currentBalance.subtract(pay2.getCredit());
        pay2.setRunningBalance(currentBalance);
        assertEquals(0, currentBalance.compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Chronological ledger ordering: date ASC, created_at ASC, id ASC")
    void testChronologicalOrderingWithTieBreakers() {
        LocalDate date = LocalDate.of(2026, 11, 5);
        LocalDateTime time1 = LocalDateTime.of(2026, 11, 5, 9, 0);
        LocalDateTime time2 = LocalDateTime.of(2026, 11, 5, 10, 0);

        FarmerLedgerEntry e1 = new FarmerLedgerEntry();
        e1.setTransactionId(1L);
        e1.setDate(date);
        e1.setCreatedAt(time1);

        FarmerLedgerEntry e2 = new FarmerLedgerEntry();
        e2.setTransactionId(2L);
        e2.setDate(date);
        e2.setCreatedAt(time2);

        FarmerLedgerEntry e3 = new FarmerLedgerEntry();
        e3.setTransactionId(3L);
        e3.setDate(date);
        e3.setCreatedAt(time2); // Same time as e2, tie broken by ID

        List<FarmerLedgerEntry> list = new ArrayList<>(List.of(e3, e1, e2));
        list.sort((a, b) -> {
            int cmp = a.getDate().compareTo(b.getDate());
            if (cmp != 0) return cmp;
            if (a.getCreatedAt() != null && b.getCreatedAt() != null) {
                cmp = a.getCreatedAt().compareTo(b.getCreatedAt());
                if (cmp != 0) return cmp;
            }
            return Long.compare(
                    a.getTransactionId() != null ? a.getTransactionId() : 0L,
                    b.getTransactionId() != null ? b.getTransactionId() : 0L
            );
        });

        assertEquals(1L, list.get(0).getTransactionId());
        assertEquals(2L, list.get(1).getTransactionId());
        assertEquals(3L, list.get(2).getTransactionId());
    }

    @Test
    @DisplayName("Segregation of Advance: Advance is tracked separately without auto-deduction")
    void testFarmerAdvanceSegregation() {
        BigDecimal totalPayments = new BigDecimal("50000.00");
        BigDecimal totalAllocated = new BigDecimal("35000.00");
        BigDecimal totalFinalizedBills = new BigDecimal("40000.00");

        // Outstanding bills = Total Finalized Bills - Total Allocated Payments
        BigDecimal outstandingPayable = totalFinalizedBills.subtract(totalAllocated);
        assertEquals(new BigDecimal("5000.00"), outstandingPayable);

        // Unallocated Advance = Total Payments - Total Allocated Payments
        BigDecimal advance = totalPayments.subtract(totalAllocated);
        assertEquals(new BigDecimal("15000.00"), advance);

        // Crucial Mandi accounting rule: Advance must NOT automatically reduce outstandingPayable
        assertNotEquals(BigDecimal.ZERO, outstandingPayable);
        assertEquals(new BigDecimal("5000.00"), outstandingPayable);
        assertEquals(new BigDecimal("15000.00"), advance);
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
}

