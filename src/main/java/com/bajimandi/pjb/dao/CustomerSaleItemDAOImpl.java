package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.model.CustomerSaleItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC implementation for `customer_sale_items`.
 */
public class CustomerSaleItemDAOImpl implements CustomerSaleItemDAO {

    private static final Logger LOGGER = Logger.getLogger(CustomerSaleItemDAOImpl.class.getName());

    @Override
    public List<CustomerSaleItem> findBySaleId(Long saleId) {
        List<CustomerSaleItem> items = new ArrayList<>();
        if (saleId == null) return items;

        String sql = """
            SELECT csi.sale_item_id, csi.sale_id, csi.commodity_id, csi.category_id,
                   COALESCE(csi.category_name, cat.category_name) AS category_name,
                   COALESCE(csi.category_marathi_name, cat.marathi_name) AS category_marathi_name,
                   csi.bag_count, csi.quantity_kg, csi.rate_per_10kg, csi.rate_unit, csi.line_total,
                   c.commodity_name, c.marathi_name
            FROM customer_sale_items csi
            LEFT JOIN commodities c ON csi.commodity_id = c.commodity_id
            LEFT JOIN commodity_categories cat ON csi.category_id = cat.category_id
            WHERE csi.sale_id = ?
            ORDER BY csi.sale_item_id ASC
        """;

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CustomerSaleItem item = new CustomerSaleItem();
                    item.setSaleItemId(rs.getLong("sale_item_id"));
                    item.setSaleId(rs.getLong("sale_id"));
                    item.setCommodityId(rs.getLong("commodity_id"));
                    long catId = rs.getLong("category_id");
                    item.setCategoryId(rs.wasNull() ? null : catId);
                    item.setCategoryName(rs.getString("category_name"));
                    item.setCategoryMarathiName(rs.getString("category_marathi_name"));
                    item.setCommodityName(rs.getString("commodity_name"));
                    item.setCommodityLocalName(rs.getString("marathi_name"));
                    item.setBagCount(rs.getInt("bag_count"));
                    item.setQuantityKg(rs.getBigDecimal("quantity_kg"));
                    item.setRatePer10Kg(rs.getBigDecimal("rate_per_10kg"));
                    item.setRateUnit(rs.getString("rate_unit"));
                    item.setLineTotal(rs.getBigDecimal("line_total"));
                    items.add(item);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Failed finding customer sale items for saleId: " + saleId, e);
        }
        return items;
    }

    @Override
    public void saveAll(Connection conn, Long saleId, List<CustomerSaleItem> items) throws SQLException {
        if (items == null || items.isEmpty()) return;

        String sql = """
            INSERT INTO customer_sale_items (sale_id, commodity_id, category_id, category_name, category_marathi_name, bag_count, quantity_kg, rate_per_10kg, rate_unit, line_total)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (CustomerSaleItem item : items) {
                ps.setLong(1, saleId);
                ps.setLong(2, item.getCommodityId());
                if (item.getCategoryId() != null) {
                    ps.setLong(3, item.getCategoryId());
                } else {
                    ps.setNull(3, java.sql.Types.BIGINT);
                }
                ps.setString(4, item.getCategoryName());
                ps.setString(5, item.getCategoryMarathiName());
                ps.setInt(6, item.getBagCount());
                ps.setBigDecimal(7, item.getQuantityKg());
                ps.setBigDecimal(8, item.getRatePer10Kg());
                ps.setString(9, item.getRateUnit());
                ps.setBigDecimal(10, item.getLineTotal());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    @Override
    public void deleteBySaleId(Connection conn, Long saleId) throws SQLException {
        if (saleId == null) return;

        String sql = "DELETE FROM customer_sale_items WHERE sale_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, saleId);
            ps.executeUpdate();
        }
    }
}

