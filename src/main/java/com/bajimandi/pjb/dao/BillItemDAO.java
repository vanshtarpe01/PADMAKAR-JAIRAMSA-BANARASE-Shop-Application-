package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.BillItem;

import java.sql.Connection;
import java.util.List;

/**
 * Data Access Object interface for Farmer Bill commodity line items (`bill_items` table).
 */
public interface BillItemDAO {

    List<BillItem> findByBillId(Long billId);

    void saveAll(Connection conn, Long billId, List<BillItem> items);

    void deleteByBillId(Connection conn, Long billId);
}

