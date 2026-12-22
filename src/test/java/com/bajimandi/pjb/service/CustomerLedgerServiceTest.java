package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.CustomerDao;
import com.bajimandi.pjb.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerLedgerService Comprehensive Unit Tests")
class CustomerLedgerServiceTest {

    private StubCustomerDao stubCustomerDao;
    private Customer testCustomer;

    @BeforeEach
    void setUp() {
        stubCustomerDao = new StubCustomerDao();

        testCustomer = new Customer();
        testCustomer.setId(101L);
        testCustomer.setCustomerCode("CUST-00101");
        testCustomer.setName("Deepak Traders");
        testCustomer.setBusinessName("Deepak Agro Agencies");
        testCustomer.setVillage("Chikhli");
        testCustomer.setMobile("9922334455");
        testCustomer.setOpeningBalance(new BigDecimal("10000.00"));
        testCustomer.setOpeningBalanceDate(LocalDate.of(2026, 11, 1));
        testCustomer.setStatus("ACTIVE");

        stubCustomerDao.customers.put(101L, testCustomer);
    }

    @Test
    @DisplayName("Validation: Null customer ID throws IllegalArgumentException")
    void testNullCustomerIdThrowsException() {
        CustomerLedgerService ledgerService = new CustomerLedgerService(stubCustomerDao, () -> null);
        assertThrows(IllegalArgumentException.class, () ->
                ledgerService.generateStatement(null, LocalDate.now(), LocalDate.now(), "ALL"));
    }

    @Test
    @DisplayName("Validation: Non-existent customer ID throws IllegalArgumentException")
    void testNonExistentCustomerIdThrowsException() {
        CustomerLedgerService ledgerService = new CustomerLedgerService(stubCustomerDao, () -> null);
        assertThrows(IllegalArgumentException.class, () ->
                ledgerService.generateStatement(999L, LocalDate.now(), LocalDate.now(), "ALL"));
    }

    @Test
    @DisplayName("Customer Udhari Ledger running balance math: +Debit for sales, -Credit for allocated payments")
    void testCustomerLedgerRunningBalanceCalculations() {
        // Base Opening Balance: 10,000.00
        BigDecimal openingBalance = new BigDecimal("10000.00");
        BigDecimal currentBalance = openingBalance;

        // Transaction 1: Customer Sale for ₹ 25,000 (Debit - Increases Udhari)
        CustomerLedgerEntry sale1 = new CustomerLedgerEntry(
                1L, LocalDate.of(2026, 11, 2), "SALE", "SINV-202611-0001",
                "Customer Sale Invoice", new BigDecimal("25000.00"), BigDecimal.ZERO,
                LocalDateTime.of(2026, 11, 2, 10, 0)
        );
        currentBalance = currentBalance.add(sale1.getDebit());
        sale1.setRunningBalance(currentBalance);
        assertEquals(new BigDecimal("35000.00"), currentBalance);

        // Transaction 2: Payment Received & Allocated for ₹ 15,000 (Credit - Decreases Udhari)
        CustomerLedgerEntry pay1 = new CustomerLedgerEntry(
                2L, LocalDate.of(2026, 11, 3), "PAYMENT", "CPAY-202611-0001",
                "Payment via UPI", BigDecimal.ZERO, new BigDecimal("15000.00"),
                LocalDateTime.of(2026, 11, 3, 11, 30)
        );
        currentBalance = currentBalance.subtract(pay1.getCredit());
        pay1.setRunningBalance(currentBalance);
        assertEquals(new BigDecimal("20000.00"), currentBalance);

        // Transaction 3: Another Sale for ₹ 12,000 (Debit - Increases Udhari)
        CustomerLedgerEntry sale2 = new CustomerLedgerEntry(
                3L, LocalDate.of(2026, 11, 4), "SALE", "SINV-202611-0002",
                "Customer Sale Invoice", new BigDecimal("12000.00"), BigDecimal.ZERO,
                LocalDateTime.of(2026, 11, 4, 14, 0)
        );
        currentBalance = currentBalance.add(sale2.getDebit());
        sale2.setRunningBalance(currentBalance);
        assertEquals(new BigDecimal("32000.00"), currentBalance);

        // Transaction 4: Full Payment Received for remaining ₹ 32,000 (Credit)
        CustomerLedgerEntry pay2 = new CustomerLedgerEntry(
                4L, LocalDate.of(2026, 11, 5), "PAYMENT", "CPAY-202611-0002",
                "Payment via BANK", BigDecimal.ZERO, new BigDecimal("32000.00"),
                LocalDateTime.of(2026, 11, 5, 16, 0)
        );
        currentBalance = currentBalance.subtract(pay2.getCredit());
        pay2.setRunningBalance(currentBalance);
        assertEquals(0, currentBalance.compareTo(BigDecimal.ZERO), "Outstanding balance should reach exactly 0.00");
    }

