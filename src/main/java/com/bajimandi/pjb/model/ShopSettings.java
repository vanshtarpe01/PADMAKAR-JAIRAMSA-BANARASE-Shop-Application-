package com.bajimandi.pjb.model;

import java.util.Objects;

/**
 * Domain entity representing shop configuration and branding metadata in `shop_settings`.
 * Defines business profile information displayed on bills, reports, and invoices.
 */
public class ShopSettings {

    private Long settingId;
    private String shopName;
    private String ownerName;
    private String shopNumber;
    private String address;
    private String mobile;
    private String billPrefix = "BILL-";
    private String language = "en";

    public ShopSettings() {
    }

    public ShopSettings(String shopName, String ownerName, String shopNumber, String address,
                        String mobile, String billPrefix, String language) {
        this.shopName = shopName;
        this.ownerName = ownerName;
        this.shopNumber = shopNumber;
        this.address = address;
        this.mobile = mobile;
        this.billPrefix = (billPrefix != null && !billPrefix.isBlank()) ? billPrefix : "BILL-";
        this.language = (language != null && !language.isBlank()) ? language : "en";
    }

    public ShopSettings(Long settingId, String shopName, String ownerName, String shopNumber,
                        String address, String mobile, String billPrefix, String language) {
        this(shopName, ownerName, shopNumber, address, mobile, billPrefix, language);
        this.settingId = settingId;
    }

    public Long getSettingId() {
        return settingId;
    }

    public void setSettingId(Long settingId) {
        this.settingId = settingId;
    }

    public String getShopName() {
        return shopName;
    }

    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getShopNumber() {
        return shopNumber;
    }

    public void setShopNumber(String shopNumber) {
        this.shopNumber = shopNumber;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getBillPrefix() {
        return billPrefix;
    }

    public void setBillPrefix(String billPrefix) {
        this.billPrefix = billPrefix;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShopSettings that)) return false;
        return Objects.equals(settingId, that.settingId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(settingId);
    }

    @Override
    public String toString() {
        return "ShopSettings{" +
                "settingId=" + settingId +
                ", shopName='" + shopName + '\'' +
                ", ownerName='" + ownerName + '\'' +
                ", shopNumber='" + shopNumber + '\'' +
                ", mobile='" + mobile + '\'' +
                ", billPrefix='" + billPrefix + '\'' +
                ", language='" + language + '\'' +
                '}';
    }
}

