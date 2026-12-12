package com.slewis.assettracker.dao;

import com.slewis.assettracker.model.Asset;
import com.slewis.assettracker.model.AssetStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetDao {
    /** Inserts the asset and sets its generated id. */
    Asset save(Asset asset);

    /** Saves the asset's current status. The other columns never change after insert. */
    void updateStatus(Asset asset);

    Optional<Asset> findById(int id);

    Optional<Asset> findByTag(String tag);

    boolean serialExists(String serialNumber);

    List<Asset> findAll();

    List<Asset> findByStatus(AssetStatus status);

    /** Non-retired assets whose warranty ends between the two dates, inclusive, soonest first. */
    List<Asset> findWarrantyEndingBetween(LocalDate from, LocalDate to);

    Map<AssetStatus, Integer> countByStatus();
}
