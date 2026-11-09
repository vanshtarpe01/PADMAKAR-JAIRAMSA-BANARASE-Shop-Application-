package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.BillExpense;
import com.bajimandi.pjb.model.BillItem;
import com.bajimandi.pjb.model.FarmerBill;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Service providing accurate financial calculations for Mandi farmer bills (Patti).
 * All financial calculations strictly adhere to:
 * - Scale 2 precision with RoundingMode.HALF_UP for currency amounts
 * - Scale 3 precision with RoundingMode.HALF_UP for weights (KG)
 * - Rate unit: Per 10 KG (Indian Mandi auction standard)
 * - Formula: Line Total = (Net Weight in KG / 10) * Auction Rate per 10 KG
 * - Net Payable = Gross Produce Total - Total Expense Deductions
 */
public class BillCalculationService {

    public static final BigDecimal TEN = new BigDecimal("10");
    public static final int CURRENCY_SCALE = 2;
    public static final int WEIGHT_SCALE = 3;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    /**
     * Calculates the line total for a single commodity row:
     * Line Total = (Net Weight in KG / 10) * Auction Rate per 10 KG.
     *
     * @param netWeightKg  Weight of produce in kilograms.
     * @param ratePer10Kg  Auction rate per 10 kilograms.
     * @return Line total scaled to 2 decimal places with HALF_UP rounding.
     */
    public BigDecimal calculateLineTotal(BigDecimal netWeightKg, BigDecimal ratePer10Kg) {
        if (netWeightKg == null || ratePer10Kg == null ||
                netWeightKg.compareTo(BigDecimal.ZERO) <= 0 || ratePer10Kg.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(CURRENCY_SCALE, ROUNDING_MODE);
        }

        // Divide weight by 10 with intermediate 6-digit precision, then multiply by rate
        BigDecimal unitsOf10Kg = netWeightKg.divide(TEN, 6, ROUNDING_MODE);
        return unitsOf10Kg.multiply(ratePer10Kg).setScale(CURRENCY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates the gross produce total by summing all item line totals.
     *
     * @param items List of commodity items.
     * @return Gross total scaled to 2 decimal places.
     */
    public BigDecimal calculateGrossTotal(List<BillItem> items) {
        if (items == null || items.isEmpty()) {
            return BigDecimal.ZERO.setScale(CURRENCY_SCALE, ROUNDING_MODE);
        }

        BigDecimal gross = BigDecimal.ZERO;
        for (BillItem item : items) {
            if (item != null) {
                BigDecimal lineTotal = item.getLineTotal();
                if (lineTotal == null) {
                    lineTotal = calculateLineTotal(item.getNetWeightKg(), item.getRatePer10kg());
                    item.setLineTotal(lineTotal);
                }
                gross = gross.add(lineTotal);
            }
        }
        return gross.setScale(CURRENCY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates total expenses/deductions by summing all deduction amounts.
     *
     * @param expenses List of expense deduction rows.
     * @return Total expenses scaled to 2 decimal places.
     */
    public BigDecimal calculateExpenseTotal(List<BillExpense> expenses) {
        if (expenses == null || expenses.isEmpty()) {
            return BigDecimal.ZERO.setScale(CURRENCY_SCALE, ROUNDING_MODE);
        }

        BigDecimal total = BigDecimal.ZERO;
        for (BillExpense exp : expenses) {
            if (exp != null && exp.getAmount() != null) {
                total = total.add(exp.getAmount());
            }
        }
        return total.setScale(CURRENCY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates net amount payable to the farmer:
     * Net Payable = Gross Produce Total - Total Expense Deductions.
     *
     * @param grossTotal   Gross auction sales amount.
     * @param expenseTotal Total mandi expenses deducted.
     * @return Net payable amount.
     */
    public BigDecimal calculateNetPayable(BigDecimal grossTotal, BigDecimal expenseTotal) {
        BigDecimal gross = (grossTotal != null) ? grossTotal : BigDecimal.ZERO;
        BigDecimal expenses = (expenseTotal != null) ? expenseTotal : BigDecimal.ZERO;
        return gross.subtract(expenses).setScale(CURRENCY_SCALE, ROUNDING_MODE);
    }

    /**
     * Recalculates all items, expenses, gross total, expense total, and net payable in a bill.
     *
     * @param bill The FarmerBill entity to update.
     */
    public void recalculateBill(FarmerBill bill) {
        if (bill == null) {
            return;
        }

        // 1. Recalculate each item line total
        if (bill.getItems() != null) {
            for (BillItem item : bill.getItems()) {
                if (item != null) {
                    BigDecimal lineTotal = calculateLineTotal(item.getNetWeightKg(), item.getRatePer10kg());
                    item.setLineTotal(lineTotal);
                }
            }
        }

        // 2. Compute Gross Total
        BigDecimal grossTotal = calculateGrossTotal(bill.getItems());
        bill.setGrossTotal(grossTotal);

        // 3. Compute Total Expenses
        BigDecimal expenseTotal = calculateExpenseTotal(bill.getExpenses());
        bill.setExpenseTotal(expenseTotal);

        // 4. Compute Net Payable
        BigDecimal netPayable = calculateNetPayable(grossTotal, expenseTotal);
        bill.setNetPayable(netPayable);
    }
}

