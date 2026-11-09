package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Domain entity representing an expense or deduction applied on a farmer mandi bill
 * (e.g., Hamali, Vehicle Rent, Mapai, Vehicle Slip, Adhat Charges, Other Expenses).
 */
public class BillExpense {

    private Long billExpenseId;
    private Long billId;
    private Long expenseCategoryId;
    private BigDecimal amount = BigDecimal.ZERO;
    private String description;

    // Presentation / Denormalized fields
    private String categoryName;
    private String categoryMarathiName;

    public BillExpense() {
    }

    public BillExpense(Long expenseCategoryId, BigDecimal amount, String description) {
        this.expenseCategoryId = expenseCategoryId;
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.description = description;
    }

    public Long getBillExpenseId() {
        return billExpenseId;
    }

    public void setBillExpenseId(Long billExpenseId) {
        this.billExpenseId = billExpenseId;
    }

    public Long getId() {
        return billExpenseId;
    }

    public void setId(Long id) {
        this.billExpenseId = id;
    }

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public Long getExpenseCategoryId() {
        return expenseCategoryId;
    }

    public void setExpenseCategoryId(Long expenseCategoryId) {
        this.expenseCategoryId = expenseCategoryId;
    }

    public BigDecimal getAmount() {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategoryName() {
        return categoryName != null ? categoryName : "";
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCategoryMarathiName() {
        return categoryMarathiName;
    }

    public void setCategoryMarathiName(String categoryMarathiName) {
        this.categoryMarathiName = categoryMarathiName;
    }

    // --- Formatted Presentation ---

    public String getFormattedAmount() {
        return CurrencyFormatter.format(getAmount());
    }

    public String getDisplayName() {
        if (categoryMarathiName != null && !categoryMarathiName.isBlank()) {
            return getCategoryName() + " (" + categoryMarathiName + ")";
        }
        return getCategoryName();
    }
}

