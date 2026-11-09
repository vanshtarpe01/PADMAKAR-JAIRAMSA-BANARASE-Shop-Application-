package com.bajimandi.pjb.model;

import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Domain entity representing a Farmer (Shetkari / Produce Supplier).
 * Farmers bring harvested produce to the Mandi shop for sale and receiving payment.
 */
public class Farmer {

    // Primary Database Fields (table: farmers)
    private Long id;                          // farmer_id
    private String name;                      // farmer_name
    private String mobileNumber;              // mobile
    private String village;                   // village
    private String address;                   // address
    private String notes;                     // notes
    private String status = "ACTIVE";         // status: 'ACTIVE' or 'INACTIVE'
    private LocalDateTime createdAt;          // created_at

    // Code & Display
    private String farmerCode;

    // Financial Aggregate Fields (Computed for List Table & Profile Summary)
    private int totalBillsCount = 0;
    private BigDecimal totalPayable = BigDecimal.ZERO;
    private BigDecimal totalPaid = BigDecimal.ZERO;
    private BigDecimal outstandingBalance = BigDecimal.ZERO;
    private BigDecimal unallocatedAdvance = BigDecimal.ZERO;

    // Legacy / Extended Fields (retained for backward compatibility)
    private String fatherName;
    private String alternateNumber;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal currentBalance = BigDecimal.ZERO;
    private String bankName;
    private String accountNumber;
    private String ifscCode;
    private LocalDateTime updatedAt;

    public Farmer() {
    }

    public Farmer(String farmerCode, String name, String village, String mobileNumber) {
        this.farmerCode = farmerCode;
        this.name = name;
        this.village = village;
        this.mobileNumber = mobileNumber;
        this.status = "ACTIVE";
    }

    public Farmer(String name, String mobileNumber, String village, String address, String notes, String status) {
        this.name = name;
        this.mobileNumber = mobileNumber;
        this.village = village;
        this.address = address;
        this.notes = notes;
        this.status = (status != null && !status.isBlank()) ? status.toUpperCase() : "ACTIVE";
    }

    // --- ID Accessors (Both getId and getFarmerId) ---
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getFarmerId() {
        return id;
    }

    public void setFarmerId(Long farmerId) {
        this.id = farmerId;
    }

    // --- Farmer Code ---
    public String getFarmerCode() {
        if (farmerCode != null && !farmerCode.isBlank()) {
            return farmerCode;
        }
        if (id != null) {
            return String.format("F%04d", id);
        }
        return "F----";
    }

    public String getFormattedCode() {
        return getFarmerCode();
    }

    public void setFarmerCode(String farmerCode) {
        this.farmerCode = farmerCode;
    }

    // --- Name Accessors (Both getName and getFarmerName) ---
    public String getName() {
        return name;
    }

    public String getFullName() {
        return name;
    }

    public void setFullName(String fullName) {
        this.name = fullName;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFarmerName() {
        return name;
    }

    public void setFarmerName(String farmerName) {
        this.name = farmerName;
    }

    // --- Mobile Accessors (Both getMobile and getMobileNumber) ---
    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getMobile() {
        return mobileNumber;
    }

    public void setMobile(String mobile) {
        this.mobileNumber = mobile;
    }

    // --- Village & Address ---
    public String getVillage() {
        return village;
    }

    public void setVillage(String village) {
        this.village = village;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    // --- Status & Active flag ---
    public String getStatus() {
        return status != null ? status : "ACTIVE";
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

    // --- Timestamps ---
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

    public String getFormattedCreatedAt() {
        return createdAt != null ? DateTimeUtil.format(createdAt.toLocalDate()) : "-";
    }

    // --- Financial Summaries ---
    public int getTotalBillsCount() {
        return totalBillsCount;
    }

    public void setTotalBillsCount(int totalBillsCount) {
        this.totalBillsCount = totalBillsCount;
    }

    public BigDecimal getTotalPayable() {
        return totalPayable != null ? totalPayable : BigDecimal.ZERO;
    }

    public void setTotalPayable(BigDecimal totalPayable) {
        this.totalPayable = totalPayable != null ? totalPayable : BigDecimal.ZERO;
    }

    public BigDecimal getTotalPaid() {
        return totalPaid != null ? totalPaid : BigDecimal.ZERO;
    }

    public void setTotalPaid(BigDecimal totalPaid) {
        this.totalPaid = totalPaid != null ? totalPaid : BigDecimal.ZERO;
    }

    public BigDecimal getOutstandingBalance() {
        return outstandingBalance != null ? outstandingBalance : BigDecimal.ZERO;
    }

    public void setOutstandingBalance(BigDecimal outstandingBalance) {
        this.outstandingBalance = outstandingBalance != null ? outstandingBalance : BigDecimal.ZERO;
    }

    public BigDecimal getUnallocatedAdvance() {
        return unallocatedAdvance != null ? unallocatedAdvance : BigDecimal.ZERO;
    }

    public void setUnallocatedAdvance(BigDecimal unallocatedAdvance) {
        this.unallocatedAdvance = unallocatedAdvance != null ? unallocatedAdvance : BigDecimal.ZERO;
    }

    public String getFormattedTotalPayable() {
        return CurrencyFormatter.format(getTotalPayable());
    }

    public String getFormattedTotalPaid() {
        return CurrencyFormatter.format(getTotalPaid());
    }

    public String getFormattedOutstandingBalance() {
        return CurrencyFormatter.format(getOutstandingBalance());
    }

    public String getFormattedUnallocatedAdvance() {
        return CurrencyFormatter.format(getUnallocatedAdvance());
    }

    // --- Legacy Fields ---
    public String getFatherName() {
        return fatherName;
    }

    public void setFatherName(String fatherName) {
        this.fatherName = fatherName;
    }

    public String getAlternateNumber() {
        return alternateNumber;
    }

    public void setAlternateNumber(String alternateNumber) {
        this.alternateNumber = alternateNumber;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance;
    }

    public void setOpeningBalance(BigDecimal openingBalance) {
        this.openingBalance = openingBalance;
    }

    public BigDecimal getCurrentBalance() {
        return currentBalance;
    }

    public void setCurrentBalance(BigDecimal currentBalance) {
        this.currentBalance = currentBalance;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getIfscCode() {
        return ifscCode;
    }

    public void setIfscCode(String ifscCode) {
        this.ifscCode = ifscCode;
    }

    public String getFormattedDisplay() {
        StringBuilder sb = new StringBuilder();
        sb.append("[").append(getFarmerCode()).append("] ");
        sb.append(name != null ? name : "Unknown");
        if (village != null && !village.isBlank()) {
            sb.append(" (").append(village).append(")");
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Farmer farmer)) return false;
        return Objects.equals(id, farmer.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Farmer{" +
                "id=" + id +
                ", farmerCode='" + getFarmerCode() + '\'' +
                ", name='" + name + '\'' +
                ", village='" + village + '\'' +
                ", mobileNumber='" + mobileNumber + '\'' +
                ", status='" + status + '\'' +
                ", outstandingBalance=" + outstandingBalance +
                '}';
    }
}
