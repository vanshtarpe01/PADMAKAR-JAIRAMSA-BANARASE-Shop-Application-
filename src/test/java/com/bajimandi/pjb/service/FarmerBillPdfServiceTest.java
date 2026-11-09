package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.pdf.FarmerBillPdfService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Farmer Mandi Bill PDF Service Tests")
class FarmerBillPdfServiceTest {

    private final FarmerBillPdfService pdfService = new FarmerBillPdfService();

    @Test
    @DisplayName("Should generate valid non-empty PDF bytes for finalized mandi bill")
    void testGenerateBillPdf() {
        FarmerBill bill = new FarmerBill();
        bill.setId(101L);
        bill.setBillNo("BILL-202611-0001");
        bill.setBillDate(LocalDate.of(2026, 11, 9));
        bill.setFarmerId(1L);
        bill.setFarmerName("Ramesh Tukaram Patil");
        bill.setFarmerVillage("Pachora");
        bill.setFarmerMobile("9876543210");
        bill.setStatus("FINALIZED");

        // Add 2 commodity items
        BillItem item1 = new BillItem(1L, 10, new BigDecimal("500.00"), new BigDecimal("320.00"));
        item1.setCommodityName("Soybean");
        item1.setCommodityLocalName("सोयाबीन");

        BillItem item2 = new BillItem(2L, 5, new BigDecimal("250.00"), new BigDecimal("280.00"));
        item2.setCommodityName("Wheat");
        item2.setCommodityLocalName("गहू");

        List<BillItem> items = new ArrayList<>();
        items.add(item1);
        items.add(item2);
        bill.setItems(items);

        // Add 2 expenses
        BillExpense exp1 = new BillExpense(1L, new BigDecimal("150.00"), "Hamali");
        exp1.setCategoryName("Hamali");
        exp1.setCategoryMarathiName("हमाली");
        BillExpense exp2 = new BillExpense(2L, new BigDecimal("300.00"), "Vehicle Rent");
        exp2.setCategoryName("Vehicle Rent");
        exp2.setCategoryMarathiName("वाहतूक");

        List<BillExpense> expenses = new ArrayList<>();
        expenses.add(exp1);
        expenses.add(exp2);
        bill.setExpenses(expenses);

        // Calculate totals
        new BillCalculationService().recalculateBill(bill);

        ShopSettings settings = new ShopSettings();
        settings.setShopName("Padmakar Jairamsa Banarase");
        settings.setOwnerName("Padmakar Banarase");
        settings.setAddress("Shop No. 12, Krishi Utpanna Bajar Samiti (APMC), Mandi Yard, Pachora");
        settings.setMobile("9822012345");

        byte[] pdfBytes = pdfService.generateBillPdf(bill, settings);

        assertNotNull(pdfBytes, "Generated PDF bytes should not be null");
        assertTrue(pdfBytes.length > 500, "Generated PDF should be reasonably sized, got " + pdfBytes.length + " bytes");

        // Verify PDF Header signature (%PDF-)
        String header = new String(pdfBytes, 0, Math.min(pdfBytes.length, 5));
        assertEquals("%PDF-", header, "Should start with standard PDF magic header");
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException if bill is null")
    void testNullBill() {
        assertThrows(IllegalArgumentException.class, () -> {
            pdfService.generateBillPdf(null, new ShopSettings());
        });
    }
}
