package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Model representing a recent trade activity (Sale Invoice or Payment Receipt)
 * for display in the Customer Profile timeline.
 */
public class CustomerActivityItem {

    private Long activityId;
    private LocalDate date;
    private String activityType; // 'SALE' or 'RECEIPT'
    private String referenceNumber; // invoice_no or receipt_number
    private String description;
    private BigDecimal amount = BigDecimal.ZERO;
    private String status;

    public CustomerActivityItem() {
    }

    public CustomerActivityItem(Long activityId, LocalDate date, String activityType,
                                String referenceNumber, String description, BigDecimal amount, String status) {
        this.activityId = activityId;
        this.date = date;
        this.activityType = activityType;
        this.referenceNumber = referenceNumber;
        this.description = description;
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.status = status;
    }

    public Long getActivityId() {
        return activityId;
    }

    public void setActivityId(Long activityId) {
        this.activityId = activityId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public String getActivityType() {
        return activityType != null ? activityType.toUpperCase() : "SALE";
    }

    public void setActivityType(String activityType) {
        this.activityType = activityType;
    }

    public boolean isSale() {
        return "SALE".equalsIgnoreCase(this.activityType);
    }

    public boolean isReceipt() {
        return "RECEIPT".equalsIgnoreCase(this.activityType);
    }

    public String getReferenceNumber() {
        return referenceNumber != null ? referenceNumber : "-";
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }

    public String getDescription() {
        return description != null ? description : "-";
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getAmount() {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = (amount != null) ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public String getStatus() {
        return status != null ? status : "-";
    }

    public void setStatus(String status) {
        this.status = status;
    }

    // --- Formatted Presentation ---

    public String getFormattedDate() {
        return date != null ? DateTimeUtil.formatDate(date) : "-";
    }

    public String getFormattedAmount() {
        return CurrencyFormatter.format(getAmount());
    }
}

