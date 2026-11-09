package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerFinancialSummary;
import com.bajimandi.pjb.model.FarmerLedgerItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for Farmer entities.
 */
public interface FarmerDao {

    Optional<Farmer> findById(Long id);

    Optional<Farmer> findByCode(String farmerCode);

    List<Farmer> findAll();

    List<Farmer> findAllActive();

    List<Farmer> search(String query);

    List<Farmer> search(String query, String statusFilter, String sortBy, int offset, int limit);

    int countFiltered(String query, String statusFilter);

    List<Farmer> findDuplicates(String name, String mobile, Long excludeFarmerId);

    String generateNextFarmerCode();

    Farmer save(Farmer farmer);

    boolean update(Farmer farmer);

    boolean updateStatus(Long farmerId, String status);

    boolean softDelete(Long id);

    boolean updateBalance(Long farmerId, BigDecimal newBalance);

    boolean adjustBalance(Long farmerId, BigDecimal delta);

    FarmerFinancialSummary getFinancialSummary(Long farmerId);

    List<FarmerLedgerItem> getLedger(Long farmerId, LocalDate fromDate, LocalDate toDate, String transactionType);
}
