package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.BillExpense;
import com.bajimandi.pjb.model.BillItem;
import com.bajimandi.pjb.model.FarmerBill;
import com.bajimandi.pjb.model.RateUnit;
import com.bajimandi.pjb.util.FinancialCalculator;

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
        return calculateLineTotal(0, netWeightKg, ratePer10Kg, RateUnit.PER_10_KG);
    }

    public BigDecimal calculateLineTotal(int bagCount, BigDecimal netWeightKg, BigDecimal rate, RateUnit rateUnit) {
        if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(CURRENCY_SCALE, ROUNDING_MODE);
        }
        return FinancialCalculator.calculateProduceLineTotal(bagCount, netWeightKg, rate, rateUnit);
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
                    lineTotal = calculateLineTotal(item.getBagCount(), item.getNetWeightKg(),
                            item.getRatePer10kg(), item.getRateUnitEnum());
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
     * Calculates the Dalal commission amount based on gross produce sales and commission percentage:
     * Commission Amount = Gross Commodity Sales Total * Commission Percentage / 100.
     *
     * @param grossTotal           Total gross auction sales amount.
     * @param commissionPercentage Commission percentage rate (e.g. 2.0 for 2%).
     * @return Commission amount scaled to 2 decimal places with HALF_UP rounding.
     */
    public BigDecimal calculateCommission(BigDecimal grossTotal, BigDecimal commissionPercentage) {
        if (grossTotal == null || commissionPercentage == null ||
                grossTotal.compareTo(BigDecimal.ZERO) <= 0 || commissionPercentage.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(CURRENCY_SCALE, ROUNDING_MODE);
        }
        return grossTotal.multiply(commissionPercentage)
                .divide(new BigDecimal("100"), CURRENCY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates the total expenses including other expenses (Hamali, Mapai, Freight, etc.)
     * and the Dalal commission amount.
     *
     * @param otherExpenses    Sum of general deduction rows.
     * @param commissionAmount Commission calculated from gross produce sales.
     * @return Total deductions amount.
     */
    public BigDecimal calculateTotalExpenses(BigDecimal otherExpenses, BigDecimal commissionAmount) {
        BigDecimal other = (otherExpenses != null) ? otherExpenses : BigDecimal.ZERO;
        BigDecimal comm = (commissionAmount != null) ? commissionAmount : BigDecimal.ZERO;
        return other.add(comm).setScale(CURRENCY_SCALE, ROUNDING_MODE);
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
     * Recalculates all items, commission, expenses, gross total, expense total, and net payable in a bill.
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
                    BigDecimal lineTotal = calculateLineTotal(
                            item.getBagCount(),
                            item.getNetWeightKg(),
                            item.getRatePer10kg(),
                            item.getRateUnitEnum()
                    );
                    item.setLineTotal(lineTotal);
                }
            }
        }

        // 2. Compute Gross Total
        BigDecimal grossTotal = calculateGrossTotal(bill.getItems());
        bill.setGrossTotal(grossTotal);

        // 3. Compute Commission Amount based on Gross Produce Sales
        BigDecimal commissionPct = (bill.getCommissionPercentage() != null)
                ? bill.getCommissionPercentage() : BigDecimal.ZERO;
        BigDecimal commissionAmt = calculateCommission(grossTotal, commissionPct);
        bill.setCommissionAmount(commissionAmt);

        // 4. Compute Other Expenses Total
        BigDecimal otherExpenses = calculateExpenseTotal(bill.getExpenses());

        // 5. Total Expenses = Other Expenses + Commission
        BigDecimal totalExpenses = calculateTotalExpenses(otherExpenses, commissionAmt);
        bill.setExpenseTotal(totalExpenses);

        // 6. Compute Net Payable = Gross Total - Total Expenses
        BigDecimal netPayable = calculateNetPayable(grossTotal, totalExpenses);
        bill.setNetPayable(netPayable);
    }
}

