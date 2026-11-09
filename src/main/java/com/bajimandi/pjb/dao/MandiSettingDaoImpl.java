package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MandiSettingDaoImpl implements MandiSettingDao {

    private static final Logger LOGGER = Logger.getLogger(MandiSettingDaoImpl.class.getName());

    @Override
    public Optional<String> getSettingValue(String key) {
        String sql = "SELECT setting_value FROM mandi_settings WHERE setting_key = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.ofNullable(rs.getString("setting_value"));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error fetching setting: " + key, e);
            throw new AppException("Failed to retrieve setting: " + key, e);
        }
        return Optional.empty();
    }

    @Override
    public Map<String, String> getAllSettings() {
        String sql = "SELECT setting_key, setting_value FROM mandi_settings";
        Map<String, String> map = new HashMap<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("setting_key"), rs.getString("setting_value"));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error fetching all mandi settings", e);
            throw new AppException("Failed to load settings", e);
        }
        return map;
    }

    @Override
    public boolean saveOrUpdate(String key, String value, String description) {
        String sql = "INSERT INTO mandi_settings (setting_key, setting_value, description) VALUES (?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value), description = VALUES(description)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.setString(3, description);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error saving setting: " + key, e);
            throw new AppException("Failed to save setting: " + key, e);
        }
    }

    @Override
    public BigDecimal getCommissionPercent() {
        return getSettingValue("rates.commission.percent")
                .map(v -> parseBigDecimal(v, new BigDecimal("6.00")))
                .orElse(new BigDecimal("6.00"));
    }

    @Override
    public BigDecimal getHamaliRatePerBag() {
        return getSettingValue("rates.hamali.per_bag")
                .map(v -> parseBigDecimal(v, new BigDecimal("5.00")))
                .orElse(new BigDecimal("5.00"));
    }

    @Override
    public BigDecimal getTolaiRatePerBag() {
        return getSettingValue("rates.tolai.per_bag")
                .map(v -> parseBigDecimal(v, new BigDecimal("2.00")))
                .orElse(new BigDecimal("2.00"));
    }

    @Override
    public String getShopName() {
        return getSettingValue("shop.name").orElse("Padmakar Jairamsa Banarase");
    }

    @Override
    public String getMandiName() {
        return getSettingValue("shop.mandi_name").orElse("Krishi Utpanna Bajar Samiti");
    }

    private static BigDecimal parseBigDecimal(String str, BigDecimal fallback) {
        if (str == null || str.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(str.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

