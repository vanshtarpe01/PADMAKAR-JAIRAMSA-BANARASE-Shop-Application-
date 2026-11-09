package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.*;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CustomerPaymentService Comprehensive Unit Tests")
class CustomerPaymentServiceTest {

    private StubCustomerPaymentDAO stubPaymentDAO;
    private StubCustomerPaymentAllocationDAO stubAllocationDAO;
    private StubCustomerDao stubCustomerDao;
    private StubCustomerSaleDAO stubCustomerSaleDAO;
    private StubAuditLogDao stubAuditLogDao;
    private CustomerPaymentService paymentService;

    private Customer activeCustomer1;
    private Customer activeCustomer2;
    private Customer inactiveCustomer;

    @BeforeEach
    void setUp() {
        stubPaymentDAO = new StubCustomerPaymentDAO();
        stubAllocationDAO = new StubCustomerPaymentAllocationDAO();
        stubCustomerDao = new StubCustomerDao();
        stubCustomerSaleDAO = new StubCustomerSaleDAO();
        stubAuditLogDao = new StubAuditLogDao();
        this_payments = stubPaymentDAO.payments;

        Connection dummyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("getAutoCommit".equals(method.getName())) return true;
                    if ("isClosed".equals(method.getName())) return false;
                    return null;
                }
        );

        paymentService = new CustomerPaymentService(
                stubPaymentDAO,
                stubAllocationDAO,
                stubCustomerDao,
                stubCustomerSaleDAO,
                stubAuditLogDao,
                () -> dummyConn
        );

        // Prepopulate customers
        activeCustomer1 = new Customer();
        activeCustomer1.setId(101L);
        activeCustomer1.setCustomerCode("CUST-00101");
        activeCustomer1.setName("Sunil Traders");
        activeCustomer1.setBusinessName("Sunil Trading Co.");
        activeCustomer1.setVillage("Malkapur");
        activeCustomer1.setMobile("9876543210");
        activeCustomer1.setStatus("ACTIVE");
        stubCustomerDao.customers.put(101L, activeCustomer1);

        activeCustomer2 = new Customer();
        activeCustomer2.setId(102L);
        activeCustomer2.setCustomerCode("CUST-00102");
        activeCustomer2.setName("Prakash Agrotech");
        activeCustomer2.setBusinessName("Prakash Agrotech");
        activeCustomer2.setVillage("Buldhana");
        activeCustomer2.setMobile("9123456780");
        activeCustomer2.setStatus("ACTIVE");
        stubCustomerDao.customers.put(102L, activeCustomer2);

        inactiveCustomer = new Customer();
        inactiveCustomer.setId(199L);
        inactiveCustomer.setCustomerCode("CUST-00199");
        inactiveCustomer.setName("Inactive Buyer");
        inactiveCustomer.setStatus("INACTIVE");
        stubCustomerDao.customers.put(199L, inactiveCustomer);
    }

    // --- 1. Record Cash Payment ---
    @Test
    @DisplayName("Requirement 1: Record Cash Payment successfully as 100% advance")
    void testRecordCashPaymentAdvance() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("10000.00"));
        payment.setPaymentMode("CASH");
        payment.setNotes("Cash received in shop");

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals("CASH", saved.getPaymentMode());
        assertEquals(new BigDecimal("10000.00"), saved.getAmount());
        assertEquals(new BigDecimal("10000.00"), saved.getUnallocatedAdvance());
        assertEquals(0, saved.getTotalAllocated().compareTo(BigDecimal.ZERO));
        assertTrue(saved.getPaymentNumber().startsWith("CPAY-"));
        assertTrue(stubAuditLogDao.actions.contains("CUSTOMER_PAYMENT_CREATED"));
    }

    // --- 2. Record UPI Payment ---
    @Test
    @DisplayName("Requirement 2: Record UPI Payment with reference number")
    void testRecordUpiPayment() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("15500.00"));
        payment.setPaymentMode("UPI");
        payment.setReferenceNumber("UPI-TXN-998877");
        payment.setNotes("Paid via GPay");

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals("UPI", saved.getPaymentMode());
        assertEquals("UPI-TXN-998877", saved.getReferenceNumber());
        assertEquals(new BigDecimal("15500.00"), saved.getAmount());
    }

    // --- 3. Record Bank Payment ---
    @Test
    @DisplayName("Requirement 3: Record Bank Payment with reference number")
    void testRecordBankPayment() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("50000.00"));
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("NEFT-20261108001");
        payment.setNotes("Bank transfer to dalal account");

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertNotNull(saved.getPaymentId());
        assertEquals("BANK", saved.getPaymentMode());
        assertEquals("NEFT-20261108001", saved.getReferenceNumber());
    }

    // --- 4. Allocate Payment to One Invoice ---
    @Test
    @DisplayName("Requirement 4: Allocate payment to one finalized invoice (partial payment)")
    void testAllocatePaymentToOneInvoicePartial() {
        CustomerSale sale = createSale(1L, 101L, "SINV-202611-0001", new BigDecimal("20000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(1L, sale);

        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("8000.00"));
        payment.setPaymentMode("CASH");

        CustomerPaymentAllocation alloc = new CustomerPaymentAllocation(1L, new BigDecimal("8000.00"));
        payment.setAllocations(List.of(alloc));

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("8000.00"), saved.getTotalAllocated());
        assertEquals(0, saved.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
        assertEquals(1, stubAllocationDAO.allocations.size());
        assertEquals(new BigDecimal("8000.00"), stubAllocationDAO.allocations.get(0).getAllocatedAmount());
        assertTrue(stubAuditLogDao.actions.contains("CUSTOMER_PAYMENT_ALLOCATED"));
    }

    // --- 5. Full Invoice Payment ---
    @Test
    @DisplayName("Requirement 5: Allocate payment for full invoice payment")
    void testAllocatePaymentFullInvoice() {
        CustomerSale sale = createSale(2L, 101L, "SINV-202611-0002", new BigDecimal("12500.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(2L, sale);

        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("12500.00"));
        payment.setPaymentMode("UPI");
        payment.setReferenceNumber("UPI-12345");

        CustomerPaymentAllocation alloc = new CustomerPaymentAllocation(2L, new BigDecimal("12500.00"));
        payment.setAllocations(List.of(alloc));

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("12500.00"), saved.getTotalAllocated());
        assertEquals(0, saved.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
    }

    // --- 6. Allocate Payment across Multiple Invoices ---
    @Test
    @DisplayName("Requirement 6: Allocate one payment across multiple finalized invoices")
    void testAllocatePaymentAcrossMultipleInvoices() {
        CustomerSale sale1 = createSale(10L, 101L, "SINV-202611-0010", new BigDecimal("10000.00"), "FINALIZED");
        CustomerSale sale2 = createSale(11L, 101L, "SINV-202611-0011", new BigDecimal("15000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(10L, sale1);
        stubCustomerSaleDAO.sales.put(11L, sale2);

        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("22000.00"));
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("RTGS-554433");

        CustomerPaymentAllocation alloc1 = new CustomerPaymentAllocation(10L, new BigDecimal("10000.00")); // Full pay
        CustomerPaymentAllocation alloc2 = new CustomerPaymentAllocation(11L, new BigDecimal("12000.00")); // Partial pay
        payment.setAllocations(List.of(alloc1, alloc2));

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("22000.00"), saved.getTotalAllocated());
        assertEquals(0, saved.getUnallocatedAdvance().compareTo(BigDecimal.ZERO));
        assertEquals(2, stubAllocationDAO.allocations.size());
    }

    // --- 7. Multiple Payments against Same Invoice ---
    @Test
    @DisplayName("Requirement 7: Multiple payments against the same invoice")
    void testMultiplePaymentsAgainstSameInvoice() {
        CustomerSale sale = createSale(20L, 101L, "SINV-202611-0020", new BigDecimal("30000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(20L, sale);

        // Payment 1: Pay 12,000
        CustomerPayment pay1 = new CustomerPayment();
        pay1.setCustomerId(101L);
        pay1.setPaymentDate(LocalDate.now().minusDays(2));
        pay1.setAmount(new BigDecimal("12000.00"));
        pay1.setPaymentMode("CASH");
        pay1.setAllocations(List.of(new CustomerPaymentAllocation(20L, new BigDecimal("12000.00"))));
        paymentService.recordPayment(pay1);

        assertEquals(new BigDecimal("12000.00"), stubAllocationDAO.getTotalAllocatedForSale(20L));

        // Payment 2: Pay 10,000
        CustomerPayment pay2 = new CustomerPayment();
        pay2.setCustomerId(101L);
        pay2.setPaymentDate(LocalDate.now().minusDays(1));
        pay2.setAmount(new BigDecimal("10000.00"));
        pay2.setPaymentMode("UPI");
        pay2.setReferenceNumber("UPI-990011");
        pay2.setAllocations(List.of(new CustomerPaymentAllocation(20L, new BigDecimal("10000.00"))));
        paymentService.recordPayment(pay2);

        assertEquals(new BigDecimal("22000.00"), stubAllocationDAO.getTotalAllocatedForSale(20L));

        // Payment 3: Pay remaining 8,000
        CustomerPayment pay3 = new CustomerPayment();
        pay3.setCustomerId(101L);
        pay3.setPaymentDate(LocalDate.now());
        pay3.setAmount(new BigDecimal("8000.00"));
        pay3.setPaymentMode("CASH");
        pay3.setAllocations(List.of(new CustomerPaymentAllocation(20L, new BigDecimal("8000.00"))));
        paymentService.recordPayment(pay3);

        assertEquals(new BigDecimal("30000.00"), stubAllocationDAO.getTotalAllocatedForSale(20L));
    }

    // --- 8. Partial Allocation Leaving Unallocated Customer Advance ---
    @Test
    @DisplayName("Requirement 8: Partial allocation leaves unallocated customer advance")
    void testPartialAllocationLeavesCustomerAdvance() {
        CustomerSale sale = createSale(30L, 101L, "SINV-202611-0030", new BigDecimal("10000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(30L, sale);

        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("25000.00")); // 25,000 paid
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("NEFT-776655");

        CustomerPaymentAllocation alloc = new CustomerPaymentAllocation(30L, new BigDecimal("10000.00")); // 10,000 allocated
        payment.setAllocations(List.of(alloc));

        CustomerPayment saved = paymentService.recordPayment(payment);

        assertEquals(new BigDecimal("10000.00"), saved.getTotalAllocated());
        assertEquals(new BigDecimal("15000.00"), saved.getUnallocatedAdvance()); // 15,000 customer advance!
    }

    // --- 9. Over-Allocation Beyond Invoice Remaining Balance Rejected ---
    @Test
    @DisplayName("Requirement 9: Reject allocation exceeding invoice remaining balance")
    void testRejectOverAllocationBeyondInvoiceRemaining() {
        CustomerSale sale = createSale(40L, 101L, "SINV-202611-0040", new BigDecimal("10000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(40L, sale);

        // Pre-allocate 6000
        CustomerPayment prevPay = new CustomerPayment();
        prevPay.setCustomerId(101L);
        prevPay.setPaymentDate(LocalDate.now().minusDays(1));
        prevPay.setAmount(new BigDecimal("6000.00"));
        prevPay.setPaymentMode("CASH");
        prevPay.setAllocations(List.of(new CustomerPaymentAllocation(40L, new BigDecimal("6000.00"))));
        paymentService.recordPayment(prevPay);

        // Attempt to allocate 5000 when remaining is only 4000
        CustomerPayment newPay = new CustomerPayment();
        newPay.setCustomerId(101L);
        newPay.setPaymentDate(LocalDate.now());
        newPay.setAmount(new BigDecimal("5000.00"));
        newPay.setPaymentMode("CASH");
        newPay.setAllocations(List.of(new CustomerPaymentAllocation(40L, new BigDecimal("5000.00"))));

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(newPay));
        assertTrue(ex.getMessage().contains("exceeds remaining balance"));
    }

    // --- 10. Allocations Exceeding Payment Amount Rejected ---
    @Test
    @DisplayName("Requirement 10: Reject allocations exceeding payment amount")
    void testRejectAllocationsExceedingPaymentAmount() {
        CustomerSale sale1 = createSale(50L, 101L, "SINV-202611-0050", new BigDecimal("10000.00"), "FINALIZED");
        CustomerSale sale2 = createSale(51L, 101L, "SINV-202611-0051", new BigDecimal("10000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(50L, sale1);
        stubCustomerSaleDAO.sales.put(51L, sale2);

        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("8000.00")); // Amount is only 8000
        payment.setPaymentMode("CASH");

        CustomerPaymentAllocation alloc1 = new CustomerPaymentAllocation(50L, new BigDecimal("5000.00"));
        CustomerPaymentAllocation alloc2 = new CustomerPaymentAllocation(51L, new BigDecimal("4000.00")); // Total 9000 > 8000
        payment.setAllocations(List.of(alloc1, alloc2));

        Exception ex = assertThrows(IllegalArgumentException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("exceed"));
    }

    // --- 11. Invoice of Another Customer Rejected ---
    @Test
    @DisplayName("Requirement 11: Reject allocating to an invoice belonging to a different customer")
    void testRejectInvoiceOfDifferentCustomer() {
        // Sale belongs to customer 102
        CustomerSale sale = createSale(60L, 102L, "SINV-202611-0060", new BigDecimal("15000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(60L, sale);

        // Payment is for customer 101
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new CustomerPaymentAllocation(60L, new BigDecimal("5000.00"))));

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("does not belong to customer"));
    }

    // --- 12. Non-FINALIZED Invoice Rejected ---
    @Test
    @DisplayName("Requirement 12: Reject allocating to a non-FINALIZED invoice")
    void testRejectNonFinalizedInvoice() {
        CustomerSale draftSale = createSale(70L, 101L, "SINV-202611-0070", new BigDecimal("15000.00"), "DRAFT");
        stubCustomerSaleDAO.sales.put(70L, draftSale);

        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new CustomerPaymentAllocation(70L, new BigDecimal("5000.00"))));

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("DRAFT"));
    }

    // --- 13. Inactive Customer Rejected ---
    @Test
    @DisplayName("Requirement 13: Reject recording payment for inactive customer")
    void testRejectPaymentForInactiveCustomer() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(199L); // Inactive customer
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        Exception ex = assertThrows(IllegalStateException.class, () -> paymentService.recordPayment(payment));
        assertTrue(ex.getMessage().contains("inactive"));
    }

    // --- 14. Payment Reversal Workflow ---
    @Test
    @DisplayName("Requirement 14: Payment reversal restores pending balance and marks REVERSED")
    void testPaymentReversalWorkflow() {
        CustomerSale sale = createSale(80L, 101L, "SINV-202611-0080", new BigDecimal("20000.00"), "FINALIZED");
        stubCustomerSaleDAO.sales.put(80L, sale);

        // Record payment of 15,000 allocated to sale
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("15000.00"));
        payment.setPaymentMode("CASH");
        payment.setAllocations(List.of(new CustomerPaymentAllocation(80L, new BigDecimal("15000.00"))));

        CustomerPayment saved = paymentService.recordPayment(payment);
        Long paymentId = saved.getPaymentId();

        // Check before reversal: allocated = 15000
        assertEquals(new BigDecimal("15000.00"), stubAllocationDAO.getTotalAllocatedForSale(80L));

        // Perform reversal
        boolean reversed = paymentService.reversePayment(paymentId, 1L, "Cheque bounced / Incorrect entry");
        assertTrue(reversed);

        // After reversal:
        CustomerPayment updatedPayment = stubPaymentDAO.payments.get(paymentId);
        assertTrue(updatedPayment.isReversed());
        assertEquals("Cheque bounced / Incorrect entry", updatedPayment.getReversalReason());
        assertEquals(1L, updatedPayment.getReversedBy());
        assertNotNull(updatedPayment.getReversedAt());

        // Pending invoice balance is restored: active allocations are now 0!
        assertEquals(0, stubAllocationDAO.getTotalAllocatedForSale(80L).compareTo(BigDecimal.ZERO));
        assertTrue(stubAuditLogDao.actions.contains("CUSTOMER_PAYMENT_REVERSED"));
    }

    // --- 15. Reversing Already Reversed Payment Rejected ---
    @Test
    @DisplayName("Requirement 15: Reject reversing an already reversed payment")
    void testRejectReversingAlreadyReversedPayment() {
        CustomerPayment payment = new CustomerPayment();
        payment.setCustomerId(101L);
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("5000.00"));
        payment.setPaymentMode("CASH");

        CustomerPayment saved = paymentService.recordPayment(payment);
        Long paymentId = saved.getPaymentId();

        // First reversal passes
        assertTrue(paymentService.reversePayment(paymentId, 1L, "Payment cancelled by dalal"));

        // Second reversal throws IllegalStateException
        Exception ex = assertThrows(IllegalStateException.class, () ->
                paymentService.reversePayment(paymentId, 1L, "Trying to reverse again"));
        assertTrue(ex.getMessage().contains("already reversed"));
    }

    // --- Helper Methods ---
    private CustomerSale createSale(Long saleId, Long customerId, String invoiceNo, BigDecimal netTotal, String status) {
        CustomerSale sale = new CustomerSale();
        sale.setSaleId(saleId);
        sale.setCustomerId(customerId);
        sale.setInvoiceNo(invoiceNo);
        sale.setSaleDate(LocalDate.now());
        sale.setNetTotal(netTotal);
        sale.setStatus(status);
        return sale;
    }

    // --- Stubs ---

    static class StubCustomerPaymentDAO implements CustomerPaymentDAO {
        final Map<Long, CustomerPayment> payments = new HashMap<>();
        long nextId = 1L;

        @Override
        public CustomerPayment save(Connection conn, CustomerPayment payment) {
            payment.setPaymentId(nextId);
            payment.setPaymentNumber(String.format("CPAY-202611-%04d", nextId));
            payments.put(nextId, payment);
            nextId++;
            return payment;
        }

        @Override
        public Optional<CustomerPayment> findById(Long paymentId) {
            return Optional.ofNullable(payments.get(paymentId));
        }

        @Override
        public Optional<CustomerPayment> findByPaymentNumber(String paymentNumber) {
            return payments.values().stream().filter(p -> Objects.equals(p.getPaymentNumber(), paymentNumber)).findFirst();
        }

        @Override
        public List<CustomerPayment> search(String query, Long customerId, String paymentMode, String status, LocalDate fromDate, LocalDate toDate, String sortBy) {
            return new ArrayList<>(payments.values());
        }

        @Override
        public boolean reversePayment(Connection conn, Long paymentId, Long userId, String reason) {
            CustomerPayment payment = payments.get(paymentId);
            if (payment == null || payment.isReversed()) return false;
            payment.setStatus("REVERSED");
            payment.setReversedAt(LocalDateTime.now());
            payment.setReversalReason(reason);
            payment.setReversedBy(userId);
            return true;
        }

        @Override
        public String generateNextPaymentNumber(Connection conn, String prefix, YearMonth yearMonth) {
            return String.format("%s-%d%02d-%04d", prefix, yearMonth.getYear(), yearMonth.getMonthValue(), nextId);
        }

        @Override
        public BigDecimal getTotalPaymentsAmount() {
            return payments.values().stream()
                    .filter(CustomerPayment::isActive)
                    .map(CustomerPayment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Override
        public BigDecimal getTodayPaymentsAmount() {
            return getTotalPaymentsAmount();
        }

        @Override
        public BigDecimal getPeriodPaymentsAmount(LocalDate fromDate, LocalDate toDate) {
            return getTotalPaymentsAmount();
        }

        @Override
        public BigDecimal getTotalActivePaymentsForCustomer(Long customerId) {
            return payments.values().stream()
                    .filter(CustomerPayment::isActive)
                    .filter(p -> Objects.equals(p.getCustomerId(), customerId))
                    .map(CustomerPayment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Override
        public List<CustomerPayment> getRecentPayments(int limit) {
            return new ArrayList<>(payments.values());
        }

        @Override
        public boolean hasPaymentsForCustomer(Long customerId) {
            return payments.values().stream().anyMatch(p -> Objects.equals(p.getCustomerId(), customerId));
        }
    }

    static class StubCustomerPaymentAllocationDAO implements CustomerPaymentAllocationDAO {
        final List<CustomerPaymentAllocation> allocations = new ArrayList<>();
        long nextAllocId = 1L;

        @Override
        public void saveAll(Connection conn, Long paymentId, List<CustomerPaymentAllocation> list) {
            for (CustomerPaymentAllocation alloc : list) {
                alloc.setAllocationId(nextAllocId++);
                alloc.setPaymentId(paymentId);
                allocations.add(alloc);
            }
        }

        @Override
        public List<CustomerPaymentAllocation> findByPaymentId(Long paymentId) {
            return allocations.stream().filter(a -> Objects.equals(a.getPaymentId(), paymentId)).toList();
        }

        @Override
        public List<CustomerPaymentAllocation> findBySaleId(Long saleId) {
            return allocations.stream().filter(a -> Objects.equals(a.getSaleId(), saleId)).toList();
        }

        @Override
        public BigDecimal getTotalAllocatedForSale(Connection conn, Long saleId) {
            return getTotalAllocatedForSale(saleId);
        }

        @Override
        public BigDecimal getTotalAllocatedForSale(Long saleId) {
            return allocations.stream()
                    .filter(a -> Objects.equals(a.getSaleId(), saleId))
                    .filter(a -> {
                        // Check if payment is active
                        CustomerPayment p = (this_payments != null) ? this_payments.get(a.getPaymentId()) : null;
                        return p == null || p.isActive();
                    })
                    .map(CustomerPaymentAllocation::getAllocatedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        @Override
        public List<EligibleSaleInvoiceItem> getEligibleInvoicesForCustomer(Long customerId) {
            return List.of();
        }

        @Override
        public BigDecimal getTotalAllocatedForCustomer(Long customerId) {
            return allocations.stream()
                    .filter(a -> {
                        CustomerPayment p = (this_payments != null) ? this_payments.get(a.getPaymentId()) : null;
                        return p != null && p.isActive() && Objects.equals(p.getCustomerId(), customerId);
                    })
                    .map(CustomerPaymentAllocation::getAllocatedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    // Static link for stub allocation dao to query payments status
    static Map<Long, CustomerPayment> this_payments;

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

    static class StubCustomerSaleDAO implements CustomerSaleDAO {
        final Map<Long, CustomerSale> sales = new HashMap<>();

        @Override
        public Optional<CustomerSale> findById(Long saleId) {
            return Optional.ofNullable(sales.get(saleId));
        }

        @Override
        public Optional<CustomerSale> findByIdForUpdate(Connection conn, Long saleId) {
            return Optional.ofNullable(sales.get(saleId));
        }

        @Override
        public Optional<CustomerSale> findByInvoiceNo(String invoiceNo) {
            return sales.values().stream().filter(s -> Objects.equals(s.getInvoiceNo(), invoiceNo)).findFirst();
        }

        @Override
        public String generateNextInvoiceNo(Connection conn) {
            return "SINV-0001";
        }

        @Override
        public CustomerSale save(Connection conn, CustomerSale sale) {
            sales.put(sale.getSaleId(), sale);
            return sale;
        }

        @Override
        public boolean update(Connection conn, CustomerSale sale) {
            sales.put(sale.getSaleId(), sale);
            return true;
        }

        @Override
        public boolean updateStatus(Connection conn, Long saleId, String status, LocalDateTime finalizedAt) {
            CustomerSale sale = sales.get(saleId);
            if (sale != null) {
                sale.setStatus(status);
                return true;
            }
            return false;
        }

        @Override
        public boolean updateNotes(Connection conn, Long saleId, String notes) {
            return true;
        }

        @Override
        public boolean deleteDraft(Connection conn, Long saleId) {
            return false;
        }

        @Override
        public List<CustomerSale> search(String query, Long customerId, String statusFilter, LocalDate fromDate, LocalDate toDate, String sortBy, int offset, int limit) {
            return new ArrayList<>(sales.values());
        }

        @Override
        public int countFiltered(String query, Long customerId, String statusFilter, LocalDate fromDate, LocalDate toDate) {
            return sales.size();
        }

        @Override
        public BigDecimal getTotalAllocatedReceipts(Long saleId) {
            return BigDecimal.ZERO;
        }

        @Override
        public boolean hasPaymentAllocations(Long saleId) {
            return false;
        }

        @Override
        public BigDecimal getTodayFinalizedSalesTotal() {
            return BigDecimal.ZERO;
        }

        @Override
        public int getTodayFinalizedSalesCount() {
            return 0;
        }

        @Override
        public int getDraftSalesCount() {
            return 0;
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

