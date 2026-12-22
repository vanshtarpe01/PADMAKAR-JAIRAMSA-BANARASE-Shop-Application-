package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.BillExpense;
import com.bajimandi.pjb.model.BillItem;
import com.bajimandi.pjb.model.FarmerBill;
import com.bajimandi.pjb.model.RateUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BillValidator Unit Tests")
class BillValidatorTest {

    @Test
    @DisplayName("validateDraft fails on null bill")
    void testValidateDraftNull() {
        ValidationResult res = BillValidator.validateDraft(null);
        assertFalse(res.isValid());
        assertTrue(res.hasErrors());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("null"));
    }

    @Test
    @DisplayName("validateDraft fails on missing farmer ID")
    void testValidateDraftMissingFarmer() {
        FarmerBill bill = new FarmerBill();
        bill.setBillDate(LocalDate.now());

        ValidationResult res = BillValidator.validateDraft(bill);
        assertFalse(res.isValid());
        assertTrue(res.hasErrors());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("farmer"));
    }

    @Test
    @DisplayName("validateDraft fails on future date > 365 days")
    void testValidateDraftInvalidDate() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(1L);
        bill.setBillDate(LocalDate.now().plusDays(400));

        ValidationResult res = BillValidator.validateDraft(bill);
        assertFalse(res.isValid());
        assertTrue(res.hasErrors());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("date"));
    }

    @Test
    @DisplayName("validateDraft passes with minimal draft details")
    void testValidateDraftValid() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        ValidationResult res = BillValidator.validateDraft(bill);
        assertTrue(res.isValid());
    }

    @Test
    @DisplayName("validateDraft fails when deductions exceed gross produce value")
    void testValidateDraftExpensesExceedGross() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());
        bill.setItems(List.of(new BillItem(1L, 10, new BigDecimal("10.000"), new BigDecimal("40.00"))));
        bill.setExpenses(List.of(
                new BillExpense(1L, new BigDecimal("20.00"), "Hamali"),
                new BillExpense(2L, new BigDecimal("25.00"), "Rent")
        ));

        ValidationResult res = BillValidator.validateDraft(bill);
        assertFalse(res.isValid());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("negative"));
    }

    @Test
    @DisplayName("validateForFinalization fails when bill has no commodity items")
    void testFinalizeMissingItems() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        ValidationResult res = BillValidator.validateForFinalization(bill);
        assertFalse(res.isValid());
        assertTrue(res.hasErrors());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("commodity"));
    }

    @Test
    @DisplayName("validateForFinalization fails when item weight is non-positive")
    void testFinalizeZeroWeight() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        BillItem item = new BillItem(1L, 5, BigDecimal.ZERO, new BigDecimal("450.00"));
        bill.setItems(List.of(item));

        ValidationResult res = BillValidator.validateForFinalization(bill);
        assertFalse(res.isValid());
        assertTrue(res.hasErrors());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("weight"));
    }

    @Test
    @DisplayName("validateForFinalization fails when expenses exceed gross produce value")
    void testFinalizeExpensesExceedGross() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        // Produce: 100 KG @ 100/10KG = 1000.00
        BillItem item = new BillItem(1L, 2, new BigDecimal("100.000"), new BigDecimal("100.00"));
        bill.setItems(List.of(item));

        // Expense: 1500.00 > 1000.00
        BillExpense exp = new BillExpense(1L, new BigDecimal("1500.00"), "Transport");
        bill.setExpenses(List.of(exp));

        ValidationResult res = BillValidator.validateForFinalization(bill);
        assertFalse(res.isValid());
        assertTrue(res.hasErrors());
        assertTrue(res.getAllErrorsJoined().toLowerCase().contains("expense"));
    }

    @Test
    @DisplayName("validateForFinalization passes on valid produce entries and reasonable expenses")
    void testFinalizeValid() {
        FarmerBill bill = new FarmerBill();
        bill.setFarmerId(10L);
        bill.setBillDate(LocalDate.now());

        BillItem item = new BillItem(1L, 10, new BigDecimal("500.000"), new BigDecimal("450.00"));
        bill.setItems(List.of(item));

        BillExpense exp = new BillExpense(1L, new BigDecimal("250.00"), "Hamali");
        bill.setExpenses(List.of(exp));

        ValidationResult res = BillValidator.validateForFinalization(bill);
        assertTrue(res.isValid());
    }

    @Test
    @DisplayName("validateForFinalization allows Per Bag items with bagCount > 0 and rejects bagCount == 0")
    void testPerBagValidationRules() {
        FarmerBill validCrateBill = new FarmerBill();
        validCrateBill.setFarmerId(10L);
        validCrateBill.setBillDate(LocalDate.now());
        BillItem crateItem = new BillItem();
        crateItem.setCommodityId(1L);
        crateItem.setRateUnit(RateUnit.PER_BAG);
        crateItem.setBagCount(10);
        crateItem.setNetWeightKg(BigDecimal.ZERO);
        crateItem.setRatePer10kg(new BigDecimal("150.00"));
        validCrateBill.setItems(List.of(crateItem));

        assertTrue(BillValidator.validateForFinalization(validCrateBill).isValid());

        crateItem.setBagCount(0);
        ValidationResult zeroBagsResult = BillValidator.validateForFinalization(validCrateBill);
        assertFalse(zeroBagsResult.isValid());
        assertTrue(zeroBagsResult.getAllErrorsJoined().toLowerCase().contains("bags"));
    }
}
