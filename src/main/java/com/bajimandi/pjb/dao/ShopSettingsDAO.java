package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.ShopSettings;

import java.util.Optional;

/**
 * Data Access Object interface for single-record shop settings in `shop_settings`.
 */
public interface ShopSettingsDAO {

    /**
     * Retrieves the primary shop settings record.
     *
     * @return Optional containing ShopSettings if configured.
     */
    Optional<ShopSettings> getSettings();

    /**
     * Saves or updates the single active shop settings record.
     * If no record exists, inserts setting_id 1; otherwise updates existing row.
     *
     * @param settings The shop settings to persist.
     * @return Persisted ShopSettings.
     */
    ShopSettings saveOrUpdate(ShopSettings settings);
}

