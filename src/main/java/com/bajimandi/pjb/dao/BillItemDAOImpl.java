package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.BillItem;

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
 * JDBC implementation of BillItemDAO for MySQL `bill_items` table.
 */
public class BillItemDAOImpl implements BillItemDAO {

    private static final Logger LOGGER = Logger.getLogger(BillItemDAOImpl.class.getName());

    @Override
    public List<BillItem> findByBillId(Long billId) {
        List<BillItem> items = new ArrayList<>();
        if (billId == null) {
            return items;
        }

        String sql = "SELECT bi.bill_item_id, bi.bill_id, bi.commodity_id, bi.bag_count, " +
                     "       bi.net_weight_kg, bi.rate_per_10kg, bi.line_total, " +
                     "       c.commodity_name, c.marathi_name, c.unit " +
                     "FROM bill_items bi " +
                     "LEFT JOIN commodities c ON bi.commodity_id = c.commodity_id " +
                     "WHERE bi.bill_id = ? " +
                     "ORDER BY bi.bill_item_id ASC";

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, billId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed to retrieve bill items for bill ID: " + billId, e);
            throw new AppException("Database error finding items for bill", e);
        }

        return items;
    }

    @Override
    public void saveAll(Connection conn, Long billId, List<BillItem> items) {
        if (conn == null) {
            throw new IllegalArgumentException("Database connection cannot be null");
        }
        if (billId == null || items == null || items.isEmpty()) {
            return;
        }

        String sql = "INSERT INTO bill_items (bill_id, commodity_id, bag_count, net_weight_kg, rate_per_10kg, line_total) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (BillItem item : items) {
                if (item != null && item.getCommodityId() != null) {
                    item.setBillId(billId);
                    ps.setLong(1, billId);
                    ps.setLong(2, item.getCommodityId());
                    ps.setInt(3, item.getBagCount());
                    ps.setBigDecimal(4, item.getNetWeightKg());
                    ps.setBigDecimal(5, item.getRatePer10kg());
                    ps.setBigDecimal(6, item.getLineTotal());

                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            item.setBillItemId(keys.getLong(1));
                        }
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed saving bill items for bill ID: " + billId, e);
            throw new AppException("Database error saving bill items: " + e.getMessage(), e);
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

        String sql = "DELETE FROM bill_items WHERE bill_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, billId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed deleting bill items for bill ID: " + billId, e);
            throw new AppException("Database error deleting bill items: " + e.getMessage(), e);
        }
    }

    private BillItem mapRow(ResultSet rs) throws SQLException {
        BillItem item = new BillItem();
        item.setBillItemId(rs.getLong("bill_item_id"));
        item.setBillId(rs.getLong("bill_id"));
        item.setCommodityId(rs.getLong("commodity_id"));
        item.setBagCount(rs.getInt("bag_count"));
        item.setNetWeightKg(rs.getBigDecimal("net_weight_kg"));
        item.setRatePer10kg(rs.getBigDecimal("rate_per_10kg"));
        item.setLineTotal(rs.getBigDecimal("line_total"));

        item.setCommodityName(rs.getString("commodity_name"));
        item.setCommodityLocalName(rs.getString("marathi_name"));
        item.setCommodityUnit(rs.getString("unit"));
        return item;
    }
}

