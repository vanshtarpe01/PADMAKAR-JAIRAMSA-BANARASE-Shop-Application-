package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.pdf.FarmerBillPdfService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Farmer Mandi Bill Authentic Marathi PDF Generation Tests")
class FarmerBillPdfMarathiTest {

    private final FarmerBillPdfService pdfService = new FarmerBillPdfService();

    @Test
    @DisplayName("Should generate authentic Mandi Bill PDF with Marathi font, variety details, and commission")
    void testGenerateAuthenticMandiBillPdf() {
        FarmerBill bill = new FarmerBill();
        bill.setId(201L);
        bill.setBillNo("1179");
        bill.setBillDate(LocalDate.of(2026, 2, 6));
        bill.setFarmerId(15L);
        bill.setFarmerName("वामनराव ठाकरे");
        bill.setFarmerVillage("अमरावती");
        bill.setFarmerMobile("9850617347");
        bill.setStatus("FINALIZED");
        bill.setCommissionPercentage(new BigDecimal("2.00")); // 2%

        // Commodity Items with Varieties
        List<BillItem> items = new ArrayList<>();

        // Brinjal - Gavrani (2 bags, 20 kg @ 240/10kg)
        BillItem item1 = new BillItem(1L, 2, new BigDecimal("20.00"), new BigDecimal("240.00"));
        item1.setCommodityName("Brinjal");
        item1.setCommodityLocalName("वांगे");
        item1.setCategoryId(1L);
        item1.setCategoryName("Gavrani");
        item1.setCategoryMarathiName("गावराणी");
        items.add(item1);

        // Tomato - Hybrid (20 crates, 400 kg @ 200/10kg)
        BillItem item2 = new BillItem(2L, 20, new BigDecimal("400.00"), new BigDecimal("200.00"));
        item2.setCommodityName("Tomato");
        item2.setCommodityLocalName("टोमॅटो");
        item2.setCategoryId(6L);
        item2.setCategoryName("Hybrid");
        item2.setCategoryMarathiName("हायब्रीड");
        items.add(item2);

        bill.setItems(items);

        // Expenses matching authentic bill: Hamali & Transport
        List<BillExpense> expenses = new ArrayList<>();
        BillExpense exp1 = new BillExpense(1L, new BigDecimal("80.00"), "Hamali charges");
        exp1.setCategoryName("Hamali");
        exp1.setCategoryMarathiName("हमाली");
        expenses.add(exp1);

        BillExpense exp2 = new BillExpense(2L, new BigDecimal("350.00"), "Vehicle transport freight");
        exp2.setCategoryName("Vehicle Rent");
        exp2.setCategoryMarathiName("मो. भाडे");
        expenses.add(exp2);

        bill.setExpenses(expenses);

        // Recalculate bill
        new BillCalculationService().recalculateBill(bill);

        ShopSettings settings = new ShopSettings();
        settings.setShopName("Padmakar Jairamsa Banarase");
        settings.setOwnerName("पद्माकर जयरामसा बनारसे");
        settings.setAddress("दुकान नं. ३७, कृषी उत्पन्न बाजार समिती, अमरावती");
        settings.setMobile("9850617347");

        byte[] pdfBytes = pdfService.generateBillPdf(bill, settings);

        assertNotNull(pdfBytes, "PDF byte array should not be null");
        assertTrue(pdfBytes.length > 5000, "PDF should be substantial in size with embedded Noto Sans & Devanagari fonts");

        // Verify PDF Magic Header (%PDF-)
        String magicHeader = new String(pdfBytes, 0, 5);
        assertEquals("%PDF-", magicHeader);

        // Verify bilingual display helpers used on the PDF
        assertEquals("Brinjal (वांगे)", item1.getDisplayName());
        assertEquals("Gavrani (गावराणी)", item1.getCategoryDisplayName());

        // Export test file to verify file output
        File tempPdf = new File(System.getProperty("java.io.tmpdir"), "test_mandi_bill_1179.pdf");
        pdfService.exportBillPdfToFile(bill, settings, tempPdf);
        assertTrue(tempPdf.exists(), "Exported PDF file must exist");
        assertTrue(tempPdf.length() > 1000, "Exported PDF file must be non-empty");
        tempPdf.deleteOnExit();
    }
}

