package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.CustomerSaleItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Service encapsulating pure mathematical and financial calculations for Customer Sales / Udhari.
 * Strictly uses BigDecimal with RoundingMode.HALF_UP.
 *
 * Rules:
 * - Line Total = (Quantity in KG / 10) * Rate per 10 KG
 * - Gross Total = SUM(Line Totals)
 * - Net Total = Gross Total - Discount
 * - Projected Outstanding = Current Outstanding + New Sale Net Total
 */
public class CustomerSaleCalculationService {

    private static final CustomerSaleCalculationService INSTANCE = new CustomerSaleCalculationService();

    public static CustomerSaleCalculationService getInstance() {
        return INSTANCE;
    }

    /**
     * Calculates line total for a commodity lot.
     * Formula: Line Total = (Quantity in KG / 10) * Rate per 10 KG
     *
     * @param quantityKg  Total lot weight in KG (scale 3).
     * @param ratePer10Kg Auction rate per 10 KG (scale 2).
     * @return Line total in Rupees (scale 2).
     */
    public BigDecimal calculateLineTotal(BigDecimal quantityKg, BigDecimal ratePer10Kg) {
        if (quantityKg == null || ratePer10Kg == null ||
                quantityKg.compareTo(BigDecimal.ZERO) <= 0 ||
                ratePer10Kg.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        return quantityKg.divide(BigDecimal.TEN, 4, RoundingMode.HALF_UP)
                .multiply(ratePer10Kg)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates the gross total from a list of sale items.
     * Formula: Gross Total = SUM(Customer Sale Item Line Totals)
     */
    public BigDecimal calculateGrossTotal(List<CustomerSaleItem> items) {
        if (items == null || items.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal gross = BigDecimal.ZERO;
        for (CustomerSaleItem item : items) {
            if (item != null && item.getLineTotal() != null) {
                gross = gross.add(item.getLineTotal());
            }
        }
        return gross.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates net total after applying discount.
     * Formula: Net Total = Gross Total - Discount
     */
    public BigDecimal calculateNetTotal(BigDecimal grossTotal, BigDecimal discountAmount) {
        BigDecimal gross = (grossTotal != null) ? grossTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = (discountAmount != null) ? discountAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal net = gross.subtract(discount);
        return (net.compareTo(BigDecimal.ZERO) >= 0) ? net.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calculates projected customer outstanding balance if this new sale is finalized.
     * Formula: Projected Outstanding = Current Outstanding + New Sale Net Total
     *
     * Advances are NOT automatically subtracted without explicit receipt allocations.
     */
    public BigDecimal calculateProjectedOutstanding(BigDecimal currentOutstanding, BigDecimal newSaleNetTotal) {
        BigDecimal cur = (currentOutstanding != null) ? currentOutstanding : BigDecimal.ZERO;
        BigDecimal net = (newSaleNetTotal != null) ? newSaleNetTotal : BigDecimal.ZERO;

        return cur.add(net).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Determines whether projected outstanding exceeds the customer's configured credit limit.
     *
     * @param creditLimit          Configured credit ceiling (null = unlimited).
     * @param projectedOutstanding Prospective total outstanding debt.
     * @return true if credit limit is configured and exceeded; false otherwise.
     */
    public boolean isCreditLimitExceeded(BigDecimal creditLimit, BigDecimal projectedOutstanding) {
        if (creditLimit == null || creditLimit.compareTo(BigDecimal.ZERO) < 0) {
            return false; // Unlimited credit
        }
        BigDecimal projected = (projectedOutstanding != null) ? projectedOutstanding : BigDecimal.ZERO;
        return projected.compareTo(creditLimit) > 0;
    }

    /**
     * Calculates remaining available credit headroom or excess deficit.
     * Returns null if no credit limit is configured.
     */
    public BigDecimal calculateRemainingCredit(BigDecimal creditLimit, BigDecimal projectedOutstanding) {
        if (creditLimit == null || creditLimit.compareTo(BigDecimal.ZERO) < 0) {
            return null; // Unlimited credit
        }
        BigDecimal projected = (projectedOutstanding != null) ? projectedOutstanding : BigDecimal.ZERO;
        return creditLimit.subtract(projected).setScale(2, RoundingMode.HALF_UP);
    }
}

