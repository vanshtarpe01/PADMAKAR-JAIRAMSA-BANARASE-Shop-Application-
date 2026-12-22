package com.bajimandi.pjb.validation;

import com.bajimandi.pjb.model.BillExpense;
import com.bajimandi.pjb.model.BillItem;
import com.bajimandi.pjb.model.FarmerBill;
import com.bajimandi.pjb.model.RateUnit;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates Farmer Bill inputs, commodity items, and expense deductions
 * for draft saving and finalization rules.
 */
public final class BillValidator {

    private BillValidator() {
        // Prevent instantiation
    }

    /**
     * Validates header requirements for saving a draft bill.
     */
    public static ValidationResult validateDraft(FarmerBill bill) {
        List<String> errors = new ArrayList<>();

        if (bill == null) {
            return ValidationResult.failure("Bill details cannot be null.");
        }

        if (bill.getFarmerId() == null || bill.getFarmerId() <= 0) {
            errors.add("Please select a valid registered farmer.");
        }

        if (bill.getBillDate() == null) {
            errors.add("Bill date is mandatory.");
        } else if (bill.getBillDate().isAfter(java.time.LocalDate.now().plusDays(365))) {
            errors.add("Bill date cannot be more than 1 year in the future.");
        }

        // Validate items if provided
        if (bill.getItems() != null) {
            int row = 1;
            for (BillItem item : bill.getItems()) {
                if (item != null) {
                    if (item.getCommodityId() == null || item.getCommodityId() <= 0) {
                        errors.add("Row " + row + ": Please select a commodity.");
                    }
                    if (item.getBagCount() < 0) {
                        errors.add("Row " + row + ": Bag count cannot be negative.");
                    }
                    if (item.getNetWeightKg() != null && item.getNetWeightKg().compareTo(BigDecimal.ZERO) < 0) {
                        errors.add("Row " + row + ": Net weight cannot be negative.");
                    }
                    if (item.getRatePer10kg() != null && item.getRatePer10kg().compareTo(BigDecimal.ZERO) < 0) {
                        errors.add("Row " + row + ": Auction rate cannot be negative.");
                    }
                }
                row++;
            }
        }

        // Validate expenses if provided
        if (bill.getExpenses() != null) {
            int row = 1;
            for (BillExpense exp : bill.getExpenses()) {
                if (exp != null) {
                    if (exp.getExpenseCategoryId() == null || exp.getExpenseCategoryId() <= 0) {
                        errors.add("Expense row " + row + ": Please select an expense category.");
                    }
                    if (exp.getAmount() != null && exp.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                        errors.add("Expense row " + row + ": Expense amount cannot be negative.");
                    }
                }
                row++;
            }
        }

        // Prevent negative net payable (DB constraint chk_bills_net_payable >= 0)
        BigDecimal grossTotal = BigDecimal.ZERO;
        if (bill.getItems() != null) {
            for (BillItem item : bill.getItems()) {
                if (item != null) {
                    item.calculateLineTotal();
                    if (item.getLineTotal() != null) {
                        grossTotal = grossTotal.add(item.getLineTotal());
                    }
                }
            }
        }
        BigDecimal expenseTotal = bill.getCommissionAmount() != null ? bill.getCommissionAmount() : BigDecimal.ZERO;
        if (bill.getExpenses() != null) {
            for (BillExpense exp : bill.getExpenses()) {
                if (exp != null && exp.getAmount() != null) {
                    expenseTotal = expenseTotal.add(exp.getAmount());
                }
            }
        }
        if (expenseTotal.compareTo(grossTotal) > 0) {
            errors.add(String.format("Total expenses & deductions (₹ %.2f) exceed gross produce total (₹ %.2f). Net payable cannot be negative.",
                    expenseTotal.doubleValue(), grossTotal.doubleValue()));
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }

    /**
     * Strictly validates a bill for finalization.
     */
    public static ValidationResult validateForFinalization(FarmerBill bill) {
        List<String> errors = new ArrayList<>();

        ValidationResult draftCheck = validateDraft(bill);
        if (!draftCheck.isValid()) {
            errors.addAll(draftCheck.getErrors());
        }

        if (bill == null) {
            return ValidationResult.failure(errors);
        }

        // Must have at least 1 commodity item
        if (bill.getItems() == null || bill.getItems().isEmpty()) {
            errors.add("A finalized bill must have at least one commodity item.");
        } else {
            int row = 1;
            for (BillItem item : bill.getItems()) {
                if (item == null) {
                    errors.add("Row " + row + ": Commodity entry is empty.");
                } else {
                    if (item.getCommodityId() == null || item.getCommodityId() <= 0) {
                        errors.add("Row " + row + ": Please select a valid commodity.");
                    }
                    if (item.getRateUnitEnum() == RateUnit.PER_BAG) {
                        if (item.getBagCount() <= 0) {
                            errors.add("Row " + row + ": Bags / Crates count must be greater than 0 for Per Bag/Crate pricing.");
                        }
                        if (item.getNetWeightKg() != null && item.getNetWeightKg().compareTo(BigDecimal.ZERO) < 0) {
                            errors.add("Row " + row + ": Net weight cannot be negative.");
                        }
                    } else {
                        if (item.getNetWeightKg() == null || item.getNetWeightKg().compareTo(BigDecimal.ZERO) <= 0) {
                            errors.add("Row " + row + ": Net weight must be greater than 0 KG.");
                        }
                    }
                    if (item.getRatePer10kg() == null || item.getRatePer10kg().compareTo(BigDecimal.ZERO) <= 0) {
                        errors.add("Row " + row + ": Auction rate must be greater than 0.");
                    }
                    if (item.getBagCount() < 0) {
                        errors.add("Row " + row + ": Bag count cannot be negative.");
                    }
                }
                row++;
            }
        }

        // Expenses validation
        if (bill.getExpenses() != null) {
            int row = 1;
            for (BillExpense exp : bill.getExpenses()) {
                if (exp == null) {
                    errors.add("Expense row " + row + ": Deduction entry is empty.");
                } else {
                    if (exp.getExpenseCategoryId() == null || exp.getExpenseCategoryId() <= 0) {
                        errors.add("Expense row " + row + ": Please select a valid expense category.");
                    }
                    if (exp.getAmount() == null || exp.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                        errors.add("Expense row " + row + ": Deduction amount cannot be negative.");
                    }
                }
                row++;
            }
        }

        return errors.isEmpty() ? ValidationResult.success() : ValidationResult.failure(errors);
    }
}

