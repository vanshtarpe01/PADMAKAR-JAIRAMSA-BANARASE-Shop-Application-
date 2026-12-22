package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.CommodityCategory;

import java.util.List;
import java.util.Optional;

/**
 * Data Access Object interface for managing commodity categories and varieties
 * in the `commodity_categories` table.
 */
public interface CommodityCategoryDAO {

    Optional<CommodityCategory> findById(Long categoryId);

    List<CommodityCategory> findByCommodityId(Long commodityId, boolean activeOnly);

    List<CommodityCategory> findAll(String search, Long commodityId, String status);

    CommodityCategory create(CommodityCategory category);

    boolean update(CommodityCategory category);

    boolean updateStatus(Long categoryId, String status);

    boolean isCategoryInUse(Long categoryId);

    boolean existsByName(Long commodityId, String categoryName, Long excludeCategoryId);
}

