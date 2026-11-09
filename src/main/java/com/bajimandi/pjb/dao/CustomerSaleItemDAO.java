package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.CustomerSaleItem;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Data Access Object for `customer_sale_items`.
 */
public interface CustomerSaleItemDAO {

    List<CustomerSaleItem> findBySaleId(Long saleId);

    void saveAll(Connection conn, Long saleId, List<CustomerSaleItem> items) throws SQLException;

    void deleteBySaleId(Connection conn, Long saleId) throws SQLException;
}

