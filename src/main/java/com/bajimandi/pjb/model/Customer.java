package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Domain entity representing a Customer / Buyer (Kharedidar / Vyapari).
 * Maps directly to the `customers` database table in `bajimandi_db`.
 * Supports optional credit limits, non-negative opening balances,
 * current outstanding calculation, advance tracking, and audit integrity.
 */
public class Customer {

    // Primary Database Columns (table: `customers`)
    private Long id;                          // customer_id
    private String name;                      // customer_name (mandatory)
    private String mobile;                    // mobile (optional)
    private String businessName;              // business_name (optional)
    private String address;                   // address (optional)
    private String village;                   // village (optional)
    private BigDecimal creditLimit;           // credit_limit (nullable; null = no configured limit)
    private BigDecimal openingBalance = BigDecimal.ZERO;      // opening_balance (>= 0.00)
    private LocalDate openingBalanceDate;     // opening_balance_date (optional)
    private String status = "ACTIVE";         // status ('ACTIVE' or 'INACTIVE')
    private LocalDateTime createdAt;          // created_at

    // Generated Code & Display
    private String customerCode;

    // Financial Aggregate Fields (Computed from finalized sales and allocated receipts)
    private BigDecimal currentOutstanding = BigDecimal.ZERO;
    private BigDecimal customerAdvance = BigDecimal.ZERO;
    private BigDecimal totalSalesAmount = BigDecimal.ZERO;
    private BigDecimal totalReceiptsAmount = BigDecimal.ZERO;
    private int finalizedSalesCount = 0;

    // Legacy compatibility fields
    private String notes;
    private LocalDateTime updatedAt;

    public Customer() {
        this.status = "ACTIVE";
        this.openingBalance = BigDecimal.ZERO;
    }

    public Customer(String customerCode, String name, String businessName, String mobile) {
        this();
        this.customerCode = customerCode;
        this.name = name;
        this.businessName = businessName;
        this.mobile = mobile;
    }

    public Customer(String name, String mobile, String businessName, String village, String address,
                    BigDecimal creditLimit, BigDecimal openingBalance, LocalDate openingBalanceDate, String status) {
        this();
        this.name = name;
        this.mobile = mobile;
        this.businessName = businessName;
        this.village = village;
        this.address = address;
        this.creditLimit = (creditLimit != null) ? creditLimit.setScale(2, RoundingMode.HALF_UP) : null;
        this.openingBalance = (openingBalance != null) ? openingBalance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.openingBalanceDate = openingBalanceDate;
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    // --- Primary Database Getters & Setters ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerId() {
        return id;
    }

    public void setCustomerId(Long customerId) {
        this.id = customerId;
    }

