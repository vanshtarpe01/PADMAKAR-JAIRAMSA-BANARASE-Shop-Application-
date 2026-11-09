package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.ExpenseCategory;

import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for Expense Categories.
 */
public interface ExpenseCategoryDao {

    Optional<ExpenseCategory> findById(Long id);

    Optional<ExpenseCategory> findByName(String name);

    List<ExpenseCategory> findAll();

    List<ExpenseCategory> findAllActive();

    List<ExpenseCategory> search(String query, String statusFilter, String sortBy);

    boolean existsByName(String name, Long excludeId);

    boolean isExpenseCategoryInUse(Long categoryId);

    ExpenseCategory save(ExpenseCategory category);

    boolean update(ExpenseCategory category);

    boolean updateStatus(Long categoryId, String status);

    boolean delete(Long categoryId);
}

