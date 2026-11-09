package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.Commodity;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of CommodityDao for MySQL `commodities` table.
 */
public class CommodityDaoImpl implements CommodityDao {

    private static final Logger LOGGER = Logger.getLogger(CommodityDaoImpl.class.getName());

    @Override
    public Optional<Commodity> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM commodities WHERE commodity_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding commodity by id: " + id, e);
            throw new AppException("Failed to retrieve commodity by ID", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<Commodity> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM commodities WHERE LOWER(TRIM(commodity_name)) = LOWER(TRIM(?))";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding commodity by name: " + name, e);
            throw new AppException("Failed to retrieve commodity by name", e);
        }
        return Optional.empty();
    }

    @Override
    public List<Commodity> findAll() {
        return search(null, "ALL", "NAME");
    }

    @Override
    public List<Commodity> findAllActive() {
        return search(null, "ACTIVE", "NAME");
    }

    @Override
    public List<Commodity> search(String query, String statusFilter, String sortBy) {
        List<Commodity> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM commodities WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append("AND status = ? ");
            params.add(statusFilter.toUpperCase().trim());
        }

        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim() + "%";
            sql.append("AND (commodity_name LIKE ? OR marathi_name LIKE ? OR CAST(commodity_id AS CHAR) = ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(query.trim());
        }

        if ("NEWEST".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY commodity_id DESC");
        } else {
            sql.append("ORDER BY commodity_name ASC");
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error searching commodities", e);
            throw new AppException("Failed searching commodities", e);
        }
        return list;
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        if (name == null || name.isBlank()) {
            return false;
        }
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM commodities WHERE LOWER(TRIM(commodity_name)) = LOWER(TRIM(?)) ");
        if (excludeId != null) {
            sql.append("AND commodity_id != ?");
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setString(1, name.trim());
            if (excludeId != null) {
                ps.setLong(2, excludeId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking duplicate commodity name: " + name, e);
        }
        return false;
    }

    @Override
    public boolean isCommodityInUse(Long commodityId) {
        if (commodityId == null) {
            return false;
        }
        String sql = "SELECT (" +
                     "    (SELECT COUNT(*) FROM bill_items WHERE commodity_id = ?) + " +
                     "    (SELECT COUNT(*) FROM customer_sale_items WHERE commodity_id = ?)" +
                     ") AS total_usage";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, commodityId);
            ps.setLong(2, commodityId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("total_usage") > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking commodity usage: " + commodityId, e);
        }
        return false;
    }

    @Override
    public Commodity save(Commodity commodity) {
        String sql = "INSERT INTO commodities (commodity_name, marathi_name, unit, description, status) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, commodity.getName() != null ? commodity.getName().trim() : "");
            ps.setString(2, commodity.getMarathiName() != null && !commodity.getMarathiName().isBlank() ? commodity.getMarathiName().trim() : null);
            ps.setString(3, commodity.getUnit() != null ? commodity.getUnit().toUpperCase().trim() : "KG");
            ps.setString(4, commodity.getDescription() != null && !commodity.getDescription().isBlank() ? commodity.getDescription().trim() : null);
            ps.setString(5, commodity.getStatus() != null ? commodity.getStatus() : "ACTIVE");

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        commodity.setId(keys.getLong(1));
                    }
                }
            }
            return commodity;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error saving commodity: " + commodity.getName(), e);
            throw new AppException("Failed to save commodity: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(Commodity commodity) {
        if (commodity.getId() == null) {
            throw new IllegalArgumentException("Cannot update commodity without ID");
        }

        String sql = "UPDATE commodities SET commodity_name = ?, marathi_name = ?, unit = ?, description = ?, status = ? " +
                     "WHERE commodity_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, commodity.getName() != null ? commodity.getName().trim() : "");
            ps.setString(2, commodity.getMarathiName() != null && !commodity.getMarathiName().isBlank() ? commodity.getMarathiName().trim() : null);
            ps.setString(3, commodity.getUnit() != null ? commodity.getUnit().toUpperCase().trim() : "KG");
            ps.setString(4, commodity.getDescription() != null && !commodity.getDescription().isBlank() ? commodity.getDescription().trim() : null);
            ps.setString(5, commodity.getStatus() != null ? commodity.getStatus() : "ACTIVE");
            ps.setLong(6, commodity.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating commodity: " + commodity.getId(), e);
            throw new AppException("Failed to update commodity", e);
        }
    }

    @Override
    public boolean updateStatus(Long commodityId, String status) {
        if (commodityId == null) {
            return false;
        }
        String sql = "UPDATE commodities SET status = ? WHERE commodity_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status != null ? status.toUpperCase() : "ACTIVE");
            ps.setLong(2, commodityId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating commodity status: " + commodityId, e);
            throw new AppException("Failed to update commodity status", e);
        }
    }

    @Override
    public boolean softDelete(Long id) {
        return updateStatus(id, "INACTIVE");
    }

    @Override
    public boolean delete(Long commodityId) {
        if (commodityId == null) {
            return false;
        }
        if (isCommodityInUse(commodityId)) {
            throw new IllegalStateException("Cannot delete commodity: it is in use by existing bills or customer sales.");
        }
        String sql = "DELETE FROM commodities WHERE commodity_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, commodityId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error deleting commodity: " + commodityId, e);
            throw new AppException("Failed to delete commodity", e);
        }
    }

    private Commodity mapRow(ResultSet rs) throws SQLException {
        Commodity c = new Commodity();
        c.setId(rs.getLong("commodity_id"));
        c.setName(rs.getString("commodity_name"));
        c.setMarathiName(rs.getString("marathi_name"));
        c.setUnit(rs.getString("unit"));
        c.setDescription(rs.getString("description"));
        c.setStatus(rs.getString("status"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            c.setCreatedAt(created.toLocalDateTime());
        }
        return c;
    }
}
