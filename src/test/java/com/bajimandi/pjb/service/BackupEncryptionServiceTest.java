package com.bajimandi.pjb.service;

import com.bajimandi.pjb.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;

import static org.junit.jupiter.api.Assertions.*;

class BackupEncryptionServiceTest {

    private BackupEncryptionService encryptionService;
    private SecretKey testKey;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        encryptionService = new BackupEncryptionService();
        KeyGenerator keyGen = KeyGenerator.getInstance("AES");
        keyGen.init(256, new SecureRandom());
        testKey = keyGen.generateKey();
        encryptionService.setCustomSecretKey(testKey);
    }

    @Test
    void testEncryptAndDecryptRoundtrip() throws IOException {
        String testSql = "-- MySQL dump 10.13\n" +
                "CREATE TABLE `farmers` (`id` int);\n" +
                "INSERT INTO `farmers` VALUES (1);\n" +
                "-- Dump completed on 2026-11-09 21:00:00\n";

        File sourceSql = tempDir.resolve("original.sql").toFile();
        Files.writeString(sourceSql.toPath(), testSql, StandardCharsets.UTF_8);

        File encryptedBak = tempDir.resolve("backup.bak").toFile();
        File decryptedSql = tempDir.resolve("restored.sql").toFile();

        // 1. Encrypt
        String checksumHex = encryptionService.encryptFile(sourceSql, encryptedBak);
        assertNotNull(checksumHex);
        assertFalse(checksumHex.isBlank());
        assertTrue(encryptedBak.exists());
        assertTrue(encryptedBak.length() > 60);

        // 2. Validate header recognition
        assertTrue(encryptionService.isEncryptedBackup(encryptedBak));
        assertFalse(encryptionService.isEncryptedBackup(sourceSql));

        // 3. Decrypt
        String decryptedChecksumHex = encryptionService.decryptFile(encryptedBak, decryptedSql);
        assertEquals(checksumHex, decryptedChecksumHex);
        assertTrue(decryptedSql.exists());

        String restoredContent = Files.readString(decryptedSql.toPath(), StandardCharsets.UTF_8);
        assertEquals(testSql, restoredContent);
    }

    @Test
    void testUniqueIvPerEncryption() throws IOException {
        String testSql = "SELECT * FROM commodities;\n";

        File source1 = tempDir.resolve("source1.sql").toFile();
        Files.writeString(source1.toPath(), testSql, StandardCharsets.UTF_8);

        File enc1 = tempDir.resolve("enc1.bak").toFile();
        File enc2 = tempDir.resolve("enc2.bak").toFile();

        encryptionService.encryptFile(source1, enc1);
        encryptionService.encryptFile(source1, enc2);

        byte[] bytes1 = Files.readAllBytes(enc1.toPath());
        byte[] bytes2 = Files.readAllBytes(enc2.toPath());

        // Same source content must produce different ciphertexts due to fresh 12-byte random IV
        assertFalse(java.util.Arrays.equals(bytes1, bytes2));
    }

    @Test
    void testDetectsTamperedCiphertext() throws IOException {
        String testSql = "CREATE TABLE audit_logs (id int);\n-- Dump completed on 2026-11-09\n";
        File source = tempDir.resolve("valid.sql").toFile();
        Files.writeString(source.toPath(), testSql, StandardCharsets.UTF_8);

        File enc = tempDir.resolve("tampered.bak").toFile();
        encryptionService.encryptFile(source, enc);

        // Flip a byte in the ciphertext payload (after byte 60)
        byte[] data = Files.readAllBytes(enc.toPath());
        int tamperIndex = data.length - 5;
        data[tamperIndex] = (byte) (data[tamperIndex] ^ 0xFF);
        Files.write(enc.toPath(), data);

        File dest = tempDir.resolve("decrypted.sql").toFile();
        assertThrows(AppException.class, () -> encryptionService.decryptFile(enc, dest));
        assertFalse(dest.exists(), "Decrypted file should be deleted on corruption");
    }

    @Test
    void testRejectsInvalidMagicHeader() throws IOException {
        File dummy = tempDir.resolve("not_a_backup.bak").toFile();
        Files.writeString(dummy.toPath(), "NOT_BMNDI_HEADER_RANDOM_TEXT_HERE_FOR_TESTING_PURPOSES_12345678901234567890");

        File dest = tempDir.resolve("dest.sql").toFile();
        assertThrows(AppException.class, () -> encryptionService.decryptFile(dummy, dest));
    }
}

