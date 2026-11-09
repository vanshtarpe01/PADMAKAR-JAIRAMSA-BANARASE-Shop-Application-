package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.Commodity;

import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for Commodities / Produce entities.
 */
public interface CommodityDao {

    Optional<Commodity> findById(Long id);

    Optional<Commodity> findByName(String name);

    List<Commodity> findAll();

    List<Commodity> findAllActive();

    List<Commodity> search(String query, String statusFilter, String sortBy);

    boolean existsByName(String name, Long excludeId);

    boolean isCommodityInUse(Long commodityId);

    Commodity save(Commodity commodity);

    boolean update(Commodity commodity);

    boolean updateStatus(Long commodityId, String status);

    boolean softDelete(Long id);

    boolean delete(Long commodityId);
}
