package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.CommodityCategory;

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
 * JDBC implementation of CommodityCategoryDAO for MySQL `commodity_categories` table.
 */
public class CommodityCategoryDAOImpl implements CommodityCategoryDAO {

    private static final Logger LOGGER = Logger.getLogger(CommodityCategoryDAOImpl.class.getName());

    @Override
    public Optional<CommodityCategory> findById(Long categoryId) {
        if (categoryId == null) return Optional.empty();

        String sql = """
            SELECT cat.category_id, cat.commodity_id, cat.category_name, cat.marathi_name,
                   cat.description, cat.status, cat.created_at, c.commodity_name
            FROM commodity_categories cat
            LEFT JOIN commodities c ON cat.commodity_id = c.commodity_id
            WHERE cat.category_id = ?
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding commodity category by ID: " + categoryId, e);
            throw new AppException("Database error finding commodity category", e);
        }
        return Optional.empty();
    }

    @Override
    public List<CommodityCategory> findByCommodityId(Long commodityId, boolean activeOnly) {
        List<CommodityCategory> list = new ArrayList<>();
        if (commodityId == null) return list;

        StringBuilder sql = new StringBuilder("""
            SELECT cat.category_id, cat.commodity_id, cat.category_name, cat.marathi_name,
                   cat.description, cat.status, cat.created_at, c.commodity_name
            FROM commodity_categories cat
            LEFT JOIN commodities c ON cat.commodity_id = c.commodity_id
            WHERE cat.commodity_id = ?
        """);

        if (activeOnly) {
            sql.append(" AND cat.status = 'ACTIVE' ");
        }
        sql.append(" ORDER BY cat.category_name ASC");

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            ps.setLong(1, commodityId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding categories for commodity ID: " + commodityId, e);
            throw new AppException("Database error retrieving commodity categories", e);
        }
        return list;
    }

    @Override
    public List<CommodityCategory> findAll(String search, Long commodityId, String status) {
        List<CommodityCategory> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
            SELECT cat.category_id, cat.commodity_id, cat.category_name, cat.marathi_name,
                   cat.description, cat.status, cat.created_at, c.commodity_name
            FROM commodity_categories cat
            LEFT JOIN commodities c ON cat.commodity_id = c.commodity_id
            WHERE 1=1
        """);

        List<Object> params = new ArrayList<>();

        if (commodityId != null) {
            sql.append(" AND cat.commodity_id = ?");
            params.add(commodityId);
        }

        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append(" AND cat.status = ?");
            params.add(status.toUpperCase().trim());
        }

        if (search != null && !search.isBlank()) {
            sql.append(" AND (cat.category_name LIKE ? OR cat.marathi_name LIKE ? OR c.commodity_name LIKE ?)");
            String term = "%" + search.trim() + "%";
            params.add(term);
            params.add(term);
            params.add(term);
        }

        sql.append(" ORDER BY c.commodity_name ASC, cat.category_name ASC");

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
            LOGGER.log(Level.SEVERE, "Failed querying commodity categories: " + search, e);
            throw new AppException("Database error searching commodity categories", e);
        }
        return list;
    }

    @Override
    public CommodityCategory create(CommodityCategory category) {
        if (category == null || category.getCommodityId() == null || category.getCategoryName() == null) {
            throw new IllegalArgumentException("Commodity ID and Category Name are required");
        }

        String sql = """
            INSERT INTO commodity_categories (commodity_id, category_name, marathi_name, description, status)
            VALUES (?, ?, ?, ?, ?)
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, category.getCommodityId());
            ps.setString(2, category.getCategoryName().trim());
            ps.setString(3, category.getMarathiName());
            ps.setString(4, category.getDescription());
            ps.setString(5, category.getStatus() != null ? category.getStatus().toUpperCase() : "ACTIVE");

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    category.setCategoryId(rs.getLong(1));
                }
            }
            return category;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed inserting commodity category: " + category.getCategoryName(), e);
            throw new AppException("Database error creating category: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(CommodityCategory category) {
        if (category == null || category.getCategoryId() == null) {
            throw new IllegalArgumentException("Cannot update category without ID");
        }

        String sql = """
            UPDATE commodity_categories
            SET commodity_id = ?, category_name = ?, marathi_name = ?, description = ?, status = ?
            WHERE category_id = ?
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, category.getCommodityId());
            ps.setString(2, category.getCategoryName().trim());
            ps.setString(3, category.getMarathiName());
            ps.setString(4, category.getDescription());
            ps.setString(5, category.getStatus() != null ? category.getStatus().toUpperCase() : "ACTIVE");
            ps.setLong(6, category.getCategoryId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed updating commodity category ID: " + category.getCategoryId(), e);
            throw new AppException("Database error updating category: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateStatus(Long categoryId, String status) {
        if (categoryId == null) return false;

        String sql = "UPDATE commodity_categories SET status = ? WHERE category_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status != null ? status.toUpperCase() : "ACTIVE");
            ps.setLong(2, categoryId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed updating status for category ID: " + categoryId, e);
            throw new AppException("Database error updating category status", e);
        }
    }

    @Override
    public boolean isCategoryInUse(Long categoryId) {
        if (categoryId == null) return false;

        String sql = """
            SELECT (
                (SELECT COUNT(*) FROM bill_items WHERE category_id = ?) +
                (SELECT COUNT(*) FROM customer_sale_items WHERE category_id = ?)
            ) AS usage_count
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, categoryId);
            ps.setLong(2, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("usage_count") > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed checking usage for category ID: " + categoryId, e);
        }
        return false;
    }

    @Override
    public boolean existsByName(Long commodityId, String categoryName, Long excludeCategoryId) {
        if (commodityId == null || categoryName == null || categoryName.isBlank()) {
            return false;
        }

        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM commodity_categories WHERE commodity_id = ? AND LOWER(category_name) = ?");
        if (excludeCategoryId != null) {
            sql.append(" AND category_id != ?");
        }

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            ps.setLong(1, commodityId);
            ps.setString(2, categoryName.trim().toLowerCase());
            if (excludeCategoryId != null) {
                ps.setLong(3, excludeCategoryId);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Failed checking duplicate category name: " + categoryName, e);
        }
        return false;
    }

    private CommodityCategory mapRow(ResultSet rs) throws SQLException {
        CommodityCategory cat = new CommodityCategory();
        cat.setCategoryId(rs.getLong("category_id"));
        cat.setCommodityId(rs.getLong("commodity_id"));
        cat.setCategoryName(rs.getString("category_name"));
        cat.setMarathiName(rs.getString("marathi_name"));
        cat.setDescription(rs.getString("description"));
        cat.setStatus(rs.getString("status"));
        cat.setCommodityName(rs.getString("commodity_name"));

        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            cat.setCreatedAt(ts.toLocalDateTime());
        }
        return cat;
    }
}

