package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.CustomerDao;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerActivityItem;
import com.bajimandi.pjb.model.CustomerFinancialSummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerService Comprehensive Phase 10 Unit Tests")
class CustomerServiceTest {

    private StubCustomerDao stubCustomerDao;
    private StubAuditLogDao stubAuditLogDao;
    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        stubCustomerDao = new StubCustomerDao();
        stubAuditLogDao = new StubAuditLogDao();
        customerService = new CustomerService(stubCustomerDao, stubAuditLogDao);

        // Establish authenticated session for audit tracking
        UserSession.getInstance().startSession(1L, "owner");
    }

    @AfterEach
    void tearDown() {
        UserSession.getInstance().clearSession();
    }

    // --- 1. Register a new customer ---
    @Test
    @DisplayName("1. Register a new customer with valid inputs")
    void testRegisterNewCustomer() {
        Customer customer = new Customer();
        customer.setName("Suresh Deshmukh");
        customer.setMobile("9890112233");
        customer.setBusinessName("Deshmukh Traders");
        customer.setVillage("Jalna");
        customer.setAddress("Shop 12, Market Yard");

        Customer saved = customerService.registerCustomer(customer);

        assertNotNull(saved.getId(), "Generated customer ID should not be null");
        assertEquals("Suresh Deshmukh", saved.getName());
        assertEquals("ACTIVE", saved.getStatus());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_CREATED"));
    }

    // --- 2. Edit customer information ---
    @Test
    @DisplayName("2. Edit existing customer information and verify update and audit log")
    void testEditCustomerInformation() {
        Customer customer = new Customer();
        customer.setName("Ramesh Patil");
        customer.setMobile("9890223344");
        customer.setVillage("Sindkhed Raja");
        Customer saved = customerService.registerCustomer(customer);

        // Edit details
        saved.setName("Rameshwar Patil");
        saved.setBusinessName("Patil Agro Traders");
        saved.setVillage("Deulgaon Mahi");
        saved.setAddress("Near Old Bus Stand");

        boolean updated = customerService.updateCustomer(saved);
        assertTrue(updated, "Customer details should be updated successfully");

        Optional<Customer> reloaded = customerService.getCustomerById(saved.getId());
        assertTrue(reloaded.isPresent());
        assertEquals("Rameshwar Patil", reloaded.get().getName());
        assertEquals("Patil Agro Traders", reloaded.get().getBusinessName());
        assertEquals("Deulgaon Mahi", reloaded.get().getVillage());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_UPDATED"));
    }

    // --- 3. Search by name, mobile, business, and village ---
    @Test
    @DisplayName("3. Search customers across name, mobile, business name, and village")
    void testSearchCustomers() {
        Customer c1 = new Customer();
        c1.setName("Anand Borde");
        c1.setMobile("9822110011");
        c1.setBusinessName("Borde Vegetables");
        c1.setVillage("Mehkar");
        customerService.registerCustomer(c1);

        Customer c2 = new Customer();
        c2.setName("Ganesh Jagtap");
        c2.setMobile("9890334455");
        c2.setBusinessName("Shree Ganesh Kanda Batata");
        c2.setVillage("Lonar");
        customerService.registerCustomer(c2);

        // Search by Name
        List<Customer> byName = customerService.searchCustomers("Anand", "ALL", "ALL", "NAME_ASC", 0, 50);
        assertEquals(1, byName.size());
        assertEquals("Anand Borde", byName.get(0).getName());

        // Search by Mobile
        List<Customer> byMobile = customerService.searchCustomers("9890334455", "ALL", "ALL", "NAME_ASC", 0, 50);
        assertEquals(1, byMobile.size());
        assertEquals("Ganesh Jagtap", byMobile.get(0).getName());

        // Search by Business Name
        List<Customer> byBusiness = customerService.searchCustomers("Kanda Batata", "ALL", "ALL", "NAME_ASC", 0, 50);
        assertEquals(1, byBusiness.size());
        assertEquals("Ganesh Jagtap", byBusiness.get(0).getName());

        // Search by Village
        List<Customer> byVillage = customerService.searchCustomers("Mehkar", "ALL", "ALL", "NAME_ASC", 0, 50);
        assertEquals(1, byVillage.size());
        assertEquals("Anand Borde", byVillage.get(0).getName());
    }

    // --- 4. Filter active and inactive customers ---
    @Test
    @DisplayName("4. Filter customers by active and inactive statuses")
    void testFilterActiveAndInactiveCustomers() {
        Customer c1 = new Customer();
        c1.setName("Active Buyer");
        customerService.registerCustomer(c1);

        Customer c2 = new Customer();
        c2.setName("Inactive Buyer");
        Customer saved2 = customerService.registerCustomer(c2);
        customerService.deactivateCustomer(saved2.getId());

        List<Customer> activeOnly = customerService.searchCustomers("", "ACTIVE", "ALL", "NAME_ASC", 0, 50);
        assertEquals(1, activeOnly.size());
        assertEquals("Active Buyer", activeOnly.get(0).getName());

        List<Customer> inactiveOnly = customerService.searchCustomers("", "INACTIVE", "ALL", "NAME_ASC", 0, 50);
        assertEquals(1, inactiveOnly.size());
        assertEquals("Inactive Buyer", inactiveOnly.get(0).getName());

        List<Customer> all = customerService.searchCustomers("", "ALL", "ALL", "NAME_ASC", 0, 50);
        assertEquals(2, all.size());
    }

    // --- 5. Set a credit limit ---
    @Test
    @DisplayName("5. Set a credit limit and verify limit change audit log")
    void testSetCreditLimit() {
        Customer customer = new Customer();
        customer.setName("Vijay Shinde");
        customer.setCreditLimit(new BigDecimal("50000.00"));
        Customer saved = customerService.registerCustomer(customer);

        assertEquals(0, new BigDecimal("50000.00").compareTo(saved.getCreditLimit()));
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_CREDIT_LIMIT_CHANGED"));

        // Update credit limit
        saved.setCreditLimit(new BigDecimal("75000.00"));
        customerService.updateCustomer(saved);

        Optional<Customer> reloaded = customerService.getCustomerById(saved.getId());
        assertTrue(reloaded.isPresent());
        assertEquals(0, new BigDecimal("75000.00").compareTo(reloaded.get().getCreditLimit()));
    }

    // --- 6. Save customer without credit limit (null/unlimited) ---
    @Test
    @DisplayName("6. Save customer without credit limit (null implies unlimited)")
    void testSaveCustomerWithoutCreditLimit() {
        Customer customer = new Customer();
        customer.setName("Trusted Cash Buyer");
        customer.setCreditLimit(null);

        Customer saved = customerService.registerCustomer(customer);
        assertNull(saved.getCreditLimit());
        assertFalse(saved.hasCreditLimit());
        assertEquals("No Limit (मर्यादा नाही)", saved.getFormattedCreditLimit());
    }

    // --- 7. Create customer with opening balance ---
    @Test
    @DisplayName("7. Create customer with opening balance and verify audit log")
    void testCreateCustomerWithOpeningBalance() {
        Customer customer = new Customer();
        customer.setName("Historical Debtor");
        customer.setOpeningBalance(new BigDecimal("15000.00"));
        customer.setOpeningBalanceDate(LocalDate.now().minusDays(5));

        Customer saved = customerService.registerCustomer(customer);
        assertEquals(0, new BigDecimal("15000.00").compareTo(saved.getOpeningBalance()));
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_OPENING_BALANCE_SET"));
    }

    // --- 8. Verify opening balance appears in outstanding balance ---
    @Test
    @DisplayName("8. Verify opening balance appears in outstanding balance")
    void testOpeningBalanceAppearsInOutstanding() {
        Customer customer = new Customer();
        customer.setName("Dattatray Pawar");
        customer.setOpeningBalance(new BigDecimal("8500.00"));
        customer.setOpeningBalanceDate(LocalDate.now().minusMonths(1));
        Customer saved = customerService.registerCustomer(customer);

        CustomerFinancialSummary summary = customerService.getFinancialSummary(saved.getId());
        // Outstanding = 8,500 opening + 0 sales - 0 allocated = 8,500.00
        assertEquals(0, new BigDecimal("8500.00").compareTo(summary.getOutstandingBalance()));
        assertTrue(summary.hasOutstandingDebt());
    }

    // --- 9. Verify opening balance is not counted as a sale ---
    @Test
    @DisplayName("9. Verify opening balance is not counted as a sale")
    void testOpeningBalanceNotCountedAsSale() {
        Customer customer = new Customer();
        customer.setName("Balaji Traders");
        customer.setOpeningBalance(new BigDecimal("25000.00"));
        Customer saved = customerService.registerCustomer(customer);

        CustomerFinancialSummary summary = customerService.getFinancialSummary(saved.getId());
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.getTotalFinalizedSales()), "Total sales should remain 0");
        assertEquals(0, summary.getFinalizedSalesCount(), "Sales count should be 0");
    }

    // --- 10. Verify customer advance is segregated and not subtracted from invoices ---
    @Test
    @DisplayName("10. Verify customer advance is segregated and not automatically subtracted from invoices")
    void testCustomerAdvanceSegregation() {
        Customer customer = new Customer();
        customer.setName("Advance Payer");
        Customer saved = customerService.registerCustomer(customer);

        // Setup mock transactions:
        // Finalized Sales = ₹ 12,000.00
        // Receipts = ₹ 5,000.00 (Unallocated advance)
        stubCustomerDao.mockSalesAndReceipts(saved.getId(),
                new BigDecimal("12000.00"), 1,
                new BigDecimal("5000.00"), BigDecimal.ZERO);

        CustomerFinancialSummary summary = customerService.getFinancialSummary(saved.getId());

        // Outstanding = 0 opening + 12,000 sales - 0 allocated = 12,000.00
        assertEquals(0, new BigDecimal("12000.00").compareTo(summary.getOutstandingBalance()));

        // Advance = 5,000 receipts - 0 allocated = 5,000.00 (segregated)
        assertEquals(0, new BigDecimal("5000.00").compareTo(summary.getCustomerAdvance()));
        assertTrue(summary.hasAdvance());

        // Advance MUST NOT automatically offset invoices without an explicit allocation
        assertNotEquals(0, new BigDecimal("7000.00").compareTo(summary.getOutstandingBalance()),
                "Advance should not be automatically subtracted from outstanding balance");
    }

    // --- 11. Deactivate and reactivate customer ---
    @Test
    @DisplayName("11. Deactivate and reactivate customer account")
    void testDeactivateAndReactivateCustomer() {
        Customer customer = new Customer();
        customer.setName("Vasant Rao");
        Customer saved = customerService.registerCustomer(customer);
        assertTrue(saved.isActive());

        // Deactivate
        boolean deactivated = customerService.deactivateCustomer(saved.getId());
        assertTrue(deactivated);
        Optional<Customer> inactive = customerService.getCustomerById(saved.getId());
        assertTrue(inactive.isPresent());
        assertFalse(inactive.get().isActive());
        assertEquals("INACTIVE", inactive.get().getStatus());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_DEACTIVATED"));

        // Reactivate
        boolean reactivated = customerService.reactivateCustomer(saved.getId());
        assertTrue(reactivated);
        Optional<Customer> active = customerService.getCustomerById(saved.getId());
        assertTrue(active.isPresent());
        assertTrue(active.get().isActive());
        assertEquals("ACTIVE", active.get().getStatus());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_REACTIVATED"));
    }

    // --- 12. Verify historical records remain intact on deactivation ---
    @Test
    @DisplayName("12. Verify historical transactions and balances remain intact after deactivation")
    void testHistoricalRecordsRemainIntact() {
        Customer customer = new Customer();
        customer.setName("Old Buyer With Debt");
        customer.setOpeningBalance(new BigDecimal("10000.00"));
        Customer saved = customerService.registerCustomer(customer);

        stubCustomerDao.mockSalesAndReceipts(saved.getId(),
                new BigDecimal("50000.00"), 3,
                new BigDecimal("20000.00"), new BigDecimal("20000.00"));

        // Deactivate
        customerService.deactivateCustomer(saved.getId());

        // Verify summary still accessible and historical balance preserved
        CustomerFinancialSummary summary = customerService.getFinancialSummary(saved.getId());
        // Outstanding = 10,000 + 50,000 - 20,000 = 40,000.00
        assertEquals(0, new BigDecimal("40000.00").compareTo(summary.getOutstandingBalance()));
        assertEquals(3, summary.getFinalizedSalesCount());
    }

    // --- 13. Verify audit logs ---
    @Test
    @DisplayName("13. Verify comprehensive audit trail for all customer operations")
    void testAuditLogsVerification() {
        Customer customer = new Customer();
        customer.setName("Audit Test Buyer");
        customer.setOpeningBalance(new BigDecimal("5000.00"));
        customer.setCreditLimit(new BigDecimal("20000.00"));
        Customer saved = customerService.registerCustomer(customer);

        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_CREATED"));
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_OPENING_BALANCE_SET"));
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_CREDIT_LIMIT_CHANGED"));

        // Update details
        saved.setCreditLimit(new BigDecimal("30000.00"));
        customerService.updateCustomer(saved);

        // Deactivate
        customerService.deactivateCustomer(saved.getId());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_DEACTIVATED"));

        // Reactivate
        customerService.reactivateCustomer(saved.getId());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_REACTIVATED"));
    }

    // --- 14. Verify credit limit check logic ---
    @Test
    @DisplayName("14. Verify credit limit check logic (isSaleAllowedUnderCreditLimit)")
    void testCreditLimitCheckLogic() {
        Customer customer = new Customer();
        customer.setName("Credit Check Buyer");
        customer.setCreditLimit(new BigDecimal("50000.00"));
        Customer saved = customerService.registerCustomer(customer);

        // Set current outstanding to 40,000.00
        stubCustomerDao.mockSalesAndReceipts(saved.getId(),
                new BigDecimal("40000.00"), 2,
                BigDecimal.ZERO, BigDecimal.ZERO);

        // Sale of 5,000 -> Projected = 45,000 <= 50,000 -> ALLOWED
        assertTrue(customerService.isSaleAllowedUnderCreditLimit(saved.getId(), new BigDecimal("5000.00")));
        assertEquals(0, new BigDecimal("45000.00").compareTo(
                customerService.getProjectedOutstanding(saved.getId(), new BigDecimal("5000.00"))));

        // Sale of 10,000 -> Projected = 50,000 <= 50,000 -> ALLOWED (exactly on limit)
        assertTrue(customerService.isSaleAllowedUnderCreditLimit(saved.getId(), new BigDecimal("10000.00")));

        // Sale of 15,000 -> Projected = 55,000 > 50,000 -> EXCEEDED / NOT ALLOWED
        assertFalse(customerService.isSaleAllowedUnderCreditLimit(saved.getId(), new BigDecimal("15000.00")));
        assertEquals(0, new BigDecimal("55000.00").compareTo(
                customerService.getProjectedOutstanding(saved.getId(), new BigDecimal("15000.00"))));

        // When credit limit is null (unlimited), any sale amount is allowed
        saved.setCreditLimit(null);
        customerService.updateCustomer(saved);
        assertTrue(customerService.isSaleAllowedUnderCreditLimit(saved.getId(), new BigDecimal("500000.00")));
    }

    // =========================================================================
    // Stubs for In-Memory Unit Testing
    // =========================================================================

    private static class StubCustomerDao implements CustomerDao {
        final Map<Long, Customer> customers = new LinkedHashMap<>();
        final AtomicLong idGen = new AtomicLong(1);
        final Map<Long, MockFinancialData> mockFinances = new HashMap<>();

        void mockSalesAndReceipts(Long customerId, BigDecimal sales, int salesCount,
                                 BigDecimal receipts, BigDecimal allocatedReceipts) {
            mockFinances.put(customerId, new MockFinancialData(sales, salesCount, receipts, allocatedReceipts));
        }

        @Override
        public Optional<Customer> findById(Long id) {
            Customer c = customers.get(id);
            return c != null ? Optional.of(cloneCustomer(c)) : Optional.empty();
        }

        @Override
        public Optional<Customer> findByCode(String customerCode) {
            return customers.values().stream()
                    .filter(c -> customerCode.equalsIgnoreCase(c.getCustomerCode()))
                    .findFirst()
                    .map(this::cloneCustomer);
        }

        @Override
        public List<Customer> findAll() {
            return customers.values().stream().map(this::cloneCustomer).collect(Collectors.toList());
        }

        @Override
        public List<Customer> findAllActive() {
            return customers.values().stream()
                    .filter(Customer::isActive)
                    .map(this::cloneCustomer)
                    .collect(Collectors.toList());
        }

        @Override
        public List<Customer> search(String query) {
            return search(query, "ALL", "ALL", "NAME_ASC", 0, 100);
        }

        @Override
        public List<Customer> search(String query, String statusFilter, String balanceFilter, String sortBy, int offset, int limit) {
            String q = query != null ? query.trim().toLowerCase() : "";
            return customers.values().stream()
                    .filter(c -> {
                        if (!q.isEmpty()) {
                            boolean matchName = c.getName() != null && c.getName().toLowerCase().contains(q);
                            boolean matchMobile = c.getMobile() != null && c.getMobile().toLowerCase().contains(q);
                            boolean matchBusiness = c.getBusinessName() != null && c.getBusinessName().toLowerCase().contains(q);
                            boolean matchVillage = c.getVillage() != null && c.getVillage().toLowerCase().contains(q);
                            if (!matchName && !matchMobile && !matchBusiness && !matchVillage) return false;
                        }
                        if ("ACTIVE".equalsIgnoreCase(statusFilter) && !c.isActive()) return false;
                        if ("INACTIVE".equalsIgnoreCase(statusFilter) && c.isActive()) return false;
                        return true;
                    })
                    .sorted((c1, c2) -> c1.getName().compareToIgnoreCase(c2.getName()))
                    .skip(offset)
                    .limit(limit)
                    .map(this::cloneCustomer)
                    .collect(Collectors.toList());
        }

        @Override
        public int countFiltered(String query, String statusFilter, String balanceFilter) {
            return search(query, statusFilter, balanceFilter, "NAME_ASC", 0, Integer.MAX_VALUE).size();
        }

        @Override
        public String generateNextCustomerCode() {
            return String.format("C%04d", idGen.get());
        }

        @Override
        public Customer save(Customer customer) {
            long newId = idGen.getAndIncrement();
            customer.setId(newId);
            if (customer.getStatus() == null) customer.setStatus("ACTIVE");
            if (customer.getOpeningBalance() == null) customer.setOpeningBalance(BigDecimal.ZERO);
            if (customer.getCreatedAt() == null) customer.setCreatedAt(LocalDateTime.now());
            customers.put(newId, cloneCustomer(customer));
            return cloneCustomer(customer);
        }

        @Override
        public boolean update(Customer customer) {
            if (customer == null || customer.getId() == null || !customers.containsKey(customer.getId())) {
                return false;
            }
            customers.put(customer.getId(), cloneCustomer(customer));
            return true;
        }

        @Override
        public boolean updateStatus(Long customerId, String status) {
            Customer c = customers.get(customerId);
            if (c == null) return false;
            c.setStatus(status);
            return true;
        }

        @Override
        public boolean hasSalesOrReceipts(Long customerId) {
            MockFinancialData m = mockFinances.get(customerId);
            return m != null && (m.salesCount > 0 || m.receipts.compareTo(BigDecimal.ZERO) > 0);
        }

        @Override
        public List<Customer> findDuplicates(String name, String mobile, Long excludeCustomerId) {
            return customers.values().stream()
                    .filter(c -> excludeCustomerId == null || !excludeCustomerId.equals(c.getId()))
                    .filter(c -> (mobile != null && mobile.equals(c.getMobile())) ||
                            (name != null && name.equalsIgnoreCase(c.getName())))
                    .map(this::cloneCustomer)
                    .collect(Collectors.toList());
        }

        @Override
        public CustomerFinancialSummary getFinancialSummary(Long customerId) {
            Customer c = customers.get(customerId);
            if (c == null) return CustomerFinancialSummary.empty(customerId, "");

            MockFinancialData m = mockFinances.getOrDefault(customerId,
                    new MockFinancialData(BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO));

            return new CustomerFinancialSummary(
                    customerId, c.getName(),
                    c.getOpeningBalance(), c.getOpeningBalanceDate(),
                    m.sales, m.salesCount,
                    m.receipts, m.allocatedReceipts,
                    c.getCreditLimit()
            );
        }

        @Override
        public List<CustomerActivityItem> getRecentActivities(Long customerId, int limit) {
            return Collections.emptyList();
        }

        @Override
        public boolean updateBalance(Long customerId, BigDecimal newBalance) {
            Customer c = customers.get(customerId);
            if (c == null) return false;
            c.setCurrentBalance(newBalance);
            return true;
        }

        @Override
        public boolean adjustBalance(Long customerId, BigDecimal delta) {
            Customer c = customers.get(customerId);
            if (c == null) return false;
            BigDecimal current = c.getCurrentBalance() != null ? c.getCurrentBalance() : BigDecimal.ZERO;
            c.setCurrentBalance(current.add(delta));
            return true;
        }

        @Override
        public boolean softDelete(Long id) {
            return updateStatus(id, "INACTIVE");
        }

        private Customer cloneCustomer(Customer original) {
            Customer c = new Customer();
            c.setId(original.getId());
            c.setName(original.getName());
            c.setMobile(original.getMobile());
            c.setBusinessName(original.getBusinessName());
            c.setAddress(original.getAddress());
            c.setVillage(original.getVillage());
            c.setCreditLimit(original.getCreditLimit());
            c.setOpeningBalance(original.getOpeningBalance());
            c.setOpeningBalanceDate(original.getOpeningBalanceDate());
            c.setStatus(original.getStatus());
            c.setCurrentBalance(original.getCurrentBalance());
            c.setCurrentOutstanding(original.getCurrentOutstanding());
            c.setCustomerAdvance(original.getCustomerAdvance());
            c.setCreatedAt(original.getCreatedAt());
            return c;
        }
    }

    private static class MockFinancialData {
        final BigDecimal sales;
        final int salesCount;
        final BigDecimal receipts;
        final BigDecimal allocatedReceipts;

        MockFinancialData(BigDecimal sales, int salesCount, BigDecimal receipts, BigDecimal allocatedReceipts) {
            this.sales = sales;
            this.salesCount = salesCount;
            this.receipts = receipts;
            this.allocatedReceipts = allocatedReceipts;
        }
    }

    private static class StubAuditLogDao implements AuditLogDAO {
        final List<AuditLog> logs = new ArrayList<>();

        @Override
        public void log(AuditLog auditLog) {
            logs.add(auditLog);
        }

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
            AuditLog log = new AuditLog();
            log.setUserId(userId);
            log.setActionType(actionType);
            log.setModuleName(moduleName);
            log.setRecordId(recordId);
            log.setDescription(description);
            log.setCreatedAt(LocalDateTime.now());
            logs.add(log);
        }

        boolean hasAction(String actionType) {
            return logs.stream().anyMatch(l -> actionType.equalsIgnoreCase(l.getActionType()));
        }
    }
}
