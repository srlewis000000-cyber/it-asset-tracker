package com.slewis.assettracker.dao;

import com.slewis.assettracker.model.Assignment;

import java.util.List;
import java.util.Optional;

public interface AssignmentDao {
    Assignment save(Assignment assignment);

    /** Writes the returned_at time. */
    void markReturned(Assignment assignment);

    Optional<Assignment> findOpenByAsset(int assetId);

    /** Everything currently checked out, oldest first. */
    List<Assignment> findOpen();

    /** Full history for one asset, newest first. */
    List<Assignment> findByAsset(int assetId);

    int countOpenByEmployee(int employeeId);
}
