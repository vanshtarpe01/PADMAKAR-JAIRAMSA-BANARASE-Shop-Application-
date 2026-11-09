package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.AppUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of AppUserDAO for MySQL `app_users` table.
 */
public class AppUserDAOImpl implements AppUserDAO {

    private static final Logger LOGGER = Logger.getLogger(AppUserDAOImpl.class.getName());

    @Override
    public boolean hasAnyUser() {
        String sql = "SELECT COUNT(*) FROM app_users";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1146) {
                LOGGER.warning("Table 'app_users' does not exist yet. Initial setup required.");
                return false;
            }
            LOGGER.log(Level.SEVERE, "Failed to check if users exist: " + e.getMessage(), e);
            throw new AppException("Database error checking user accounts", e);
        }
        return false;
    }

    @Override
    public int getUserCount() {
        String sql = "SELECT COUNT(*) FROM app_users";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1146) {
                return 0;
            }
            LOGGER.log(Level.SEVERE, "Failed to query user count: " + e.getMessage(), e);
            throw new AppException("Database error reading user count", e);
        }
        return 0;
    }

    @Override
    public Optional<AppUser> findById(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        String sql = "SELECT user_id, username, password_hash, created_at, updated_at FROM app_users WHERE user_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to find user by ID: " + userId, e);
            throw new AppException("Database error finding user", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<AppUser> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT user_id, username, password_hash, created_at, updated_at FROM app_users WHERE username = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            if (e.getErrorCode() == 1146) {
                LOGGER.warning("Table 'app_users' does not exist yet: " + e.getMessage());
                throw new AppException("Database tables not initialized. Please configure owner account or run database setup scripts.", e);
            }
            LOGGER.log(Level.SEVERE, "Failed to find user by username: " + username, e);
            throw new AppException("Database error finding user by username", e);
        }
        return Optional.empty();
    }

    @Override
    public AppUser create(AppUser user) {
        if (user == null || user.getUsername() == null || user.getPasswordHash() == null) {
            throw new IllegalArgumentException("User username and password hash are required");
        }
        String sql = "INSERT INTO app_users (username, password_hash, created_at, updated_at) VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername().trim());
            ps.setString(2, user.getPasswordHash());

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new AppException("Failed to insert user, no rows affected");
            }

            try (ResultSet generatedKeys = ps.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    user.setUserId(generatedKeys.getLong(1));
                    user.setCreatedAt(LocalDateTime.now());
                    user.setUpdatedAt(LocalDateTime.now());
                } else {
                    throw new AppException("Creating user failed, no ID obtained.");
                }
            }
            LOGGER.info("Successfully created owner user account with ID: " + user.getUserId());
            return user;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to create user account: " + e.getMessage(), e);
            throw new AppException("Database error creating user account", e);
        }
    }

    @Override
    public boolean updatePassword(Long userId, String newPasswordHash) {
        if (userId == null || newPasswordHash == null || newPasswordHash.isBlank()) {
            throw new IllegalArgumentException("User ID and new password hash must not be null or blank");
        }
        String sql = "UPDATE app_users SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newPasswordHash);
            ps.setLong(2, userId);

            int updated = ps.executeUpdate();
            LOGGER.info("Password hash updated for user ID: " + userId + " (success: " + (updated > 0) + ")");
            return updated > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to update user password for user ID " + userId + ": " + e.getMessage(), e);
            throw new AppException("Database error updating password", e);
        }
    }

    private AppUser mapRow(ResultSet rs) throws SQLException {
        long userId = rs.getLong("user_id");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");

        Timestamp createdTs = rs.getTimestamp("created_at");
        LocalDateTime createdAt = (createdTs != null) ? createdTs.toLocalDateTime() : null;

        Timestamp updatedTs = rs.getTimestamp("updated_at");
        LocalDateTime updatedAt = (updatedTs != null) ? updatedTs.toLocalDateTime() : null;

        return new AppUser(userId, username, passwordHash, createdAt, updatedAt);
    }
}