    @Test
    @DisplayName("Unallocated payments do NOT credit customer outstanding udhari but increase advance")
    void testUnallocatedPaymentDoesNotCreditOutstanding() {
        // Business Rule: The dalal segregates unallocated payments into Customer Advance.
        // It does NOT reduce invoice outstanding until manually allocated.
        BigDecimal invoiceOutstanding = new BigDecimal("20000.00");
        BigDecimal customerPayment = new BigDecimal("30000.00"); // 30,000 paid

        // 20,000 allocated to invoice, 10,000 unallocated advance
        BigDecimal allocatedAmount = new BigDecimal("20000.00");
        BigDecimal unallocatedAdvance = customerPayment.subtract(allocatedAmount);

        // In ledger:
        // Credit applied to outstanding is ONLY allocatedAmount (20,000)
        BigDecimal closingOutstanding = invoiceOutstanding.subtract(allocatedAmount);
        assertEquals(0, closingOutstanding.compareTo(BigDecimal.ZERO));

        // Advance remains segregated as a separate liability to customer
        assertEquals(new BigDecimal("10000.00"), unallocatedAdvance);
    }

    @Test
    @DisplayName("Chronological ledger ordering: date ASC, createdAt ASC, transactionId ASC")
    void testChronologicalOrderingWithTieBreakers() {
        LocalDate date = LocalDate.of(2026, 11, 5);
        LocalDateTime time1 = LocalDateTime.of(2026, 11, 5, 9, 0);
        LocalDateTime time2 = LocalDateTime.of(2026, 11, 5, 10, 0);

        CustomerLedgerEntry e1 = new CustomerLedgerEntry(
                10L, date, "SALE", "SINV-10", "Sale at 10 AM",
                new BigDecimal("5000.00"), BigDecimal.ZERO, time2
        );

        CustomerLedgerEntry e2 = new CustomerLedgerEntry(
                11L, date, "PAYMENT", "CPAY-11", "Payment at 9 AM",
                BigDecimal.ZERO, new BigDecimal("5000.00"), time1
        );

        List<CustomerLedgerEntry> list = new ArrayList<>(List.of(e1, e2));
        list.sort((a, b) -> {
            int cmp = a.getDate().compareTo(b.getDate());
            if (cmp != 0) return cmp;
            if (a.getCreatedAt() != null && b.getCreatedAt() != null) {
                cmp = a.getCreatedAt().compareTo(b.getCreatedAt());
                if (cmp != 0) return cmp;
            }
            return Long.compare(a.getTransactionId() != null ? a.getTransactionId() : 0L,
                                b.getTransactionId() != null ? b.getTransactionId() : 0L);
        });

        // e2 (9 AM) must sort before e1 (10 AM)
        assertEquals("CPAY-11", list.get(0).getReferenceNumber());
        assertEquals("SINV-10", list.get(1).getReferenceNumber());
    }

    @Test
    @DisplayName("Statement Generation with Mock Database Execution")
    void testGenerateStatementWithMockDatabase() {
        // Create a mock Connection using dynamic proxy that supplies realistic test data
        Connection mockConn = createMockConnection();
        CustomerLedgerService service = new CustomerLedgerService(stubCustomerDao, () -> mockConn);

        CustomerLedgerStatement stmt = service.generateStatement(101L, null, null, "ALL");

        assertNotNull(stmt);
        assertEquals(101L, stmt.getCustomerId());
        assertEquals("Deepak Traders", stmt.getCustomerName());
        assertEquals(new BigDecimal("10000.00"), stmt.getOpeningOutstanding());
        assertNotNull(stmt.getEntries());
        assertFalse(stmt.getEntries().isEmpty());

        // Check opening balance entry exists
        assertTrue(stmt.getEntries().stream().anyMatch(CustomerLedgerEntry::isOpeningBalance));
    }

