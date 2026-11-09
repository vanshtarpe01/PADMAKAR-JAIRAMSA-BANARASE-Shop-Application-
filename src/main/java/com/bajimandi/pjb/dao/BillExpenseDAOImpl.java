package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.BillExpense;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation of BillExpenseDAO for MySQL `bill_expenses` table.
 */
public class BillExpenseDAOImpl implements BillExpenseDAO {

    private static final Logger LOGGER = Logger.getLogger(BillExpenseDAOImpl.class.getName());

    @Override
    public List<BillExpense> findByBillId(Long billId) {
        List<BillExpense> expenses = new ArrayList<>();
        if (billId == null) {
            return expenses;
        }

        String sql = "SELECT be.bill_expense_id, be.bill_id, be.expense_category_id, be.amount, be.description, " +
                     "       ec.category_name, ec.marathi_name " +
                     "FROM bill_expenses be " +
                     "LEFT JOIN expense_categories ec ON be.expense_category_id = ec.expense_category_id " +
                     "WHERE be.bill_id = ? " +
                     "ORDER BY be.bill_expense_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    expenses.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to retrieve bill expenses for bill ID: " + billId, e);
            throw new AppException("Database error finding expenses for bill", e);
        }

        return expenses;
    }

    @Override
    public void saveAll(Connection conn, Long billId, List<BillExpense> expenses) {
        if (conn == null) {
            throw new IllegalArgumentException("Database connection cannot be null");
        }
        if (billId == null || expenses == null || expenses.isEmpty()) {
            return;
        }

        String sql = "INSERT INTO bill_expenses (bill_id, expense_category_id, amount, description) " +
                     "VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (BillExpense exp : expenses) {
                if (exp != null && exp.getExpenseCategoryId() != null) {
                    exp.setBillId(billId);
                    ps.setLong(1, billId);
                    ps.setLong(2, exp.getExpenseCategoryId());
                    ps.setBigDecimal(3, exp.getAmount());
                    ps.setString(4, exp.getDescription() != null && !exp.getDescription().isBlank() ? exp.getDescription().trim() : null);

                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            exp.setBillExpenseId(keys.getLong(1));
                        }
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed saving bill expenses for bill ID: " + billId, e);
            throw new AppException("Database error saving bill expenses: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteByBillId(Connection conn, Long billId) {
        if (conn == null) {
            throw new IllegalArgumentException("Database connection cannot be null");
        }
        if (billId == null) {
            return;
        }

        String sql = "DELETE FROM bill_expenses WHERE bill_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, billId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed deleting bill expenses for bill ID: " + billId, e);
            throw new AppException("Database error deleting bill expenses: " + e.getMessage(), e);
        }
    }

    private BillExpense mapRow(ResultSet rs) throws SQLException {
        BillExpense exp = new BillExpense();
        exp.setBillExpenseId(rs.getLong("bill_expense_id"));
        exp.setBillId(rs.getLong("bill_id"));
        exp.setExpenseCategoryId(rs.getLong("expense_category_id"));
        exp.setAmount(rs.getBigDecimal("amount"));
        exp.setDescription(rs.getString("description"));

        exp.setCategoryName(rs.getString("category_name"));
        exp.setCategoryMarathiName(rs.getString("marathi_name"));
        return exp;
    }
}

