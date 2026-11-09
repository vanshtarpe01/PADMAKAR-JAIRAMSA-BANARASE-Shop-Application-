package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.BillExpense;

import java.sql.Connection;
import java.util.List;

/**
 * Data Access Object interface for Farmer Bill expense deductions (`bill_expenses` table).
 */
public interface BillExpenseDAO {

    List<BillExpense> findByBillId(Long billId);

    void saveAll(Connection conn, Long billId, List<BillExpense> expenses);

    void deleteByBillId(Connection conn, Long billId);
}

