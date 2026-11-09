package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.ShopSettingsDAO;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AuditLog;
import com.bajimandi.pjb.model.ShopSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ShopSettingsService Validation & Business Rules Tests")
class ShopSettingsServiceTest {

    private ShopSettingsService service;
    private FakeShopSettingsDAO fakeDao;
    private FakeAuditLogDAO fakeAuditDao;

    @BeforeEach
    void setUp() {
        fakeDao = new FakeShopSettingsDAO();
        fakeAuditDao = new FakeAuditLogDAO();
        service = new ShopSettingsService(fakeDao, fakeAuditDao);
    }

    @Test
    @DisplayName("isValidIndianMobile should validate standard 10-digit Indian numbers")
    void testIndianMobileValidation() {
        assertTrue(ShopSettingsService.isValidIndianMobile("9876543210"));
        assertTrue(ShopSettingsService.isValidIndianMobile("8123456789"));
        assertTrue(ShopSettingsService.isValidIndianMobile("7000123456"));
        assertTrue(ShopSettingsService.isValidIndianMobile("6300123456"));
        assertTrue(ShopSettingsService.isValidIndianMobile("+91 9876543210"));
        assertTrue(ShopSettingsService.isValidIndianMobile("+91-9876543210"));
        assertTrue(ShopSettingsService.isValidIndianMobile("09876543210"));

        assertFalse(ShopSettingsService.isValidIndianMobile(null));
        assertFalse(ShopSettingsService.isValidIndianMobile(""));
        assertFalse(ShopSettingsService.isValidIndianMobile("1234567890")); // Starts with 1
        assertFalse(ShopSettingsService.isValidIndianMobile("5234567890")); // Starts with 5
        assertFalse(ShopSettingsService.isValidIndianMobile("98765"));      // Too short
        assertFalse(ShopSettingsService.isValidIndianMobile("987654321099")); // Too long
        assertFalse(ShopSettingsService.isValidIndianMobile("98765abcde")); // Letters
    }

    @Test
    @DisplayName("getShopSettings should return defaults when database has no rows")
    void testGetShopSettingsDefault() {
        ShopSettings settings = service.getShopSettings();
        assertNotNull(settings);
        assertEquals("Padmakar Jairamsa Banarase", settings.getOwnerName());
        assertEquals("PJB-", settings.getBillPrefix());
    }

    @Test
    @DisplayName("updateShopSettings should validate required fields")
    void testUpdateValidation() {
        ShopSettings invalid = new ShopSettings();

        // Missing shop name
        assertThrows(AppException.class, () -> service.updateShopSettings(invalid));

        // Missing owner name
        invalid.setShopName("Mandi Shop");
        assertThrows(AppException.class, () -> service.updateShopSettings(invalid));

        // Invalid mobile
        invalid.setOwnerName("Padmakar Banarase");
        invalid.setMobile("12345");
        assertThrows(AppException.class, () -> service.updateShopSettings(invalid));

        // Valid
        invalid.setMobile("9876543210");
        invalid.setBillPrefix("PJB-");
        ShopSettings saved = service.updateShopSettings(invalid);
        assertNotNull(saved);
        assertEquals("PJB-", saved.getBillPrefix());
    }

    // --- Fake DAOs for isolated unit testing ---

    private static class FakeShopSettingsDAO implements ShopSettingsDAO {
        private ShopSettings current;

        @Override
        public Optional<ShopSettings> getSettings() {
            return Optional.ofNullable(current);
        }

        @Override
        public ShopSettings saveOrUpdate(ShopSettings settings) {
            if (settings.getSettingId() == null) {
                settings.setSettingId(1L);
            }
            this.current = settings;
            return settings;
        }
    }

    private static class FakeAuditLogDAO implements AuditLogDAO {
        @Override
        public void log(AuditLog auditLog) {}

        @Override
        public void logEvent(Long userId, String actionType, String moduleName, String recordId, String description) {}
    }
}