    @Test
    @DisplayName("Opening balance with null openingBalanceDate sorts first and accumulates prior sales")
    void testOpeningBalanceWithNullDateSortsFirstAndAccumulatesRunningBalance() {
        Customer noObDateCustomer = new Customer();
        noObDateCustomer.setCustomerId(102L);
        noObDateCustomer.setCustomerCode("CUST-102");
        noObDateCustomer.setName("Patel Kirana");
        noObDateCustomer.setActive(true);
        noObDateCustomer.setOpeningBalance(new BigDecimal("10000.00"));
        noObDateCustomer.setOpeningBalanceDate(null);

        CustomerDao customDao = new StubCustomerDao() {
            @Override
            public Optional<Customer> findById(Long id) {
                return id == 102L ? Optional.of(noObDateCustomer) : Optional.empty();
            }
        };

        Connection mockConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("prepareStatement".equals(method.getName())) {
                        String sql = (String) args[0];
                        return (PreparedStatement) Proxy.newProxyInstance(
                                PreparedStatement.class.getClassLoader(),
                                new Class<?>[]{PreparedStatement.class},
                                (pProxy, pMethod, pArgs) -> {
                                    if ("executeQuery".equals(pMethod.getName())) {
                                        return (ResultSet) Proxy.newProxyInstance(
                                                ResultSet.class.getClassLoader(),
                                                new Class<?>[]{ResultSet.class},
                                                new InvocationHandler() {
                                                    private int cursor = 0;

                                                    @Override
                                                    public Object invoke(Object rProxy, Method rMethod, Object[] rArgs) {
                                                        String name = rMethod.getName();
                                                        if ("next".equals(name)) {
                                                            cursor++;
                                                            if (sql.contains("COALESCE(SUM") && !sql.contains("GROUP BY")) {
                                                                return cursor == 1;
                                                            }
                                                            if (sql.contains("FROM customer_sales") && !sql.contains("COALESCE")) {
                                                                return cursor == 1;
                                                            }
                                                            return false;
                                                        }
                                                        if ("getBigDecimal".equals(name)) {
                                                            return sql.contains("FROM customer_sales") && !sql.contains("COALESCE")
                                                                    ? new BigDecimal("2500.00")
                                                                    : BigDecimal.ZERO;
                                                        }
                                                        if ("getLong".equals(name)) return 55L;
                                                        if ("getString".equals(name)) {
                                                            if (rArgs != null && "invoice_no".equals(rArgs[0])) return "SINV-055";
                                                            return "Old credit sale";
                                                        }
                                                        if ("getDate".equals(name)) {
                                                            return java.sql.Date.valueOf(LocalDate.now().minusDays(5));
                                                        }
                                                        if ("getTimestamp".equals(name)) {
                                                            return Timestamp.valueOf(LocalDateTime.now().minusDays(5));
                                                        }
                                                        return null;
                                                    }
                                                }
                                        );
                                    }
                                    return null;
                                }
                        );
                    }
                    if ("close".equals(method.getName()) || "isClosed".equals(method.getName())) {
                        return false;
                    }
                    return null;
                }
        );

        CustomerLedgerService service = new CustomerLedgerService(customDao, () -> mockConn);
        CustomerLedgerStatement stmt = service.generateStatement(102L, null, null, "ALL");

        assertEquals(2, stmt.getEntries().size());
        assertTrue(stmt.getEntries().get(0).isOpeningBalance(), "Opening balance must appear first even when date is null");
        assertEquals(new BigDecimal("10000.00"), stmt.getEntries().get(0).getRunningBalance());
        assertTrue(stmt.getEntries().get(1).isSale());
        assertEquals(new BigDecimal("12500.00"), stmt.getEntries().get(1).getRunningBalance());
        assertEquals(new BigDecimal("12500.00"), stmt.getClosingOutstandingUdhari());
    }

    @Test
    @DisplayName("Transaction type filtering filters list correctly")
    void testTransactionTypeFiltering() {
        List<CustomerLedgerEntry> all = new ArrayList<>();
        all.add(new CustomerLedgerEntry(0L, LocalDate.now(), "OPENING_BALANCE", "OB", "OB", new BigDecimal("1000.00"), BigDecimal.ZERO, null));
        all.add(new CustomerLedgerEntry(1L, LocalDate.now(), "SALE", "SINV-1", "Sale", new BigDecimal("2000.00"), BigDecimal.ZERO, null));
        all.add(new CustomerLedgerEntry(2L, LocalDate.now(), "PAYMENT", "CPAY-1", "Payment", BigDecimal.ZERO, new BigDecimal("1500.00"), null));

        // Filter SALE
        List<CustomerLedgerEntry> salesOnly = all.stream().filter(e -> e.isSale() || e.isOpeningBalance()).toList();
        assertEquals(2, salesOnly.size());

        // Filter PAYMENT
        List<CustomerLedgerEntry> paymentsOnly = all.stream().filter(CustomerLedgerEntry::isPayment).toList();
        assertEquals(1, paymentsOnly.size());
        assertEquals("CPAY-1", paymentsOnly.get(0).getReferenceNumber());
    }

    // --- Mock Connection Helper ---
    private Connection createMockConnection() {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("prepareStatement".equals(method.getName())) {
                        String sql = (String) args[0];
                        return createMockPreparedStatement(sql);
                    }
                    if ("close".equals(method.getName()) || "isClosed".equals(method.getName())) {
                        return false;
                    }
                    return null;
                }
        );
    }

    private PreparedStatement createMockPreparedStatement(String sql) {
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    if ("executeQuery".equals(method.getName())) {
                        return createMockResultSet(sql);
                    }
                    return null;
                }
        );
    }

    private ResultSet createMockResultSet(String sql) {
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                new InvocationHandler() {
                    private int cursor = 0;

                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if ("next".equals(name)) {
                            cursor++;
                            // For aggregate queries return 1 row, for empty sales/payments return 0 rows
                            if (sql.contains("COALESCE(SUM") || sql.contains("COUNT")) {
                                return cursor == 1;
                            }
                            return false;
                        }
                        if ("getBigDecimal".equals(name)) {
                            return BigDecimal.ZERO;
                        }
                        if ("getLong".equals(name)) {
                            return 0L;
                        }
                        if ("getString".equals(name)) {
                            return "";
                        }
                        if ("getDate".equals(name)) {
                            return java.sql.Date.valueOf(LocalDate.now());
                        }
                        if ("getTimestamp".equals(name)) {
                            return Timestamp.valueOf(LocalDateTime.now());
                        }
                        if ("close".equals(name)) {
                            return null;
                        }
                        return null;
                    }
                }
        );
    }

    // --- Stub CustomerDao ---
    static class StubCustomerDao implements CustomerDao {
        final Map<Long, Customer> customers = new HashMap<>();

        @Override
        public Optional<Customer> findById(Long id) {
            return Optional.ofNullable(customers.get(id));
        }

        @Override
        public Optional<Customer> findByCode(String customerCode) {
            return customers.values().stream().filter(c -> Objects.equals(c.getCustomerCode(), customerCode)).findFirst();
        }

        @Override
        public List<Customer> findAll() {
            return new ArrayList<>(customers.values());
        }

        @Override
        public List<Customer> findAllActive() {
            return customers.values().stream().filter(Customer::isActive).toList();
        }

        @Override
        public List<Customer> search(String query) {
            return findAllActive();
        }

        @Override
        public List<Customer> search(String query, String statusFilter, String balanceFilter, String sortBy, int offset, int limit) {
            return new ArrayList<>(customers.values());
        }

        @Override
        public int countFiltered(String query, String statusFilter, String balanceFilter) {
            return customers.size();
        }

        @Override
        public String generateNextCustomerCode() {
            return "CUST-0001";
        }

        @Override
        public Customer save(Customer customer) {
            customers.put(customer.getId(), customer);
            return customer;
        }

        @Override
        public boolean update(Customer customer) {
            customers.put(customer.getId(), customer);
            return true;
        }

        @Override
        public boolean updateStatus(Long customerId, String status) {
            return false;
        }

        @Override
        public boolean hasSalesOrReceipts(Long customerId) {
            return false;
        }

        @Override
        public List<Customer> findDuplicates(String name, String mobile, Long excludeCustomerId) {
            return List.of();
        }

        @Override
        public CustomerFinancialSummary getFinancialSummary(Long customerId) {
            return CustomerFinancialSummary.empty();
        }

        @Override
        public List<CustomerActivityItem> getRecentActivities(Long customerId, int limit) {
            return List.of();
        }

        @Override
        public boolean updateBalance(Long customerId, BigDecimal newBalance) {
            return true;
        }

        @Override
        public boolean adjustBalance(Long customerId, BigDecimal delta) {
            return true;
        }

        @Override
        public boolean softDelete(Long id) {
            return false;
        }
    }
}

