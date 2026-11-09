package com.bajimandi.pjb.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ShopSettings Domain Model Tests")
class ShopSettingsTest {

    @Test
    @DisplayName("ShopSettings default constructor should initialize default bill prefix and language")
    void testDefaults() {
        ShopSettings settings = new ShopSettings();
        assertEquals("BILL-", settings.getBillPrefix());
        assertEquals("en", settings.getLanguage());
    }

    @Test
    @DisplayName("ShopSettings getters and setters should store values correctly")
    void testGettersAndSetters() {
        ShopSettings settings = new ShopSettings(
                1L,
                "Padmakar Jairamsa Banarase Mandi Shop",
                "Padmakar Jairamsa Banarase",
                "Shop No. 12",
                "APMC Market Yard",
                "9876543210",
                "PJB-",
                "mr"
        );

        assertEquals(1L, settings.getSettingId());
        assertEquals("Padmakar Jairamsa Banarase Mandi Shop", settings.getShopName());
        assertEquals("Padmakar Jairamsa Banarase", settings.getOwnerName());
        assertEquals("Shop No. 12", settings.getShopNumber());
        assertEquals("APMC Market Yard", settings.getAddress());
        assertEquals("9876543210", settings.getMobile());
        assertEquals("PJB-", settings.getBillPrefix());
        assertEquals("mr", settings.getLanguage());
    }
}

