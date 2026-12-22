package com.bajimandi.pjb.util;

import com.bajimandi.pjb.model.RateUnit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * Standard financial and mandi calculation utility.
 * Enforces strict rounding and decimal precision:
 * - Currency: Scale 2, RoundingMode.HALF_UP
 * - Weights / Quantities: Scale 3, RoundingMode.HALF_UP
 * - Mandi rate base: Per 10 Kg (Standard Indian Mandi unit)
 */
public final class FinancialCalculator {

    public static final BigDecimal TEN = new BigDecimal("10");
    public static final int MONEY_SCALE = 2;
    public static final int WEIGHT_SCALE = 3;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private FinancialCalculator() {
        // Prevent instantiation
    }

    /**
     * Calculates the line total for a produce item using the default Per 10 KG convention:
     * line_total = (net_weight_kg / 10) * rate_per_10kg
     *
     * @param netWeightKg  Produce net weight in kilograms.
     * @param ratePer10Kg  Auction/sale rate per 10 kilograms.
     * @return Formatted line total in INR (Scale 2).
     */
    public static BigDecimal calculateProduceLineTotal(BigDecimal netWeightKg, BigDecimal ratePer10Kg) {
        return calculateProduceLineTotal(0, netWeightKg, ratePer10Kg, RateUnit.PER_10_KG);
    }

    /**
     * Calculates the line total for a produce item according to its pricing basis:
     * - PER_10_KG: (netWeightKg / 10) * rate
     * - PER_BAG:   bagCount * rate
     * - PER_KG:    netWeightKg * rate
     */
    public static BigDecimal calculateProduceLineTotal(int bagCount, BigDecimal netWeightKg,
                                                       BigDecimal rate, RateUnit rateUnit) {
        if (rate == null || rate.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING_MODE);
        }
        RateUnit effectiveUnit = (rateUnit != null) ? rateUnit : RateUnit.PER_10_KG;

        if (effectiveUnit == RateUnit.PER_BAG) {
            if (bagCount <= 0) {
                return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING_MODE);
            }
            return BigDecimal.valueOf(bagCount).multiply(rate).setScale(MONEY_SCALE, ROUNDING_MODE);
        }

        if (netWeightKg == null || netWeightKg.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING_MODE);
        }

        if (effectiveUnit == RateUnit.PER_KG) {
            return netWeightKg.multiply(rate).setScale(MONEY_SCALE, ROUNDING_MODE);
        }

        // Default PER_10_KG: (weight / 10) * rate
        BigDecimal tenKgUnits = netWeightKg.divide(TEN, 6, ROUNDING_MODE);
        return tenKgUnits.multiply(rate).setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    /**
     * Computes the sum of a collection of monetary amounts.
     */
    public static BigDecimal sum(Collection<BigDecimal> amounts) {
        if (amounts == null || amounts.isEmpty()) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING_MODE);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal amt : amounts) {
            if (amt != null) {
                total = total.add(amt);
            }
        }
        return total.setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates Dalal commission based on gross commodity produce sales:
     * commission = (gross_total * commission_percentage) / 100
     */
    public static BigDecimal calculateCommission(BigDecimal grossTotal, BigDecimal commissionPercentage) {
        if (grossTotal == null || commissionPercentage == null ||
                grossTotal.compareTo(BigDecimal.ZERO) <= 0 || commissionPercentage.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, ROUNDING_MODE);
        }
        return grossTotal.multiply(commissionPercentage)
                .divide(new BigDecimal("100"), MONEY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates net payable to farmer:
     * net_payable = gross_total - expense_total
     */
    public static BigDecimal calculateNetPayable(BigDecimal grossTotal, BigDecimal expenseTotal) {
        BigDecimal gross = (grossTotal != null) ? grossTotal : BigDecimal.ZERO;
        BigDecimal expenses = (expenseTotal != null) ? expenseTotal : BigDecimal.ZERO;
        BigDecimal net = gross.subtract(expenses);
        return net.max(BigDecimal.ZERO).setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates customer net sales invoice total:
     * net_total = gross_total - discount_amount
     */
    public static BigDecimal calculateCustomerNetTotal(BigDecimal grossTotal, BigDecimal discountAmount) {
        BigDecimal gross = (grossTotal != null) ? grossTotal : BigDecimal.ZERO;
        BigDecimal discount = (discountAmount != null) ? discountAmount : BigDecimal.ZERO;
        BigDecimal net = gross.subtract(discount);
        return net.max(BigDecimal.ZERO).setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates unallocated advance amount:
     * unallocated = total_received_or_paid - sum(allocations)
     */
    public static BigDecimal calculateUnallocatedAdvance(BigDecimal totalAmount, BigDecimal totalAllocated) {
        BigDecimal total = (totalAmount != null) ? totalAmount : BigDecimal.ZERO;
        BigDecimal allocated = (totalAllocated != null) ? totalAllocated : BigDecimal.ZERO;
        BigDecimal unallocated = total.subtract(allocated);
        return unallocated.max(BigDecimal.ZERO).setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    /**
     * Calculates remaining unpaid balance for a bill or invoice:
     * remaining = net_total - sum(allocations)
     */
    public static BigDecimal calculateRemainingBalance(BigDecimal netTotal, BigDecimal totalAllocated) {
        BigDecimal net = (netTotal != null) ? netTotal : BigDecimal.ZERO;
        BigDecimal allocated = (totalAllocated != null) ? totalAllocated : BigDecimal.ZERO;
        BigDecimal remaining = net.subtract(allocated);
        return remaining.max(BigDecimal.ZERO).setScale(MONEY_SCALE, ROUNDING_MODE);
    }
}

