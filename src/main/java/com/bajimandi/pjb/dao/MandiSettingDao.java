package com.bajimandi.pjb.dao;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Data Access Object interface for Mandi Business Settings and APMC rates.
 */
public interface MandiSettingDao {

    Optional<String> getSettingValue(String key);

    Map<String, String> getAllSettings();

    boolean saveOrUpdate(String key, String value, String description);

    BigDecimal getCommissionPercent();

    BigDecimal getHamaliRatePerBag();

    BigDecimal getTolaiRatePerBag();

    String getShopName();

    String getMandiName();
}