    public String getName() {
        return name != null ? name : "";
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCustomerName() {
        return getName();
    }

    public void setCustomerName(String customerName) {
        setName(customerName);
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getMobileNumber() {
        return mobile;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobile = mobileNumber;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public String getShopName() {
        return businessName;
    }

    public void setShopName(String shopName) {
        this.businessName = shopName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public String getMarketLocation() {
        return village;
    }

    public void setMarketLocation(String marketLocation) {
        this.village = marketLocation;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(BigDecimal creditLimit) {
        this.creditLimit = (creditLimit != null) ? creditLimit.setScale(2, RoundingMode.HALF_UP) : null;
    }

    public boolean hasCreditLimit() {
        return creditLimit != null && creditLimit.compareTo(BigDecimal.ZERO) >= 0;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance != null ? openingBalance : BigDecimal.ZERO;
    }

    public void setOpeningBalance(BigDecimal openingBalance) {
        this.openingBalance = (openingBalance != null)
                ? openingBalance.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
    }

    public LocalDate getOpeningBalanceDate() {
        return openingBalanceDate;
    }

    public void setOpeningBalanceDate(LocalDate openingBalanceDate) {
        this.openingBalanceDate = openingBalanceDate;
    }

    public String getStatus() {
        return status != null ? status.toUpperCase() : "ACTIVE";
    }

    public void setStatus(String status) {
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(this.status);
    }

    public void setActive(boolean active) {
        this.status = active ? "ACTIVE" : "INACTIVE";
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    // --- Customer Code & Display Helpers ---

    public String getCustomerCode() {
        if (customerCode != null && !customerCode.isBlank()) {
            return customerCode;
        }
        if (id != null) {
            return String.format("C%04d", id);
        }
        return "C----";
    }

    public void setCustomerCode(String customerCode) {
        this.customerCode = customerCode;
    }

    public String getFormattedCode() {
        return getCustomerCode();
    }

    // --- Financial Metric Getters & Setters ---

    public BigDecimal getCurrentOutstanding() {
        return currentOutstanding != null ? currentOutstanding : BigDecimal.ZERO;
    }

    public void setCurrentOutstanding(BigDecimal currentOutstanding) {
        this.currentOutstanding = (currentOutstanding != null) ? currentOutstanding.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getCurrentBalance() {
        return getCurrentOutstanding();
    }

    public void setCurrentBalance(BigDecimal currentBalance) {
        setCurrentOutstanding(currentBalance);
    }

    public BigDecimal getCustomerAdvance() {
        return customerAdvance != null ? customerAdvance : BigDecimal.ZERO;
    }

    public void setCustomerAdvance(BigDecimal customerAdvance) {
        this.customerAdvance = (customerAdvance != null) ? customerAdvance.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getTotalSalesAmount() {
        return totalSalesAmount != null ? totalSalesAmount : BigDecimal.ZERO;
    }

    public void setTotalSalesAmount(BigDecimal totalSalesAmount) {
        this.totalSalesAmount = (totalSalesAmount != null) ? totalSalesAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public BigDecimal getTotalReceiptsAmount() {
        return totalReceiptsAmount != null ? totalReceiptsAmount : BigDecimal.ZERO;
    }

    public void setTotalReceiptsAmount(BigDecimal totalReceiptsAmount) {
        this.totalReceiptsAmount = (totalReceiptsAmount != null) ? totalReceiptsAmount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public int getFinalizedSalesCount() {
        return finalizedSalesCount;
    }

    public void setFinalizedSalesCount(int finalizedSalesCount) {
        this.finalizedSalesCount = finalizedSalesCount;
    }

    /**
     * Calculates available credit if a credit limit is configured.
     * Formula: Available Credit = Credit Limit - Current Outstanding.
     * Returns null if no credit limit is configured.
     */
    public BigDecimal getAvailableCredit() {
        if (!hasCreditLimit()) {
            return null;
        }
        return creditLimit.subtract(getCurrentOutstanding()).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Checks if current outstanding exceeds configured credit limit.
     */
    public boolean isCreditExceeded() {
        if (!hasCreditLimit()) {
            return false;
        }
        return getCurrentOutstanding().compareTo(creditLimit) > 0;
    }

    // --- Formatted Presentation Helpers ---

    public String getFormattedCreditLimit() {
        return creditLimit != null ? CurrencyFormatter.format(creditLimit) : "No Limit (मर्यादा नाही)";
    }

    public String getFormattedOpeningBalance() {
        return CurrencyFormatter.format(getOpeningBalance());
    }

    public String getFormattedOutstanding() {
        return CurrencyFormatter.format(getCurrentOutstanding());
    }

    public String getFormattedAdvance() {
        return CurrencyFormatter.format(getCustomerAdvance());
    }

    public String getFormattedAvailableCredit() {
        BigDecimal avail = getAvailableCredit();
        return avail != null ? CurrencyFormatter.format(avail) : "Unlimited (अमर्यादित)";
    }

    public String getFormattedOpeningBalanceDate() {
        return openingBalanceDate != null ? DateTimeUtil.formatDate(openingBalanceDate) : "-";
    }

    public String getFormattedCreatedAt() {
        return createdAt != null ? DateTimeUtil.format(createdAt) : "-";
    }

    public String getFormattedCreatedDate() {
        return getFormattedCreatedAt();
    }

    public String getFormattedMobile() {
        return mobile != null && !mobile.isBlank() ? mobile : "-";
    }

    public String getFormattedDisplay() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(getCustomerCode()).append("] ").append(getName());
        if (businessName != null && !businessName.isBlank()) {
            sb.append(" (").append(businessName).append(")");
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Customer customer)) return false;
        return Objects.equals(id, customer.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return getFormattedDisplay();
    }
}
