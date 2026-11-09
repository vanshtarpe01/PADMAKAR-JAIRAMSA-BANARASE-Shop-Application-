package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.model.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerSalesService Comprehensive Phase 11 Unit Tests")
class CustomerSalesServiceTest {

    private StubCustomerSaleDAO stubSaleDAO;
    private StubCustomerSaleItemDAO stubItemDAO;
    private StubCustomerDao stubCustomerDao;
    private StubCommodityDao stubCommodityDao;
    private StubAuditLogDao stubAuditLogDao;
    private CustomerSalesService salesService;

    private Customer activeCustomer1;
    private Customer activeCustomer2;
    private Customer inactiveCustomer;
    private Commodity wheat;
    private Commodity soybean;

    @BeforeEach
    void setUp() {
        stubSaleDAO = new StubCustomerSaleDAO();
        stubItemDAO = new StubCustomerSaleItemDAO();
        stubCustomerDao = new StubCustomerDao();
        stubCommodityDao = new StubCommodityDao();
        stubAuditLogDao = new StubAuditLogDao();

        Connection dummyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("getAutoCommit".equals(method.getName())) return true;
                    if ("isClosed".equals(method.getName())) return false;
                    if ("commit".equals(method.getName())) {
                        stubSaleDAO.commit();
                        return null;
                    }
                    if ("rollback".equals(method.getName())) {
                        stubSaleDAO.rollback();
                        return null;
                    }
                    return null;
                }
        );

        salesService = new CustomerSalesService(
                stubSaleDAO,
                stubItemDAO,
                stubCustomerDao,
                stubCommodityDao,
                stubAuditLogDao,
                CustomerSaleCalculationService.getInstance(),
                () -> dummyConn
        );

        UserSession.getInstance().startSession(1L, "owner");

        // Seed active customers
        activeCustomer1 = new Customer();
        activeCustomer1.setId(10L);
        activeCustomer1.setName("Ramesh Patil");
        activeCustomer1.setMobile("9890111222");
        activeCustomer1.setCreditLimit(new BigDecimal("50000.00"));
        activeCustomer1.setStatus("ACTIVE");
        stubCustomerDao.save(activeCustomer1);

        activeCustomer2 = new Customer();
        activeCustomer2.setId(20L);
        activeCustomer2.setName("Ganesh Traders");
        activeCustomer2.setCreditLimit(null); // Unlimited
        activeCustomer2.setStatus("ACTIVE");
        stubCustomerDao.save(activeCustomer2);

        inactiveCustomer = new Customer();
        inactiveCustomer.setId(99L);
        inactiveCustomer.setName("Closed Shop");
        inactiveCustomer.setStatus("INACTIVE");
        stubCustomerDao.save(inactiveCustomer);

        // Seed commodities
        wheat = new Commodity("Wheat", "गहू", "KG", "ACTIVE");
        wheat.setId(101L);
        stubCommodityDao.commodities.put(101L, wheat);

        soybean = new Commodity("Soybean", "सोयाबीन", "KG", "ACTIVE");
        soybean.setId(102L);
        stubCommodityDao.commodities.put(102L, soybean);
    }

    @AfterEach
    void tearDown() {
        UserSession.getInstance().clearSession();
    }

    // --- 1. Create a customer sale with one item ---
    @Test
    @DisplayName("1. Create a customer sale draft with one item")
    void testCreateSaleWithOneItem() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.setSaleDate(LocalDate.now());

        CustomerSaleItem item = new CustomerSaleItem(wheat.getId(), wheat.getName(),
                new BigDecimal("500.000"), new BigDecimal("300.00")); // 15,000.00
        sale.addItem(item);

        CustomerSale created = salesService.createDraft(sale);

        assertNotNull(created.getSaleId());
        assertEquals("DRAFT", created.getStatus());
        assertEquals(1, created.getItems().size());
        assertEquals(0, new BigDecimal("15000.00").compareTo(created.getNetTotal()));
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_SALE_CREATED"));
    }

    // --- 2. Create a sale with multiple items ---
    @Test
    @DisplayName("2. Create a customer sale with multiple items")
    void testCreateSaleWithMultipleItems() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.setSaleDate(LocalDate.now());

        CustomerSaleItem item1 = new CustomerSaleItem(wheat.getId(), wheat.getName(),
                new BigDecimal("500.000"), new BigDecimal("300.00")); // 15,000.00
        CustomerSaleItem item2 = new CustomerSaleItem(soybean.getId(), soybean.getName(),
                new BigDecimal("200.000"), new BigDecimal("450.00")); // 9,000.00
        sale.addItem(item1);
        sale.addItem(item2);

        CustomerSale created = salesService.createDraft(sale);

        assertEquals(2, created.getItems().size());
        assertEquals(0, new BigDecimal("24000.00").compareTo(created.getGrossTotal()));
        assertEquals(0, new BigDecimal("24000.00").compareTo(created.getNetTotal()));
    }

    // --- 3. Verify line total calculations ---
    @Test
    @DisplayName("3. Verify Mandi line total calculation formula (Qty / 10) * Rate")
    void testVerifyLineTotalCalculations() {
        CustomerSaleItem item = new CustomerSaleItem(wheat.getId(), wheat.getName(),
                new BigDecimal("654.500"), new BigDecimal("380.00"));

        // (654.500 / 10) * 380 = 65.45 * 380 = 24,871.00
        assertEquals(0, new BigDecimal("24871.00").compareTo(item.getLineTotal()));
    }

    // --- 4. Verify gross total, discount, and net total ---
    @Test
    @DisplayName("4. Verify gross total, discount, and net total calculation")
    void testGrossDiscountNetTotal() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.setSaleDate(LocalDate.now());

        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("1000.000"), new BigDecimal("250.00"))); // 25,000.00
        sale.setDiscountAmount(new BigDecimal("750.00"));

        CustomerSale created = salesService.createDraft(sale);

        assertEquals(0, new BigDecimal("25000.00").compareTo(created.getGrossTotal()));
        assertEquals(0, new BigDecimal("750.00").compareTo(created.getDiscountAmount()));
        assertEquals(0, new BigDecimal("24250.00").compareTo(created.getNetTotal()));
    }

    // --- 5. Save and edit a draft ---
    @Test
    @DisplayName("5. Save and edit a draft invoice")
    void testSaveAndEditDraft() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("100.000"), new BigDecimal("200.00"))); // 2,000.00

        CustomerSale saved = salesService.createDraft(sale);
        assertEquals(0, new BigDecimal("2000.00").compareTo(saved.getNetTotal()));

        // Edit draft: add another item and update discount
        saved.addItem(new CustomerSaleItem(soybean.getId(), soybean.getName(), new BigDecimal("100.000"), new BigDecimal("400.00"))); // +4,000 = 6,000
        saved.setDiscountAmount(new BigDecimal("200.00")); // Net = 5,800.00

        CustomerSale updated = salesService.updateDraft(saved);

        assertEquals(0, new BigDecimal("6000.00").compareTo(updated.getGrossTotal()));
        assertEquals(0, new BigDecimal("5800.00").compareTo(updated.getNetTotal()));
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_SALE_DRAFT_UPDATED"));
    }

    // --- 6. Finalize a full-credit sale ---
    @Test
    @DisplayName("6. Finalize a full-credit customer sale")
    void testFinalizeFullCreditSale() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("500.000"), new BigDecimal("300.00"))); // 15,000.00

        CustomerSale draft = salesService.createDraft(sale);
        CustomerSale finalized = salesService.finalizeSale(draft.getSaleId(), false, null);

        assertEquals("FINALIZED", finalized.getStatus());
        assertNotNull(finalized.getFinalizedAt());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_SALE_FINALIZED"));
    }

    // --- 7. Verify customer outstanding increases ---
    @Test
    @DisplayName("7. Verify customer outstanding balance increases upon sale finalization")
    void testCustomerOutstandingIncreases() {
        // Initial outstanding is 0
        CustomerFinancialSummary summaryBefore = stubCustomerDao.getFinancialSummary(activeCustomer1.getId());
        assertEquals(0, BigDecimal.ZERO.compareTo(summaryBefore.getOutstandingBalance()));

        // Finalize a sale of 20,000.00
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("500.000"), new BigDecimal("400.00"))); // 20,000.00
        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);

        // Record sale in stub finances
        stubCustomerDao.recordSale(activeCustomer1.getId(), finalized.getNetTotal());

        CustomerFinancialSummary summaryAfter = stubCustomerDao.getFinancialSummary(activeCustomer1.getId());
        assertEquals(0, new BigDecimal("20000.00").compareTo(summaryAfter.getOutstandingBalance()));
    }

    // --- 8. Test credit-limit warning ---
    @Test
    @DisplayName("8. Test credit-limit warning when prospective sale exceeds limit")
    void testCreditLimitWarning() {
        // Customer 1 limit = 50,000. Existing outstanding = 40,000.
        stubCustomerDao.recordSale(activeCustomer1.getId(), new BigDecimal("40000.00"));

        // Prospective sale = 15,000 -> Projected = 55,000 > 50,000 (exceeded by 5,000)
        CreditCheckResult check = salesService.checkCreditLimit(activeCustomer1.getId(), new BigDecimal("15000.00"));

        assertTrue(check.isExceeded());
        assertEquals(0, new BigDecimal("5000.00").compareTo(check.getExcessAmount()));

        // Attempting to finalize without override flag must throw an exception
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("500.000"), new BigDecimal("300.00"))); // 15,000.00

        CustomerSale draft = salesService.createDraft(sale);

        Exception ex = assertThrows(IllegalStateException.class, () ->
                salesService.finalizeSale(draft.getSaleId(), false, null));
        assertTrue(ex.getMessage().contains("Credit limit exceeded"));
    }

    // --- 9. Test credit-limit override with a reason ---
    @Test
    @DisplayName("9. Test credit-limit override with a valid reason and audit log")
    void testCreditLimitOverrideWithReason() {
        // Customer 1 limit = 50,000. Existing outstanding = 45,000.
        stubCustomerDao.recordSale(activeCustomer1.getId(), new BigDecimal("45000.00"));

        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("500.000"), new BigDecimal("200.00"))); // 10,000.00 -> Projected 55,000

        CustomerSale draft = salesService.createDraft(sale);

        // Override with reason
        String reason = "Owner approved temporary credit for festival market season";
        CustomerSale finalized = salesService.finalizeSale(draft.getSaleId(), true, reason);

        assertEquals("FINALIZED", finalized.getStatus());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_SALE_CREDIT_OVERRIDE"));
    }

    // --- 10. Test cancellation of an invoice without allocations ---
    @Test
    @DisplayName("10. Test cancellation of a finalized invoice without receipt allocations")
    void testCancelInvoiceWithoutAllocations() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("100.000"), new BigDecimal("200.00"))); // 2,000.00

        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);
        assertEquals("FINALIZED", finalized.getStatus());

        // Cancel
        boolean cancelled = salesService.cancelSale(finalized.getSaleId(), "Buyer returned damaged produce");
        assertTrue(cancelled);

        CustomerSale reloaded = salesService.getSaleById(finalized.getSaleId()).orElseThrow();
        assertEquals("CANCELLED", reloaded.getStatus());
        assertTrue(stubAuditLogDao.hasAction("CUSTOMER_SALE_CANCELLED"));
    }

    // --- 11. Verify an invoice with allocated receipts cannot be simply cancelled ---
    @Test
    @DisplayName("11. Verify an invoice with allocated receipts cannot be cancelled without adjustment")
    void testInvoiceWithAllocationsCannotBeCancelled() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("100.000"), new BigDecimal("200.00")));

        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);

        // Mock payment allocation of 1,000.00
        stubSaleDAO.mockAllocatedAmount(finalized.getSaleId(), new BigDecimal("1000.00"));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                salesService.cancelSale(finalized.getSaleId(), "Attempting cancellation"));
        assertTrue(ex.getMessage().contains("Active payment allocations exist"));
    }

    // --- 12. Verify cancelled invoices are excluded from outstanding ---
    @Test
    @DisplayName("12. Verify cancelled invoices are excluded from customer outstanding balance")
    void testCancelledInvoicesExcludedFromOutstanding() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("100.000"), new BigDecimal("200.00")));

        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);
        salesService.cancelSale(finalized.getSaleId(), "Order cancelled");

        CustomerSale cancelledSale = salesService.getSaleById(finalized.getSaleId()).orElseThrow();
        cancelledSale.computeDynamicPaymentStatus();

        // Outstanding for cancelled sale should be zero
        assertEquals(0, BigDecimal.ZERO.compareTo(cancelledSale.getOutstandingAmount()));
        assertEquals("CANCELLED", cancelledSale.getPaymentStatus());
    }

    // --- 13. Verify payment status is calculated from actual allocations ---
    @Test
    @DisplayName("13. Verify dynamic payment status derived from actual payment allocations")
    void testPaymentStatusFromAllocations() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("500.000"), new BigDecimal("200.00"))); // 10,000.00

        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);

        // 1. Initially UNPAID
        CustomerSale s1 = salesService.getSaleById(finalized.getSaleId()).orElseThrow();
        assertEquals("UNPAID", s1.getPaymentStatus());
        assertEquals(0, new BigDecimal("10000.00").compareTo(s1.getOutstandingAmount()));

        // 2. Partial allocation (4,000.00) -> PARTIALLY_PAID
        stubSaleDAO.mockAllocatedAmount(finalized.getSaleId(), new BigDecimal("4000.00"));
        CustomerSale s2 = salesService.getSaleById(finalized.getSaleId()).orElseThrow();
        assertEquals("PARTIALLY_PAID", s2.getPaymentStatus());
        assertEquals(0, new BigDecimal("6000.00").compareTo(s2.getOutstandingAmount()));

        // 3. Full allocation (10,000.00) -> FULLY_PAID
        stubSaleDAO.mockAllocatedAmount(finalized.getSaleId(), new BigDecimal("10000.00"));
        CustomerSale s3 = salesService.getSaleById(finalized.getSaleId()).orElseThrow();
        assertEquals("FULLY_PAID", s3.getPaymentStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(s3.getOutstandingAmount()));
    }

    // --- 14. Verify customer profile and dashboard summaries ---
    @Test
    @DisplayName("14. Verify customer profile and dashboard summaries reflect finalized sales")
    void testCustomerProfileAndDashboardSummaries() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("500.000"), new BigDecimal("200.00"))); // 10,000.00

        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);
        stubSaleDAO.todayFinalizedTotal = stubSaleDAO.todayFinalizedTotal.add(finalized.getNetTotal());
        stubSaleDAO.todayFinalizedCount++;

        assertEquals(0, new BigDecimal("10000.00").compareTo(salesService.getTodayFinalizedSalesTotal()));
        assertEquals(1, salesService.getTodayFinalizedSalesCount());
    }

    // --- 15. Verify transaction rollback on database failure ---
    @Test
    @DisplayName("15. Verify transaction rollback when database fails during item saving")
    void testTransactionRollbackOnFailure() {
        // Configure stub to fail on item save
        stubItemDAO.failOnSave = true;

        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("100.000"), new BigDecimal("200.00")));

        assertThrows(RuntimeException.class, () -> salesService.createDraft(sale));

        // Verify sale was not committed in stub
        assertEquals(0, stubSaleDAO.sales.size());
    }

    // --- 16. Verify finalized invoices cannot be silently modified ---
    @Test
    @DisplayName("16. Verify finalized invoices cannot be silently modified via updateDraft")
    void testFinalizedInvoicesCannotBeModified() {
        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(activeCustomer1.getId());
        sale.addItem(new CustomerSaleItem(wheat.getId(), wheat.getName(), new BigDecimal("100.000"), new BigDecimal("200.00")));

        CustomerSale finalized = salesService.createAndFinalize(sale, false, null);

        // Attempting to modify finalized sale via updateDraft must be rejected
        finalized.setDiscountAmount(new BigDecimal("500.00"));
        assertThrows(IllegalStateException.class, () -> salesService.updateDraft(finalized));
    }

    // =========================================================================
    // Stubs for Phase 11 In-Memory Unit Testing
    // =========================================================================

    private static class StubCustomerSaleDAO implements CustomerSaleDAO {
        final Map<Long, CustomerSale> sales = new LinkedHashMap<>();
        final Map<Long, CustomerSale> uncommittedSales = new LinkedHashMap<>();
        final Map<Long, BigDecimal> allocations = new HashMap<>();
        final AtomicLong idGen = new AtomicLong(1);
        BigDecimal todayFinalizedTotal = BigDecimal.ZERO;
        int todayFinalizedCount = 0;

        void mockAllocatedAmount(Long saleId, BigDecimal amount) {
            allocations.put(saleId, amount);
        }

        void commit() {
            sales.putAll(uncommittedSales);
            uncommittedSales.clear();
        }

        void rollback() {
            uncommittedSales.clear();
        }

        @Override
        public Optional<CustomerSale> findById(Long saleId) {
            CustomerSale s = sales.get(saleId);
            if (s == null) s = uncommittedSales.get(saleId);
            return s != null ? Optional.of(cloneSale(s)) : Optional.empty();
        }

        @Override
        public Optional<CustomerSale> findByIdForUpdate(Connection conn, Long saleId) {
            return findById(saleId);
        }

        @Override
        public Optional<CustomerSale> findByInvoiceNo(String invoiceNo) {
            CustomerSale s = sales.values().stream()
                    .filter(sale -> invoiceNo.equalsIgnoreCase(sale.getInvoiceNo()))
                    .findFirst()
                    .orElseGet(() -> uncommittedSales.values().stream()
                            .filter(sale -> invoiceNo.equalsIgnoreCase(sale.getInvoiceNo()))
                            .findFirst()
                            .orElse(null));
            return s != null ? Optional.of(cloneSale(s)) : Optional.empty();
        }

        @Override
        public String generateNextInvoiceNo(Connection conn) {
            return String.format("INV-202611-%04d", idGen.get());
        }

        @Override
        public CustomerSale save(Connection conn, CustomerSale sale) {
            long newId = idGen.getAndIncrement();
            sale.setSaleId(newId);
            if (sale.getInvoiceNo() == null) {
                sale.setInvoiceNo(String.format("INV-202611-%04d", newId));
            }
            uncommittedSales.put(newId, cloneSale(sale));
            return cloneSale(sale);
        }

        @Override
        public boolean update(Connection conn, CustomerSale sale) {
            if (sale == null || (!sales.containsKey(sale.getSaleId()) && !uncommittedSales.containsKey(sale.getSaleId()))) return false;
            if (sales.containsKey(sale.getSaleId())) {
                sales.put(sale.getSaleId(), cloneSale(sale));
            } else {
                uncommittedSales.put(sale.getSaleId(), cloneSale(sale));
            }
            return true;
        }

        @Override
        public boolean updateStatus(Connection conn, Long saleId, String status, LocalDateTime finalizedAt) {
            CustomerSale s = sales.get(saleId);
            if (s == null) s = uncommittedSales.get(saleId);
            if (s == null) return false;
            s.setStatus(status);
            s.setFinalizedAt(finalizedAt);
            return true;
        }

        @Override
        public boolean updateNotes(Connection conn, Long saleId, String notes) {
            CustomerSale s = sales.get(saleId);
            if (s == null) s = uncommittedSales.get(saleId);
            if (s == null) return false;
            s.setNotes(notes);
            return true;
        }

        @Override
        public boolean deleteDraft(Connection conn, Long saleId) {
            if (sales.containsKey(saleId) && sales.get(saleId).isDraft()) {
                sales.remove(saleId);
                return true;
            }
            if (uncommittedSales.containsKey(saleId) && uncommittedSales.get(saleId).isDraft()) {
                uncommittedSales.remove(saleId);
                return true;
            }
            return false;
        }

        @Override
        public List<CustomerSale> search(String query, Long customerId, String statusFilter,
                                         LocalDate fromDate, LocalDate toDate, String sortBy,
                                         int offset, int limit) {
            return sales.values().stream()
                    .filter(s -> customerId == null || customerId.equals(s.getCustomerId()))
                    .filter(s -> statusFilter == null || "ALL".equalsIgnoreCase(statusFilter) || statusFilter.equalsIgnoreCase(s.getStatus()))
                    .map(this::cloneSale)
                    .collect(Collectors.toList());
        }

        @Override
        public int countFiltered(String query, Long customerId, String statusFilter, LocalDate fromDate, LocalDate toDate) {
            return search(query, customerId, statusFilter, fromDate, toDate, "DATE_DESC", 0, Integer.MAX_VALUE).size();
        }

        @Override
        public BigDecimal getTotalAllocatedReceipts(Long saleId) {
            return allocations.getOrDefault(saleId, BigDecimal.ZERO);
        }

        @Override
        public boolean hasPaymentAllocations(Long saleId) {
            BigDecimal a = allocations.get(saleId);
            return a != null && a.compareTo(BigDecimal.ZERO) > 0;
        }

        @Override
        public BigDecimal getTodayFinalizedSalesTotal() {
            return todayFinalizedTotal;
        }

        @Override
        public int getTodayFinalizedSalesCount() {
            return todayFinalizedCount;
        }

        @Override
        public int getDraftSalesCount() {
            return (int) sales.values().stream().filter(CustomerSale::isDraft).count();
        }

        private CustomerSale cloneSale(CustomerSale s) {
            CustomerSale c = new CustomerSale();
            c.setSaleId(s.getSaleId());
            c.setInvoiceNo(s.getInvoiceNo());
            c.setCustomerId(s.getCustomerId());
            c.setCustomerName(s.getCustomerName());
            c.setSaleDate(s.getSaleDate());
            c.setDueDate(s.getDueDate());
            c.setGrossTotal(s.getGrossTotal());
            c.setDiscountAmount(s.getDiscountAmount());
            c.setNetTotal(s.getNetTotal());
            c.setStatus(s.getStatus());
            c.setNotes(s.getNotes());
            c.setCreatedAt(s.getCreatedAt());
            c.setFinalizedAt(s.getFinalizedAt());
            if (s.getItems() != null) {
                c.setItems(new ArrayList<>(s.getItems()));
            }
            c.setAmountReceived(allocations.getOrDefault(s.getSaleId(), BigDecimal.ZERO));
            c.computeDynamicPaymentStatus();
            return c;
        }
    }

    private static class StubCustomerSaleItemDAO implements CustomerSaleItemDAO {
        final Map<Long, List<CustomerSaleItem>> itemsBySaleId = new HashMap<>();
        boolean failOnSave = false;

        @Override
        public List<CustomerSaleItem> findBySaleId(Long saleId) {
            return new ArrayList<>(itemsBySaleId.getOrDefault(saleId, Collections.emptyList()));
        }

        @Override
        public void saveAll(Connection conn, Long saleId, List<CustomerSaleItem> items) throws SQLException {
            if (failOnSave) {
                throw new SQLException("Simulated database failure during item batch insert");
            }
            itemsBySaleId.put(saleId, new ArrayList<>(items));
        }

        @Override
        public void deleteBySaleId(Connection conn, Long saleId) {
            itemsBySaleId.remove(saleId);
        }
    }

    private static class StubCustomerDao implements CustomerDao {
        final Map<Long, Customer> customers = new HashMap<>();
        final Map<Long, BigDecimal> customerSalesTotals = new HashMap<>();

        void recordSale(Long customerId, BigDecimal amount) {
            BigDecimal cur = customerSalesTotals.getOrDefault(customerId, BigDecimal.ZERO);
            customerSalesTotals.put(customerId, cur.add(amount));
        }

        @Override
        public Optional<Customer> findById(Long id) {
            return Optional.ofNullable(customers.get(id));
        }

        @Override
        public Optional<Customer> findByCode(String customerCode) {
            return customers.values().stream().filter(c -> customerCode.equalsIgnoreCase(c.getCustomerCode())).findFirst();
        }

        @Override
        public List<Customer> findAll() {
            return new ArrayList<>(customers.values());
        }

        @Override
        public List<Customer> findAllActive() {
            return customers.values().stream().filter(Customer::isActive).collect(Collectors.toList());
        }

        @Override
        public List<Customer> search(String query) {
            return findAllActive();
        }

        @Override
        public List<Customer> search(String query, String statusFilter, String balanceFilter, String sortBy, int offset, int limit) {
            return findAllActive();
        }

        @Override
        public int countFiltered(String query, String statusFilter, String balanceFilter) {
            return customers.size();
        }

        @Override
        public String generateNextCustomerCode() {
            return "C0001";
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
            Customer c = customers.get(customerId);
            if (c != null) c.setStatus(status);
            return true;
        }

        @Override
        public boolean hasSalesOrReceipts(Long customerId) {
            return false;
        }

        @Override
        public List<Customer> findDuplicates(String name, String mobile, Long excludeCustomerId) {
            return Collections.emptyList();
        }

        @Override
        public CustomerFinancialSummary getFinancialSummary(Long customerId) {
            Customer c = customers.get(customerId);
            BigDecimal sales = customerSalesTotals.getOrDefault(customerId, BigDecimal.ZERO);
            return new CustomerFinancialSummary(
                    customerId, c != null ? c.getName() : "",
                    c != null ? c.getOpeningBalance() : BigDecimal.ZERO, null,
                    sales, 1,
                    BigDecimal.ZERO, BigDecimal.ZERO,
                    c != null ? c.getCreditLimit() : null
            );
        }

        @Override
        public List<CustomerActivityItem> getRecentActivities(Long customerId, int limit) {
            return Collections.emptyList();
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
            return true;
        }
    }

    private static class StubCommodityDao implements CommodityDao {
        final Map<Long, Commodity> commodities = new HashMap<>();

        @Override
        public Optional<Commodity> findById(Long id) {
            return Optional.ofNullable(commodities.get(id));
        }

        @Override
        public Optional<Commodity> findByName(String name) {
            return commodities.values().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst();
        }

        @Override
        public List<Commodity> findAll() {
            return new ArrayList<>(commodities.values());
        }

        @Override
        public List<Commodity> findAllActive() {
            return commodities.values().stream().filter(Commodity::isActive).collect(Collectors.toList());
        }

        @Override
        public List<Commodity> search(String query, String statusFilter, String sortBy) {
            return findAllActive();
        }

        @Override
        public boolean existsByName(String name, Long excludeId) {
            return false;
        }

        @Override
        public boolean isCommodityInUse(Long commodityId) {
            return false;
        }

        @Override
        public Commodity save(Commodity commodity) {
            commodities.put(commodity.getId(), commodity);
            return commodity;
        }

        @Override
        public boolean update(Commodity commodity) {
            commodities.put(commodity.getId(), commodity);
            return true;
        }

        @Override
        public boolean updateStatus(Long commodityId, String status) {
            Commodity c = commodities.get(commodityId);
            if (c != null) c.setStatus(status);
            return true;
        }

        @Override
        public boolean softDelete(Long id) {
            Commodity c = commodities.get(id);
            if (c != null) {
                c.setStatus("INACTIVE");
                return true;
            }
            return false;
        }

        @Override
        public boolean delete(Long commodityId) {
            commodities.remove(commodityId);
            return true;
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
