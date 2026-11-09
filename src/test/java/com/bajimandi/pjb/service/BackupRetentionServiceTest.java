package com.bajimandi.pjb.service;

import com.bajimandi.pjb.dao.BackupHistoryDAO;
import com.bajimandi.pjb.model.BackupConfig;
import com.bajimandi.pjb.model.BackupHistory;
import com.bajimandi.pjb.model.BackupStatus;
import com.bajimandi.pjb.model.BackupType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class BackupRetentionServiceTest {

    private BackupRetentionService retentionService;
    private MockBackupHistoryDAO mockDao;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        mockDao = new MockBackupHistoryDAO();
        retentionService = new BackupRetentionService(mockDao);
    }

    @Test
    void testNeverDeletesLatestVerifiedBackup() throws IOException {
        BackupConfig config = new BackupConfig();
        config.setRetentionDaily(2);

        // Only one backup exists
        BackupHistory latest = createMockBackup(1L, "latest_backup.bak", LocalDateTime.now(), BackupStatus.VERIFIED);
        mockDao.add(latest);

        List<String> pruned = retentionService.applyRetentionPolicy(config);
        assertTrue(pruned.isEmpty(), "Single verified backup must never be deleted");
        assertTrue(mockDao.exists(1L));
    }

    @Test
    void testNeverDeletesUnverifiedOrFailedBackupsAutomatically() throws IOException {
        BackupConfig config = new BackupConfig();
        config.setRetentionDaily(1);

        BackupHistory latestVerified = createMockBackup(3L, "b3.bak", LocalDateTime.now(), BackupStatus.VERIFIED);
        BackupHistory unverified = createMockBackup(2L, "b2_unverified.bak", LocalDateTime.now().minusDays(5), BackupStatus.INVALID);
        BackupHistory failed = createMockBackup(1L, "b1_failed.bak", LocalDateTime.now().minusDays(10), BackupStatus.FAILED);

        mockDao.add(latestVerified);
        mockDao.add(unverified);
        mockDao.add(failed);

        List<String> pruned = retentionService.applyRetentionPolicy(config);
        assertFalse(pruned.contains("b2_unverified.bak"), "Corrupted/unverified backups require human inspection");
        assertFalse(pruned.contains("b1_failed.bak"), "Failed backups should not be deleted automatically by GFS");
    }

    @Test
    void testPrunesExpiredBackupsWhenNewerVerifiedExists() throws IOException {
        BackupConfig config = new BackupConfig();
        config.setRetentionDaily(2);
        config.setRetentionWeekly(1);
        config.setRetentionMonthly(1);

        LocalDateTime now = LocalDateTime.now();

        // Latest verified backup (today)
        BackupHistory bLatest = createMockBackup(10L, "b_today.bak", now, BackupStatus.VERIFIED);
        // Yesterday (within 2 daily)
        BackupHistory bYesterday = createMockBackup(9L, "b_yesterday.bak", now.minusDays(1), BackupStatus.VERIFIED);
        // 2 days ago (daily cutoff = 2, so this might be kept by weekly if week matches)
        BackupHistory b2Days = createMockBackup(8L, "b_2days.bak", now.minusDays(2), BackupStatus.VERIFIED);
        // 40 days ago (outside daily, weekly, and current month)
        BackupHistory b40Days = createMockBackup(7L, "b_40days.bak", now.minusDays(40), BackupStatus.VERIFIED);
        // 45 days ago (duplicate month with b40Days, should be pruned)
        BackupHistory b45Days = createMockBackup(6L, "b_45days.bak", now.minusDays(45), BackupStatus.VERIFIED);

        mockDao.add(bLatest);
        mockDao.add(bYesterday);
        mockDao.add(b2Days);
        mockDao.add(b40Days);
        mockDao.add(b45Days);

        List<String> pruned = retentionService.applyRetentionPolicy(config);
        assertFalse(pruned.contains("b_today.bak"), "Latest verified must be kept");
        assertFalse(pruned.contains("b_yesterday.bak"), "Yesterday must be kept by daily retention");
        assertTrue(pruned.contains("b_45days.bak"), "Oldest duplicate monthly backup should be pruned");
    }

    private BackupHistory createMockBackup(Long id, String filename, LocalDateTime created, BackupStatus status) throws IOException {
        File file = tempDir.resolve(filename).toFile();
        Files.writeString(file.toPath(), "test-data");

        BackupHistory h = new BackupHistory();
        h.setBackupId(id);
        h.setFilename(filename);
        h.setFilePath(file.getAbsolutePath());
        h.setFileSize(file.length());
        h.setStatus(status);
        h.setBackupType(BackupType.MANUAL);
        h.setCreatedAt(created);
        return h;
    }

    private static class MockBackupHistoryDAO implements BackupHistoryDAO {
        private final Map<Long, BackupHistory> storage = new LinkedHashMap<>();

        public void add(BackupHistory h) {
            storage.put(h.getBackupId(), h);
        }

        public boolean exists(Long id) {
            return storage.containsKey(id);
        }

        @Override
        public BackupHistory save(BackupHistory history) {
            storage.put(history.getBackupId(), history);
            return history;
        }

        @Override
        public boolean update(BackupHistory history) {
            storage.put(history.getBackupId(), history);
            return true;
        }

        @Override
        public Optional<BackupHistory> findById(Long backupId) {
            return Optional.ofNullable(storage.get(backupId));
        }

        @Override
        public Optional<BackupHistory> findByFilename(String filename) {
            return storage.values().stream().filter(b -> b.getFilename().equals(filename)).findFirst();
        }

        @Override
        public List<BackupHistory> findAll() {
            List<BackupHistory> list = new ArrayList<>(storage.values());
            list.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
            return list;
        }

        @Override
        public Optional<BackupHistory> findLatestSuccessful() {
            return findAll().stream().filter(b -> b.getStatus() == BackupStatus.VERIFIED || b.getStatus() == BackupStatus.SUCCESS).findFirst();
        }

        @Override
        public Optional<BackupHistory> findLatestVerified() {
            return findAll().stream().filter(b -> b.getStatus() == BackupStatus.VERIFIED).findFirst();
        }

        @Override
        public boolean deleteById(Long backupId) {
            return storage.remove(backupId) != null;
        }

        @Override
        public boolean deleteByFilename(String filename) {
            return storage.values().removeIf(b -> b.getFilename().equals(filename));
        }

        @Override
        public int countTotal() {
            return storage.size();
        }

        @Override
        public long getTotalStorageBytes() {
            return storage.values().stream().mapToLong(BackupHistory::getFileSize).sum();
        }
    }
}

