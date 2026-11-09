package com.bajimandi.pjb.service;

import com.bajimandi.pjb.model.VerificationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;

import static org.junit.jupiter.api.Assertions.*;

class BackupVerificationServiceTest {

    private BackupEncryptionService encryptionService;
    private BackupVerificationService verificationService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        encryptionService = new BackupEncryptionService();
        KeyGenerator keyGen = KeyGenerator.getInstance("AES");
        keyGen.init(256, new SecureRandom());
        SecretKey key = keyGen.generateKey();
        encryptionService.setCustomSecretKey(key);
        BackupEncryptionService.getInstance().setCustomSecretKey(key);

        verificationService = new BackupVerificationService();
    }

    @Test
    void testVerifyValidBackupDump() throws IOException {
        String validDump = "-- MySQL dump 10.13  Distrib 8.0.36\n" +
                "CREATE TABLE `farmers` (`farmer_id` bigint);\n" +
                "CREATE TABLE `bills` (`bill_id` bigint);\n" +
                "CREATE TABLE `commodities` (`commodity_id` bigint);\n" +
                "CREATE TABLE `customers` (`customer_id` bigint);\n" +
                "-- Dump completed on 2026-11-09 21:00:00\n";

        File sqlFile = tempDir.resolve("valid_dump.sql").toFile();
        Files.writeString(sqlFile.toPath(), validDump, StandardCharsets.UTF_8);

        File bakFile = tempDir.resolve("valid_backup.bak").toFile();
        encryptionService.encryptFile(sqlFile, bakFile);

        VerificationResult result = verificationService.verify(bakFile);
        assertTrue(result.isValid());
        assertTrue(result.getDetectedTables() >= 4);
        assertNotNull(result.getChecksumSha256());
        assertTrue(result.getDecryptedSize() > 0);
    }

    @Test
    void testVerifyRejectsTruncatedDumpMissingFooter() throws IOException {
        String truncatedDump = "-- MySQL dump 10.13\n" +
                "CREATE TABLE `farmers` (`farmer_id` bigint);\n" +
                "INSERT INTO `farmers` VALUES (1);\n";
        // Notice: missing "-- Dump completed" footer

        File sqlFile = tempDir.resolve("truncated.sql").toFile();
        Files.writeString(sqlFile.toPath(), truncatedDump, StandardCharsets.UTF_8);

        File bakFile = tempDir.resolve("truncated.bak").toFile();
        encryptionService.encryptFile(sqlFile, bakFile);

        VerificationResult result = verificationService.verify(bakFile);
        assertFalse(result.isValid());
        assertTrue(result.getMessage().contains("truncated") || result.getMessage().contains("incomplete"));
    }

    @Test
    void testVerifyRejectsNonExistentFile() {
        File nonExistent = tempDir.resolve("does_not_exist.bak").toFile();
        VerificationResult result = verificationService.verify(nonExistent);
        assertFalse(result.isValid());
    }
}

