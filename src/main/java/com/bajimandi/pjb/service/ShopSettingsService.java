package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.AuditLogDAO;
import com.bajimandi.pjb.dao.AuditLogDAOImpl;
import com.bajimandi.pjb.dao.ShopSettingsDAO;
import com.bajimandi.pjb.dao.ShopSettingsDAOImpl;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.ShopSettings;

import java.util.Optional;
import java.util.logging.Logger;

/**
 * Service managing shop configuration and profile settings.
 * Handles validation of shop identity, Indian phone number format, invoice prefixes,
 * and maintains audit records.
 */
public class ShopSettingsService {

    private static final Logger LOGGER = Logger.getLogger(ShopSettingsService.class.getName());
    private static final ShopSettingsService INSTANCE = new ShopSettingsService();

    private final ShopSettingsDAO shopSettingsDAO;
    private final AuditLogDAO auditLogDAO;

    public ShopSettingsService() {
        this(new ShopSettingsDAOImpl(), new AuditLogDAOImpl());
    }

    public ShopSettingsService(ShopSettingsDAO shopSettingsDAO, AuditLogDAO auditLogDAO) {
        this.shopSettingsDAO = shopSettingsDAO;
        this.auditLogDAO = auditLogDAO;
    }

    public static ShopSettingsService getInstance() {
        return INSTANCE;
    }

    /**
     * Loads the single active shop settings record.
     * If no settings exist yet, returns a defaulted template with the shop owner's name.
     *
     * @return Current ShopSettings.
     */
    public ShopSettings getShopSettings() {
        Optional<ShopSettings> existing = shopSettingsDAO.getSettings();
        if (existing.isPresent()) {
            ShopSettings settings = existing.get();
            UserSession.getInstance().setActiveShopSettings(settings);
            return settings;
        }

        // Default template
        ShopSettings defaults = new ShopSettings(
                "Padmakar Jairamsa Banarase Mandi Shop",
                "Padmakar Jairamsa Banarase",
                "Shop No. 12",
                "APMC Market Yard",
                "9876543210",
                "PJB-",
                "en"
        );
        UserSession.getInstance().setActiveShopSettings(defaults);
        return defaults;
    }

    /**
     * Validates and persists updated shop settings.
     *
     * @param settings Proposed settings.
     * @return Persisted ShopSettings.
     */
    public ShopSettings updateShopSettings(ShopSettings settings) {
        if (settings == null) {
            throw new AppException("Settings payload cannot be null.");
        }

        // 1. Validate Shop Name
        if (settings.getShopName() == null || settings.getShopName().isBlank()) {
            throw new AppException("Shop Name is required.");
        }
        if (settings.getShopName().trim().length() > 150) {
            throw new AppException("Shop Name cannot exceed 150 characters.");
        }

        // 2. Validate Owner Name
        if (settings.getOwnerName() == null || settings.getOwnerName().isBlank()) {
            throw new AppException("Owner Name is required.");
        }
        if (settings.getOwnerName().trim().length() > 150) {
            throw new AppException("Owner Name cannot exceed 150 characters.");
        }

        // 3. Validate Mobile Number (Indian mobile format: 10 digits starting with 6-9)
        if (settings.getMobile() != null && !settings.getMobile().isBlank()) {
            String cleanMobile = settings.getMobile().trim().replaceAll("[\\s\\-\\(\\)]", "");
            if (cleanMobile.startsWith("+91")) {
                cleanMobile = cleanMobile.substring(3);
            } else if (cleanMobile.startsWith("0")) {
                cleanMobile = cleanMobile.substring(1);
            }

            if (!cleanMobile.matches("^[6-9]\\d{9}$")) {
                throw new AppException("Please enter a valid 10-digit Indian mobile number (starting with 6, 7, 8, or 9).");
            }
            settings.setMobile(cleanMobile);
        }

        // 4. Validate Bill Prefix
        if (settings.getBillPrefix() == null || settings.getBillPrefix().isBlank()) {
            settings.setBillPrefix("BILL-");
        } else {
            String prefix = settings.getBillPrefix().trim().toUpperCase();
            if (prefix.length() > 20) {
                throw new AppException("Bill prefix cannot exceed 20 characters.");
            }
            settings.setBillPrefix(prefix);
        }

        // 5. Validate Language
        if (settings.getLanguage() == null || settings.getLanguage().isBlank()) {
            settings.setLanguage("en");
        }

        // 6. Persist to database
        ShopSettings saved = shopSettingsDAO.saveOrUpdate(settings);

        // Update in-memory session
        UserSession.getInstance().setActiveShopSettings(saved);

        // 7. Audit log event
        Long userId = UserSession.getInstance().getUserId();
        auditLogDAO.logEvent(userId, "UPDATE_SETTINGS", "SHOP_SETTINGS",
                String.valueOf(saved.getSettingId()),
                "Shop profile updated: " + saved.getShopName() + " (" + saved.getOwnerName() + ")");

        LOGGER.info("Shop settings updated successfully for: " + saved.getShopName());
        return saved;
    }

    /**
     * Helper to validate Indian mobile numbers.
     *
     * @param mobile Raw input.
     * @return true if valid Indian mobile; false otherwise.
     */
    public static boolean isValidIndianMobile(String mobile) {
        if (mobile == null || mobile.isBlank()) {
            return false;
        }
        String clean = mobile.trim().replaceAll("[\\s\\-\\(\\)]", "");
        if (clean.startsWith("+91")) {
            clean = clean.substring(3);
        } else if (clean.startsWith("0")) {
            clean = clean.substring(1);
        }
        return clean.matches("^[6-9]\\d{9}$");
    }
}

