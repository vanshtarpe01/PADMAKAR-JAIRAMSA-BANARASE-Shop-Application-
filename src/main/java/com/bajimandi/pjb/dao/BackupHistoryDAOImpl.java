package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.BackupHistory;
import com.bajimandi.pjb.model.BackupStatus;
import com.bajimandi.pjb.model.BackupType;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of BackupHistoryDAO for the `backup_history` table.
 */
public class BackupHistoryDAOImpl implements BackupHistoryDAO {

    private static final Logger LOGGER = Logger.getLogger(BackupHistoryDAOImpl.class.getName());

    private static final String SELECT_BASE =
            "SELECT backup_id, filename, file_path, file_size, backup_type, status, " +
            "       created_at, verification_date, checksum_sha256, encryption_algo, " +
            "       error_details, duration_ms " +
            "FROM backup_history ";

    @Override
    public BackupHistory save(BackupHistory history) {
        if (history == null) {
            throw new IllegalArgumentException("BackupHistory cannot be null");
        }

        String sql = "INSERT INTO backup_history (filename, file_path, file_size, backup_type, status, " +
                     "created_at, verification_date, checksum_sha256, encryption_algo, error_details, duration_ms) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, history.getFilename());
            ps.setString(2, history.getFilePath());
            ps.setLong(3, history.getFileSize() != null ? history.getFileSize() : 0L);
            ps.setString(4, history.getBackupType() != null ? history.getBackupType().name() : BackupType.MANUAL.name());
            ps.setString(5, history.getStatus() != null ? history.getStatus().name() : BackupStatus.SUCCESS.name());
            ps.setTimestamp(6, history.getCreatedAt() != null ? Timestamp.valueOf(history.getCreatedAt()) : Timestamp.valueOf(LocalDateTime.now()));
            if (history.getVerificationDate() != null) {
                ps.setTimestamp(7, Timestamp.valueOf(history.getVerificationDate()));
            } else {
                ps.setNull(7, Types.TIMESTAMP);
            }
            ps.setString(8, history.getChecksumSha256());
            ps.setString(9, history.getEncryptionAlgo() != null ? history.getEncryptionAlgo() : "AES-256-GCM");
            ps.setString(10, history.getErrorDetails());
            ps.setLong(11, history.getDurationMs() != null ? history.getDurationMs() : 0L);

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        history.setBackupId(keys.getLong(1));
                    }
                }
            }
            LOGGER.info("Saved backup history record: " + history.getFilename() + " (ID: " + history.getBackupId() + ")");
            return history;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to save backup history: " + history.getFilename(), e);
            throw new AppException("Failed to record backup history in database", e);
        }
    }

    @Override
    public boolean update(BackupHistory history) {
        if (history == null || history.getBackupId() == null) {
            return false;
        }

        String sql = "UPDATE backup_history SET filename = ?, file_path = ?, file_size = ?, " +
                     "backup_type = ?, status = ?, verification_date = ?, checksum_sha256 = ?, " +
                     "error_details = ?, duration_ms = ? WHERE backup_id = ?";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, history.getFilename());
            ps.setString(2, history.getFilePath());
            ps.setLong(3, history.getFileSize() != null ? history.getFileSize() : 0L);
            ps.setString(4, history.getBackupType() != null ? history.getBackupType().name() : BackupType.MANUAL.name());
            ps.setString(5, history.getStatus() != null ? history.getStatus().name() : BackupStatus.SUCCESS.name());
            if (history.getVerificationDate() != null) {
                ps.setTimestamp(6, Timestamp.valueOf(history.getVerificationDate()));
            } else {
                ps.setNull(6, Types.TIMESTAMP);
            }
            ps.setString(7, history.getChecksumSha256());
            ps.setString(8, history.getErrorDetails());
            ps.setLong(9, history.getDurationMs() != null ? history.getDurationMs() : 0L);
            ps.setLong(10, history.getBackupId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to update backup history ID: " + history.getBackupId(), e);
            throw new AppException("Failed to update backup history in database", e);
        }
    }

    @Override
    public Optional<BackupHistory> findById(Long backupId) {
        if (backupId == null) {
            return Optional.empty();
        }
        String sql = SELECT_BASE + "WHERE backup_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, backupId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding backup history by ID: " + backupId, e);
            throw new AppException("Database error finding backup history", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<BackupHistory> findByFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return Optional.empty();
        }
        String sql = SELECT_BASE + "WHERE filename = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, filename.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding backup history by filename: " + filename, e);
            throw new AppException("Database error finding backup history", e);
        }
        return Optional.empty();
    }

    @Override
    public List<BackupHistory> findAll() {
        String sql = SELECT_BASE + "ORDER BY created_at DESC, backup_id DESC";
        List<BackupHistory> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error fetching all backup histories", e);
            throw new AppException("Failed to retrieve backup history", e);
        }
        return list;
    }

    @Override
    public Optional<BackupHistory> findLatestSuccessful() {
        String sql = SELECT_BASE + "WHERE status IN ('SUCCESS', 'VERIFIED') ORDER BY created_at DESC, backup_id DESC LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return Optional.of(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding latest successful backup", e);
            throw new AppException("Failed to retrieve latest successful backup", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<BackupHistory> findLatestVerified() {
        String sql = SELECT_BASE + "WHERE status = 'VERIFIED' ORDER BY created_at DESC, backup_id DESC LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return Optional.of(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding latest verified backup", e);
            throw new AppException("Failed to retrieve latest verified backup", e);
        }
        return Optional.empty();
    }

    @Override
    public boolean deleteById(Long backupId) {
        if (backupId == null) {
            return false;
        }
        String sql = "DELETE FROM backup_history WHERE backup_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, backupId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error deleting backup history ID: " + backupId, e);
            throw new AppException("Failed to delete backup history", e);
        }
    }

    @Override
    public boolean deleteByFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return false;
        }
        String sql = "DELETE FROM backup_history WHERE filename = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, filename.trim());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error deleting backup history by filename: " + filename, e);
            throw new AppException("Failed to delete backup history", e);
        }
    }

    @Override
    public int countTotal() {
        String sql = "SELECT COUNT(*) FROM backup_history";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error counting backup records", e);
            throw new AppException("Failed to count backup history records", e);
        }
        return 0;
    }

    @Override
    public long getTotalStorageBytes() {
        String sql = "SELECT COALESCE(SUM(file_size), 0) FROM backup_history";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error calculating total backup storage", e);
            throw new AppException("Failed to calculate total backup storage", e);
        }
        return 0L;
    }

    private BackupHistory mapRow(ResultSet rs) throws SQLException {
        BackupHistory h = new BackupHistory();
        h.setBackupId(rs.getLong("backup_id"));
        h.setFilename(rs.getString("filename"));
        h.setFilePath(rs.getString("file_path"));
        h.setFileSize(rs.getLong("file_size"));
        h.setBackupType(BackupType.fromString(rs.getString("backup_type")));
        h.setStatus(BackupStatus.fromString(rs.getString("status")));

        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) {
            h.setCreatedAt(createdTs.toLocalDateTime());
        }

        Timestamp verifiedTs = rs.getTimestamp("verification_date");
        if (verifiedTs != null) {
            h.setVerificationDate(verifiedTs.toLocalDateTime());
        }

        h.setChecksumSha256(rs.getString("checksum_sha256"));
        h.setEncryptionAlgo(rs.getString("encryption_algo"));
        h.setErrorDetails(rs.getString("error_details"));
        h.setDurationMs(rs.getLong("duration_ms"));
        return h;
    }
}

