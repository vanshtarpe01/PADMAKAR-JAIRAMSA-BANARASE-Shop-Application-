package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.ShopSettings;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of ShopSettingsDAO for MySQL `shop_settings` table.
 */
public class ShopSettingsDAOImpl implements ShopSettingsDAO {

    private static final Logger LOGGER = Logger.getLogger(ShopSettingsDAOImpl.class.getName());

    @Override
    public Optional<ShopSettings> getSettings() {
        String sql = "SELECT setting_id, shop_name, owner_name, shop_number, address, mobile, bill_prefix, language " +
                     "FROM shop_settings ORDER BY setting_id ASC LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return Optional.of(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to retrieve shop settings: " + e.getMessage(), e);
            throw new AppException("Database error loading shop settings", e);
        }
        return Optional.empty();
    }

    @Override
    public ShopSettings saveOrUpdate(ShopSettings settings) {
        if (settings == null) {
            throw new IllegalArgumentException("Shop settings cannot be null");
        }

        Optional<ShopSettings> existing = getSettings();
        if (existing.isPresent()) {
            // Update existing record
            Long targetId = existing.get().getSettingId();
            String sql = "UPDATE shop_settings SET shop_name = ?, owner_name = ?, shop_number = ?, " +
                         "address = ?, mobile = ?, bill_prefix = ?, language = ? WHERE setting_id = ?";
            try (Connection conn = DatabaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, settings.getShopName());
                ps.setString(2, settings.getOwnerName());
                ps.setString(3, settings.getShopNumber());
                ps.setString(4, settings.getAddress());
                ps.setString(5, settings.getMobile());
                ps.setString(6, settings.getBillPrefix());
                ps.setString(7, settings.getLanguage());
                ps.setLong(8, targetId);

                ps.executeUpdate();
                settings.setSettingId(targetId);
                LOGGER.info("Shop settings updated successfully for ID: " + targetId);
                return settings;
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "Failed to update shop settings: " + e.getMessage(), e);
                throw new AppException("Database error saving shop settings", e);
            }
        } else {
            // Insert single record
            String sql = "INSERT INTO shop_settings (shop_name, owner_name, shop_number, address, mobile, bill_prefix, language) " +
                         "VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = DatabaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, settings.getShopName());
                ps.setString(2, settings.getOwnerName());
                ps.setString(3, settings.getShopNumber());
                ps.setString(4, settings.getAddress());
                ps.setString(5, settings.getMobile());
                ps.setString(6, settings.getBillPrefix());
                ps.setString(7, settings.getLanguage());

                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        settings.setSettingId(keys.getLong(1));
                    }
                }
                LOGGER.info("Shop settings inserted successfully with ID: " + settings.getSettingId());
                return settings;
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "Failed to insert shop settings: " + e.getMessage(), e);
                throw new AppException("Database error inserting shop settings", e);
            }
        }
    }

    private ShopSettings mapRow(ResultSet rs) throws SQLException {
        Long settingId = rs.getLong("setting_id");
        String shopName = rs.getString("shop_name");
        String ownerName = rs.getString("owner_name");
        String shopNumber = rs.getString("shop_number");
        String address = rs.getString("address");
        String mobile = rs.getString("mobile");
        String billPrefix = rs.getString("bill_prefix");
        String language = rs.getString("language");

        return new ShopSettings(settingId, shopName, ownerName, shopNumber, address, mobile, billPrefix, language);
    }
}

