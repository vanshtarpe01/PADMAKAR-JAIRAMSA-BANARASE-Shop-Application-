package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.ExpenseCategory;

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
 * JDBC implementation of ExpenseCategoryDao for MySQL `expense_categories` table.
 */
public class ExpenseCategoryDaoImpl implements ExpenseCategoryDao {

    private static final Logger LOGGER = Logger.getLogger(ExpenseCategoryDaoImpl.class.getName());

    @Override
    public Optional<ExpenseCategory> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM expense_categories WHERE expense_category_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding expense category by id: " + id, e);
            throw new AppException("Failed to retrieve expense category by ID", e);
        }
        return Optional.empty();
    }

    @Override
    public Optional<ExpenseCategory> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM expense_categories WHERE LOWER(TRIM(category_name)) = LOWER(TRIM(?))";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error finding expense category by name: " + name, e);
            throw new AppException("Failed to retrieve expense category by name", e);
        }
        return Optional.empty();
    }

    @Override
    public List<ExpenseCategory> findAll() {
        return search(null, "ALL", "NAME");
    }

    @Override
    public List<ExpenseCategory> findAllActive() {
        return search(null, "ACTIVE", "NAME");
    }

    @Override
    public List<ExpenseCategory> search(String query, String statusFilter, String sortBy) {
        List<ExpenseCategory> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM expense_categories WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            sql.append("AND status = ? ");
            params.add(statusFilter.toUpperCase().trim());
        }

        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim() + "%";
            sql.append("AND (category_name LIKE ? OR marathi_name LIKE ? OR CAST(expense_category_id AS CHAR) = ?) ");
            params.add(pattern);
            params.add(pattern);
            params.add(query.trim());
        }

        if ("NEWEST".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY expense_category_id DESC");
        } else {
            sql.append("ORDER BY category_name ASC");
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
            LOGGER.log(Level.SEVERE, "Error searching expense categories", e);
            throw new AppException("Failed searching expense categories", e);
        }
        return list;
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        if (name == null || name.isBlank()) {
            return false;
        }
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM expense_categories WHERE LOWER(TRIM(category_name)) = LOWER(TRIM(?)) ");
        if (excludeId != null) {
            sql.append("AND expense_category_id != ?");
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
            LOGGER.log(Level.WARNING, "Error checking duplicate expense category name: " + name, e);
        }
        return false;
    }

    @Override
    public boolean isExpenseCategoryInUse(Long categoryId) {
        if (categoryId == null) {
            return false;
        }
        String sql = "SELECT COUNT(*) FROM bill_expenses WHERE expense_category_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Error checking expense category usage: " + categoryId, e);
        }
        return false;
    }

    @Override
    public ExpenseCategory save(ExpenseCategory category) {
        String sql = "INSERT INTO expense_categories (category_name, marathi_name, description, status) " +
                     "VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, category.getCategoryName() != null ? category.getCategoryName().trim() : "");
            ps.setString(2, category.getMarathiName() != null && !category.getMarathiName().isBlank() ? category.getMarathiName().trim() : null);
            ps.setString(3, category.getDescription() != null && !category.getDescription().isBlank() ? category.getDescription().trim() : null);
            ps.setString(4, category.getStatus() != null ? category.getStatus() : "ACTIVE");

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        category.setId(keys.getLong(1));
                    }
                }
            }
            return category;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error saving expense category: " + category.getCategoryName(), e);
            throw new AppException("Failed to save expense category: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean update(ExpenseCategory category) {
        if (category.getId() == null) {
            throw new IllegalArgumentException("Cannot update expense category without ID");
        }

        String sql = "UPDATE expense_categories SET category_name = ?, marathi_name = ?, description = ?, status = ? " +
                     "WHERE expense_category_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, category.getCategoryName() != null ? category.getCategoryName().trim() : "");
            ps.setString(2, category.getMarathiName() != null && !category.getMarathiName().isBlank() ? category.getMarathiName().trim() : null);
            ps.setString(3, category.getDescription() != null && !category.getDescription().isBlank() ? category.getDescription().trim() : null);
            ps.setString(4, category.getStatus() != null ? category.getStatus() : "ACTIVE");
            ps.setLong(5, category.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating expense category: " + category.getId(), e);
            throw new AppException("Failed to update expense category", e);
        }
    }

    @Override
    public boolean updateStatus(Long categoryId, String status) {
        if (categoryId == null) {
            return false;
        }
        String sql = "UPDATE expense_categories SET status = ? WHERE expense_category_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status != null ? status.toUpperCase() : "ACTIVE");
            ps.setLong(2, categoryId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating expense category status: " + categoryId, e);
            throw new AppException("Failed to update expense category status", e);
        }
    }

    @Override
    public boolean delete(Long categoryId) {
        if (categoryId == null) {
            return false;
        }
        if (isExpenseCategoryInUse(categoryId)) {
            throw new IllegalStateException("Cannot delete expense category: it is in use by existing mandi bills.");
        }
        String sql = "DELETE FROM expense_categories WHERE expense_category_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categoryId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error deleting expense category: " + categoryId, e);
            throw new AppException("Failed to delete expense category", e);
        }
    }

    private ExpenseCategory mapRow(ResultSet rs) throws SQLException {
        ExpenseCategory ec = new ExpenseCategory();
        ec.setId(rs.getLong("expense_category_id"));
        ec.setCategoryName(rs.getString("category_name"));
        ec.setMarathiName(rs.getString("marathi_name"));
        ec.setDescription(rs.getString("description"));
        ec.setStatus(rs.getString("status"));

        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            ec.setCreatedAt(created.toLocalDateTime());
        }
        return ec;
    }
}

