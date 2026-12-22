package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Domain entity representing an agricultural produce mandi auction bill (Patti)
 * issued to a farmer by the commission agent (Dalal).
 * Lifecycle: DRAFT -> FINALIZED or CANCELLED.
 */
public class FarmerBill {

    private Long billId;
    private String billNo;
    private Long farmerId;
    private LocalDate billDate = LocalDate.now();
    private BigDecimal grossTotal = BigDecimal.ZERO;
    private BigDecimal commissionPercentage;
    private BigDecimal commissionAmount = BigDecimal.ZERO;
    private BigDecimal expenseTotal = BigDecimal.ZERO;
    private BigDecimal netPayable = BigDecimal.ZERO;
    private String status = "DRAFT"; // DRAFT, FINALIZED, CANCELLED
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime finalizedAt;

    // Children line items and expense deductions
    private List<BillItem> items = new ArrayList<>();
    private List<BillExpense> expenses = new ArrayList<>();

    // Presentation / Denormalized fields
    private String farmerName;
    private String farmerMobile;
    private String farmerVillage;
    private BigDecimal amountPaid = BigDecimal.ZERO;
    private Integer totalBagsSummary;
    private BigDecimal totalWeightSummary;

    public FarmerBill() {
    }

    public FarmerBill(String billNo, Long farmerId, LocalDate billDate, String status) {
        this.billNo = billNo;
        this.farmerId = farmerId;
        this.billDate = (billDate != null) ? billDate : LocalDate.now();
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "DRAFT";
    }

    // --- ID Accessors ---

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public Long getId() {
        return billId;
    }

    public void setId(Long id) {
        this.billId = id;
    }

    public String getBillNo() {
        return billNo;
    }

    public void setBillNo(String billNo) {
        this.billNo = billNo;
    }

    public Long getFarmerId() {
        return farmerId;
    }

    public void setFarmerId(Long farmerId) {
        this.farmerId = farmerId;
    }

    public LocalDate getBillDate() {
        return billDate != null ? billDate : LocalDate.now();
    }

    public void setBillDate(LocalDate billDate) {
        this.billDate = billDate;
    }

    public BigDecimal getGrossTotal() {
        return grossTotal != null ? grossTotal : BigDecimal.ZERO;
    }

    public void setGrossTotal(BigDecimal grossTotal) {
        this.grossTotal = (grossTotal != null) ? grossTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getCommissionPercentage() {
        return commissionPercentage != null ? commissionPercentage : BigDecimal.ZERO;
    }

    public void setCommissionPercentage(BigDecimal commissionPercentage) {
        this.commissionPercentage = (commissionPercentage != null) 
                ? commissionPercentage.setScale(2, RoundingMode.HALF_UP) 
                : BigDecimal.ZERO;
    }

    public BigDecimal getCommissionAmount() {
        return commissionAmount != null ? commissionAmount : BigDecimal.ZERO;
    }

    public void setCommissionAmount(BigDecimal commissionAmount) {
        this.commissionAmount = (commissionAmount != null) 
                ? commissionAmount.setScale(2, RoundingMode.HALF_UP) 
                : BigDecimal.ZERO;
    }

    public String getFormattedCommissionAmount() {
        return CurrencyFormatter.format(getCommissionAmount());
    }

    public BigDecimal getExpenseTotal() {
        return expenseTotal != null ? expenseTotal : BigDecimal.ZERO;
    }

    public void setExpenseTotal(BigDecimal expenseTotal) {
        this.expenseTotal = (expenseTotal != null) ? expenseTotal.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getNetPayable() {
        return netPayable != null ? netPayable : BigDecimal.ZERO;
    }

    public void setNetPayable(BigDecimal netPayable) {
        this.netPayable = (netPayable != null) ? netPayable.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getStatus() {
        return status != null ? status : "DRAFT";
    }

    public void setStatus(String status) {
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "DRAFT";
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getFinalizedAt() {
        return finalizedAt;
    }

    public void setFinalizedAt(LocalDateTime finalizedAt) {
        this.finalizedAt = finalizedAt;
    }

    public List<BillItem> getItems() {
        return items;
    }

    public void setItems(List<BillItem> items) {
        this.items = (items != null) ? items : new ArrayList<>();
    }

    public void addItem(BillItem item) {
        if (item != null) {
            this.items.add(item);
        }
    }

    public List<BillExpense> getExpenses() {
        return expenses;
    }

    public void setExpenses(List<BillExpense> expenses) {
        this.expenses = (expenses != null) ? expenses : new ArrayList<>();
    }

    public void addExpense(BillExpense expense) {
        if (expense != null) {
            this.expenses.add(expense);
        }
    }

    // --- Presentation fields ---

    public String getFarmerName() {
        return farmerName != null ? farmerName : "";
    }

    public void setFarmerName(String farmerName) {
        this.farmerName = farmerName;
    }

    public String getFarmerMobile() {
        return farmerMobile;
    }

    public void setFarmerMobile(String farmerMobile) {
        this.farmerMobile = farmerMobile;
    }

    public String getFarmerVillage() {
        return farmerVillage;
    }

    public void setFarmerVillage(String farmerVillage) {
        this.farmerVillage = farmerVillage;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid != null ? amountPaid : BigDecimal.ZERO;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = (amountPaid != null) ? amountPaid.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    // --- Status and Helper Methods ---

    public BigDecimal getOtherExpensesTotal() {
        if (expenses == null || expenses.isEmpty()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return expenses.stream()
                .map(BillExpense::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public void setTotalBagsSummary(Integer totalBagsSummary) {
        this.totalBagsSummary = totalBagsSummary;
    }

    public void setTotalWeightSummary(BigDecimal totalWeightSummary) {
        this.totalWeightSummary = totalWeightSummary != null ? totalWeightSummary.setScale(3, RoundingMode.HALF_UP) : null;
    }

    public int getTotalBags() {
        if (items != null && !items.isEmpty()) {
            return items.stream().mapToInt(BillItem::getBagCount).sum();
        }
        return totalBagsSummary != null ? totalBagsSummary : 0;
    }

    public BigDecimal getTotalWeightKg() {
        if (items != null && !items.isEmpty()) {
            return items.stream()
                    .map(BillItem::getNetWeightKg)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(3, RoundingMode.HALF_UP);
        }
        return totalWeightSummary != null ? totalWeightSummary : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
    }

    public boolean isDraft() {
        return "DRAFT".equalsIgnoreCase(getStatus());
    }

    public boolean isFinalized() {
        return "FINALIZED".equalsIgnoreCase(getStatus());
    }

    public boolean isCancelled() {
        return "CANCELLED".equalsIgnoreCase(getStatus());
    }

    public String getFormattedBillDate() {
        return DateTimeUtil.formatDate(getBillDate());
    }

    public String getFormattedGrossTotal() {
        return CurrencyFormatter.format(getGrossTotal());
    }

    public String getFormattedExpenseTotal() {
        return CurrencyFormatter.format(getExpenseTotal());
    }

    public String getFormattedNetPayable() {
        return CurrencyFormatter.format(getNetPayable());
    }

    public String getFormattedAmountPaid() {
        return CurrencyFormatter.format(getAmountPaid());
    }

    public String getFormattedFinalizedAt() {
        return finalizedAt != null ? DateTimeUtil.format(finalizedAt) : "-";
    }

    public String getFarmerDisplayInfo() {
        StringBuilder sb = new StringBuilder(getFarmerName());
        if (farmerVillage != null && !farmerVillage.isBlank()) {
            sb.append(" (").append(farmerVillage).append(")");
        }
        return sb.toString();
    }
}
