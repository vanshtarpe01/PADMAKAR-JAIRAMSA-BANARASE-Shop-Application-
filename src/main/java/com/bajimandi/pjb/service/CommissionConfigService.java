package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.MandiSettingDao;
import com.bajimandi.pjb.dao.MandiSettingDaoImpl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service providing configurable Dalal Commission percentages.
 * Loaded from `mandi_settings` table in MySQL.
 */
public class CommissionConfigService {

    private static final Logger LOGGER = Logger.getLogger(CommissionConfigService.class.getName());
    private static final CommissionConfigService INSTANCE = new CommissionConfigService();

    public static final String KEY_DEFAULT_PCT = "commission.default_percentage";
    public static final String KEY_AVAILABLE_PCTS = "commission.available_percentages";

    public static final BigDecimal FALLBACK_DEFAULT_PCT = new BigDecimal("2.00");
    public static final List<BigDecimal> FALLBACK_PERCENTAGES = List.of(
            new BigDecimal("1.00"),
            new BigDecimal("1.50"),
            new BigDecimal("2.00"),
            new BigDecimal("2.50"),
            new BigDecimal("3.00"),
            new BigDecimal("4.00"),
            new BigDecimal("5.00")
    );

    private final MandiSettingDao settingDao;

    public CommissionConfigService() {
        this(new MandiSettingDaoImpl());
    }

    public CommissionConfigService(MandiSettingDao settingDao) {
        this.settingDao = settingDao;
    }

    public static CommissionConfigService getInstance() {
        return INSTANCE;
    }

    /**
     * Retrieves the default commission percentage configured for new farmer bills.
     */
    public BigDecimal getDefaultCommissionPercentage() {
        try {
            Optional<String> val = settingDao.getSettingValue(KEY_DEFAULT_PCT);
            if (val.isPresent() && !val.get().isBlank()) {
                return new BigDecimal(val.get().trim()).setScale(2, RoundingMode.HALF_UP);
            }
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Failed loading default commission setting: " + e.getMessage());
        }
        return FALLBACK_DEFAULT_PCT;
    }

    public BigDecimal getDefaultPercentage() {
        return getDefaultCommissionPercentage();
    }

    /**
     * Retrieves list of available preset commission percentages for UI dropdowns.
     */
    public List<BigDecimal> getAvailablePercentages() {
        try {
            Optional<String> val = settingDao.getSettingValue(KEY_AVAILABLE_PCTS);
            if (val.isPresent() && !val.get().isBlank()) {
                String[] tokens = val.get().split(",");
                List<BigDecimal> list = new ArrayList<>();
                for (String t : tokens) {
                    String clean = t.trim();
                    if (!clean.isEmpty()) {
                        try {
                            list.add(new BigDecimal(clean).setScale(2, RoundingMode.HALF_UP));
                        } catch (NumberFormatException ignored) {}
                    }
                }
                if (!list.isEmpty()) {
                    return list;
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Failed loading available commission percentages: " + e.getMessage());
        }
        return FALLBACK_PERCENTAGES;
    }

    /**
     * Saves updated commission settings.
     */
    public void saveCommissionSettings(BigDecimal defaultPct, List<BigDecimal> availablePcts) {
        if (defaultPct != null) {
            settingDao.saveOrUpdate(KEY_DEFAULT_PCT, defaultPct.setScale(2, RoundingMode.HALF_UP).toPlainString(), "Default Commission Percentage");
        }
        if (availablePcts != null && !availablePcts.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < availablePcts.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(availablePcts.get(i).stripTrailingZeros().toPlainString());
            }
            settingDao.saveOrUpdate(KEY_AVAILABLE_PCTS, sb.toString(), "Available Commission Percentages");
        }
    }
}
