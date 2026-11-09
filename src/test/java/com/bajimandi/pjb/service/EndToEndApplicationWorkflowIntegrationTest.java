package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.util.FinancialCalculator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 15: End-to-End Application Workflow Integration Test")
class EndToEndApplicationWorkflowIntegrationTest {

    @TempDir
    Path tempDir;

    private List<AuditLog> capturedAuditLogs;
    private MockAuditLogDAO auditLogDAO;
    private BackupEncryptionService encryptionService;
    private BackupVerificationService verificationService;

    @BeforeEach
    void setUp() throws Exception {
        capturedAuditLogs = new ArrayList<>();
        auditLogDAO = new MockAuditLogDAO(capturedAuditLogs);

        // Configure in-memory encryption key
        encryptionService = new BackupEncryptionService();
        KeyGenerator keyGen = KeyGenerator.getInstance("AES");
        keyGen.init(256, new SecureRandom());
        SecretKey key = keyGen.generateKey();
        encryptionService.setCustomSecretKey(key);
        BackupEncryptionService.getInstance().setCustomSecretKey(key);

        verificationService = new BackupVerificationService();
        UserSession.getInstance().clearSession();
    }

    @AfterEach
    void tearDown() {
        UserSession.getInstance().clearSession();
    }

    @Test
    @DisplayName("Complete business integration flow: Auth -> Farmer -> Bill -> Payment -> Customer -> Sale -> Udhari -> Backup")
    void testCompleteMandiBusinessWorkflow() throws Exception {
        // =========================================================================
        // 1. AUTHENTICATION WORKFLOW
        // =========================================================================
        UserSession session = UserSession.getInstance();
        session.startSession(1L, "padmakar_banarase");
        assertTrue(session.isAuthenticated());
        assertEquals("padmakar_banarase", session.getUsername());
        auditLogDAO.logEvent(1L, "LOGIN_SUCCESS", "AUTH", "1", "Owner logged in");

        // =========================================================================
        // 2. FARMER MANAGEMENT WORKFLOW
        // =========================================================================
        Farmer farmer = new Farmer();
        farmer.setId(101L);
        farmer.setName("Kashinath Tukaram Patil");
        farmer.setVillage("Malkapur");
        farmer.setMobile("9876543210");
        farmer.setStatus("ACTIVE");
        farmer.setOpeningBalance(new BigDecimal("1200.00")); // Opening payable dalal owes farmer
        auditLogDAO.logEvent(1L, "CREATE_FARMER", "FARMERS", "101", "Created farmer: " + farmer.getName());

        assertEquals("ACTIVE", farmer.getStatus());
        assertEquals(new BigDecimal("1200.00"), farmer.getOpeningBalance());

        // Deactivation and reactivation check
        farmer.setStatus("INACTIVE");
        assertEquals("INACTIVE", farmer.getStatus());
        farmer.setStatus("ACTIVE");
        assertEquals("ACTIVE", farmer.getStatus());

        // =========================================================================
        // 3. COMMODITY & EXPENSE CATEGORY MASTER DATA
        // =========================================================================
        Commodity wheat = new Commodity();
        wheat.setId(1L);
        wheat.setName("Wheat");
        wheat.setMarathiName("गहू");
        wheat.setUnit("KG");
        wheat.setStatus("ACTIVE");
        auditLogDAO.logEvent(1L, "CREATE_COMMODITY", "COMMODITIES", "1", "Created commodity: Wheat");

        Commodity soybean = new Commodity();
        soybean.setId(2L);
        soybean.setName("Soybean");
        soybean.setMarathiName("सोयाबीन");
        soybean.setUnit("KG");
        soybean.setStatus("ACTIVE");

        ExpenseCategory hamali = new ExpenseCategory("Hamali", "हमाली", "Hamali labor charges", "ACTIVE");
        hamali.setId(1L);

        ExpenseCategory mapai = new ExpenseCategory("Mapai", "मापाई", "Weighing charges", "ACTIVE");
        mapai.setId(2L);

        // =========================================================================
        // 4. FARMER BILLING WORKFLOW (PATTI)
        // =========================================================================
        FarmerBill bill = new FarmerBill();
        bill.setBillId(501L);
        bill.setBillNo("BILL-2026-001");
        bill.setFarmerId(farmer.getId());
        bill.setFarmerName(farmer.getName());
        bill.setBillDate(LocalDate.now());
        bill.setStatus("DRAFT");

        // Add Item 1: 50 bags of Wheat, 2500.000 KG at ₹ 280.00 per 10 KG
        BillItem item1 = new BillItem();
        item1.setBillItemId(1L);
        item1.setCommodityId(wheat.getId());
        item1.setCommodityName(wheat.getName());
        item1.setBagCount(50);
        item1.setNetWeightKg(new BigDecimal("2500.000"));
        item1.setRatePer10kg(new BigDecimal("280.00"));
        // Line Total = (2500 / 10) * 280 = 70,000.00
        item1.setLineTotal(FinancialCalculator.calculateProduceLineTotal(item1.getNetWeightKg(), item1.getRatePer10kg()));
        assertEquals(new BigDecimal("70000.00"), item1.getLineTotal());

        // Add Item 2: 30 bags of Soybean, 1500.000 KG at ₹ 450.00 per 10 KG
        BillItem item2 = new BillItem();
        item2.setBillItemId(2L);
        item2.setCommodityId(soybean.getId());
        item2.setCommodityName(soybean.getName());
        item2.setBagCount(30);
        item2.setNetWeightKg(new BigDecimal("1500.000"));
        item2.setRatePer10kg(new BigDecimal("450.00"));
        // Line Total = (1500 / 10) * 450 = 67,500.00
        item2.setLineTotal(FinancialCalculator.calculateProduceLineTotal(item2.getNetWeightKg(), item2.getRatePer10kg()));
        assertEquals(new BigDecimal("67500.00"), item2.getLineTotal());

        bill.setItems(List.of(item1, item2));
        BigDecimal grossTotal = FinancialCalculator.sum(List.of(item1.getLineTotal(), item2.getLineTotal()));
        bill.setGrossTotal(grossTotal);
        assertEquals(new BigDecimal("137500.00"), bill.getGrossTotal());

        // Deductions:
        // Hamali: 80 bags * ₹ 5 = ₹ 400.00
        // Mapai: 80 bags * ₹ 2 = ₹ 160.00
        // Commission (Adhat): 6% of 137,500 = ₹ 8,250.00
        BillExpense exp1 = new BillExpense(hamali.getId(), new BigDecimal("400.00"), "Hamali deduction");
        exp1.setBillExpenseId(1L);
        BillExpense exp2 = new BillExpense(mapai.getId(), new BigDecimal("160.00"), "Mapai deduction");
        exp2.setBillExpenseId(2L);
        BillExpense exp3 = new BillExpense(3L, new BigDecimal("8250.00"), "Commission deduction");
        exp3.setBillExpenseId(3L);
        bill.setExpenses(List.of(exp1, exp2, exp3));

        BigDecimal totalExpenses = FinancialCalculator.sum(List.of(exp1.getAmount(), exp2.getAmount(), exp3.getAmount()));
        bill.setExpenseTotal(totalExpenses);
        assertEquals(new BigDecimal("8810.00"), bill.getExpenseTotal());

        // Net Payable = 137,500 - 8,810 = ₹ 128,690.00
        BigDecimal netPayable = FinancialCalculator.calculateNetPayable(bill.getGrossTotal(), bill.getExpenseTotal());
        bill.setNetPayable(netPayable);
        assertEquals(new BigDecimal("128690.00"), bill.getNetPayable());

        // Finalize Bill (Becomes immutable)
        bill.setStatus("FINALIZED");
        auditLogDAO.logEvent(1L, "FINALIZE_BILL", "BILLS", bill.getBillNo(),
                "Finalized bill for " + farmer.getName() + " with net payable ₹ " + netPayable);
        assertEquals("FINALIZED", bill.getStatus());

        // =========================================================================
        // 5. FARMER PAYMENTS & LEDGER ALLOCATION WORKFLOW
        // =========================================================================
        // Farmer total payable before payment = Opening (1,200) + Bill (128,690) = ₹ 129,890.00
        BigDecimal totalFarmerPayable = farmer.getOpeningBalance().add(bill.getNetPayable());
        assertEquals(new BigDecimal("129890.00"), totalFarmerPayable);

        // Record a Payment of ₹ 100,000.00 via BANK transfer
        FarmerPayment payment = new FarmerPayment();
        payment.setPaymentId(701L);
        payment.setPaymentNumber("PAY-2026-001");
        payment.setFarmerId(farmer.getId());
        payment.setPaymentDate(LocalDate.now());
        payment.setAmount(new BigDecimal("100000.00"));
        payment.setPaymentMode("BANK");
        payment.setReferenceNumber("NEFT-987654321");

        // Allocate ₹ 95,000.00 to Bill-001, leaving ₹ 5,000.00 as unallocated advance
        BigDecimal allocatedAmount = new BigDecimal("95000.00");
        PaymentAllocation alloc = new PaymentAllocation(1L, payment.getPaymentId(), bill.getBillId(), allocatedAmount);
        payment.setAllocations(List.of(alloc));

        // Bill remaining pending = 128,690.00 - 95,000.00 = ₹ 33,690.00
        BigDecimal billRemaining = FinancialCalculator.calculateRemainingBalance(bill.getNetPayable(), allocatedAmount);
        assertEquals(new BigDecimal("33690.00"), billRemaining);

        // Unallocated farmer advance = 100,000.00 - 95,000.00 = ₹ 5,000.00
        BigDecimal unallocatedAdvance = FinancialCalculator.calculateUnallocatedAdvance(payment.getAmount(), allocatedAmount);
        assertEquals(new BigDecimal("5000.00"), unallocatedAdvance);

        // Remaining Farmer Outstanding = 129,890.00 - 95,000.00 = ₹ 34,890.00
        BigDecimal farmerClosingOutstanding = totalFarmerPayable.subtract(allocatedAmount);
        assertEquals(new BigDecimal("34890.00"), farmerClosingOutstanding);

        auditLogDAO.logEvent(1L, "RECORD_PAYMENT", "PAYMENTS", payment.getPaymentNumber(),
                "Disbursed ₹ 100,000 via BANK to farmer Kashinath Patil. Allocated ₹ 95,000 to BILL-001.");

        // =========================================================================
        // 6. CUSTOMER MANAGEMENT WORKFLOW
        // =========================================================================
        Customer customer = new Customer();
        customer.setId(201L);
        customer.setName("Suresh Agro Traders");
        customer.setBusinessName("Suresh Vegetable Trading Co.");
        customer.setMobile("9123456780");
        customer.setVillage("Jalgaon");
        customer.setStatus("ACTIVE");
        customer.setOpeningBalance(new BigDecimal("15000.00")); // Initial opening udhari
        customer.setCreditLimit(new BigDecimal("100000.00"));
        auditLogDAO.logEvent(1L, "CREATE_CUSTOMER", "CUSTOMERS", "201", "Created customer: " + customer.getName());

        assertEquals("ACTIVE", customer.getStatus());
        assertEquals(new BigDecimal("15000.00"), customer.getOpeningBalance());
        assertEquals(new BigDecimal("100000.00"), customer.getCreditLimit());

        // =========================================================================
        // 7. CUSTOMER SALES & UDHARI LEDGER WORKFLOW
        // =========================================================================
        CustomerSale sale = new CustomerSale();
        sale.setSaleId(801L);
        sale.setInvoiceNo("INV-2026-001");
        sale.setCustomerId(customer.getId());
        sale.setCustomerName(customer.getName());
        sale.setSaleDate(LocalDate.now());
        sale.setStatus("DRAFT");

        // Sale item: 1000.000 KG Wheat at ₹ 295.00 per 10 KG = ₹ 29,500.00
        CustomerSaleItem saleItem = new CustomerSaleItem();
        saleItem.setSaleItemId(1L);
        saleItem.setCommodityId(wheat.getId());
        saleItem.setCommodityName(wheat.getName());
        saleItem.setQuantityKg(new BigDecimal("1000.000"));
        saleItem.setRatePer10Kg(new BigDecimal("295.00"));
        saleItem.setLineTotal(FinancialCalculator.calculateProduceLineTotal(saleItem.getQuantityKg(), saleItem.getRatePer10Kg()));
        assertEquals(new BigDecimal("29500.00"), saleItem.getLineTotal());

        sale.setItems(List.of(saleItem));
        sale.setGrossTotal(saleItem.getLineTotal());

        // Discount of ₹ 500.00
        sale.setDiscountAmount(new BigDecimal("500.00"));
        // Net Total = 29,500.00 - 500.00 = ₹ 29,000.00
        sale.setNetTotal(FinancialCalculator.calculateCustomerNetTotal(sale.getGrossTotal(), sale.getDiscountAmount()));
        assertEquals(new BigDecimal("29000.00"), sale.getNetTotal());

        // Finalize sale
        sale.setStatus("FINALIZED");
        auditLogDAO.logEvent(1L, "FINALIZE_SALE", "SALES", sale.getInvoiceNo(),
                "Finalized sale invoice for " + customer.getName() + " with net total ₹ " + sale.getNetTotal());

        // Customer Total Outstanding before receipt = Opening (15,000) + Sale (29,000) = ₹ 44,000.00
        BigDecimal customerTotalOutstanding = customer.getOpeningBalance().add(sale.getNetTotal());
        assertEquals(new BigDecimal("44000.00"), customerTotalOutstanding);

        // Record Internal Customer Payment Receipt of ₹ 25,000.00 via UPI
        CustomerPayment receipt = new CustomerPayment();
        receipt.setPaymentId(901L);
        receipt.setPaymentNumber("REC-2026-001");
        receipt.setCustomerId(customer.getId());
        receipt.setPaymentDate(LocalDate.now());
        receipt.setAmount(new BigDecimal("25000.00"));
        receipt.setPaymentMode("UPI");
        receipt.setReferenceNumber("UPI-123456789");
        receipt.setStatus("ACTIVE");

        // Allocate ₹ 20,000.00 to Invoice INV-2026-001
        BigDecimal custAllocated = new BigDecimal("20000.00");
        CustomerPaymentAllocation custAlloc = new CustomerPaymentAllocation(receipt.getPaymentId(), sale.getSaleId(), custAllocated);
        custAlloc.setAllocationId(1L);
        receipt.setAllocations(List.of(custAlloc));

        // Invoice Remaining = 29,000.00 - 20,000.00 = ₹ 9,000.00 (PARTIALLY_PAID)
        BigDecimal invoicePending = FinancialCalculator.calculateRemainingBalance(sale.getNetTotal(), custAllocated);
        assertEquals(new BigDecimal("9000.00"), invoicePending);

        // Unallocated customer advance = 25,000.00 - 20,000.00 = ₹ 5,000.00
        BigDecimal custAdvance = FinancialCalculator.calculateUnallocatedAdvance(receipt.getAmount(), custAllocated);
        assertEquals(new BigDecimal("5000.00"), custAdvance);

        // Remaining Customer Outstanding = 44,000.00 - 20,000.00 = ₹ 24,000.00
        BigDecimal customerClosingUdhari = customerTotalOutstanding.subtract(custAllocated);
        assertEquals(new BigDecimal("24000.00"), customerClosingUdhari);

        auditLogDAO.logEvent(1L, "RECORD_CUSTOMER_RECEIPT", "RECEIPTS", receipt.getPaymentNumber(),
                "Internal payment recorded ₹ 25,000 from " + customer.getName() + ". Allocated ₹ 20,000 to " + sale.getInvoiceNo());

        // =========================================================================
        // 8. DATABASE BACKUP, ENCRYPTION & INTEGRITY VERIFICATION WORKFLOW
        // =========================================================================
        String simulatedSqlDump = "-- MySQL dump 10.13  Distrib 8.0.36\n" +
                "CREATE TABLE `farmers` (`id` bigint);\n" +
                "CREATE TABLE `bills` (`id` bigint);\n" +
                "CREATE TABLE `commodities` (`id` bigint);\n" +
                "CREATE TABLE `customers` (`id` bigint);\n" +
                "INSERT INTO `farmers` VALUES (101);\n" +
                "INSERT INTO `bills` VALUES (501);\n" +
                "-- Dump completed on " + LocalDateTime.now() + "\n";

        File plaintextDump = tempDir.resolve("simulated_mandi_dump.sql").toFile();
        Files.writeString(plaintextDump.toPath(), simulatedSqlDump, StandardCharsets.UTF_8);

        File encryptedBak = tempDir.resolve("Bajimandi_Backup_2026-11-09_210000.bak").toFile();

        // Encrypt with AES-256-GCM
        String dumpChecksum = encryptionService.encryptFile(plaintextDump, encryptedBak);
        assertNotNull(dumpChecksum);
        assertTrue(encryptedBak.exists());
        assertTrue(encryptedBak.length() > 60);

        // Verify cryptographic and structural integrity
        VerificationResult vResult = verificationService.verify(encryptedBak);
        assertTrue(vResult.isValid(), "Encrypted backup must pass structural verification");
        assertEquals(dumpChecksum, vResult.getChecksumSha256());
        assertTrue(vResult.getDetectedTables() >= 4);

        auditLogDAO.logEvent(1L, "BACKUP_CREATED", "BACKUP", encryptedBak.getName(),
                "Encrypted database backup created and verified successfully.");

        // =========================================================================
        // 9. AUDIT TRAIL VERIFICATION
        // =========================================================================
        assertEquals(9, capturedAuditLogs.size(), "All 9 key financial/administrative operations must be audited");
        for (AuditLog log : capturedAuditLogs) {
            assertEquals(1L, log.getUserId(), "Audit log must attribute authenticated owner user ID");
            assertNotNull(log.getActionType());
            assertNotNull(log.getModuleName());
            assertNotNull(log.getRecordId());
            assertNotNull(log.getDescription());
            assertNotNull(log.getCreatedAt());
            // Security requirement: Ensure passwords or hashes are never logged
            assertFalse(log.getDescription().toLowerCase().contains("password"));
            assertFalse(log.getDescription().toLowerCase().contains("hash"));
        }
    }

    private static class MockAuditLogDAO implements AuditLogDAO {
        private final List<AuditLog> logStorage;

        public MockAuditLogDAO(List<AuditLog> logStorage) {
            this.logStorage = logStorage;
        }

        @Override
        public void log(AuditLog auditLog) {
            if (auditLog != null) {
                logStorage.add(auditLog);
            }
        }

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {
            AuditLog entry = new AuditLog(userId, actionType, moduleName, recordId, description);
            entry.setCreatedAt(LocalDateTime.now());
            log(entry);
        }
    }
}
