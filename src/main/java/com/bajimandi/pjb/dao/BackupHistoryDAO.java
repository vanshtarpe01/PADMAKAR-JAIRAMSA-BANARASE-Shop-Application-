package com.bajimandi.pjb.dao;

import com.bajimandi.pjb.model.BackupHistory;

import java.util.List;
import java.util.Optional;

/**
 * Data Access Object for persisting and querying database backup records.
 */
public interface BackupHistoryDAO {

    /**
     * Persists a new backup history record.
     */
    BackupHistory save(BackupHistory history);

    /**
     * Updates an existing backup history record.
     */
    boolean update(BackupHistory history);

    /**
     * Finds a backup by its primary key ID.
     */
    Optional<BackupHistory> findById(Long backupId);

    /**
     * Finds a backup by its unique filename.
     */
    Optional<BackupHistory> findByFilename(String filename);

    /**
     * Retrieves all backup history records, ordered chronologically newest first.
     */
    List<BackupHistory> findAll();

    /**
     * Finds the latest successful backup record.
     */
    Optional<BackupHistory> findLatestSuccessful();

    /**
     * Finds the latest verified backup record.
     */
    Optional<BackupHistory> findLatestVerified();

    /**
     * Deletes a backup history record by ID.
     */
    boolean deleteById(Long backupId);

    /**
     * Deletes a backup history record by filename.
     */
    boolean deleteByFilename(String filename);

    /**
     * Counts the total number of backup records.
     */
    int countTotal();

    /**
     * Calculates the total size of all recorded backups in bytes.
     */
    long getTotalStorageBytes();
}

