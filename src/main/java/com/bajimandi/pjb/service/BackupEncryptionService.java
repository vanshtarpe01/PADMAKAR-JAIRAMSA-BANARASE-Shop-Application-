package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.exception.AppException;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Provides military-grade AES-256-GCM authenticated encryption and decryption for database backup files.
 * <p>
 * Ensures offline security for the mandi dalal business:
 * - 256-bit cryptographic AES key bound to the local machine and protected directory.
 * - Cryptographically random 12-byte IV/nonce generated per backup file.
 * - Dual integrity protection: 128-bit GCM authentication tag + embedded plaintext SHA-256 checksum.
 * - Streaming I/O ensures large database dumps are processed without memory exhaustion.
 */
public class BackupEncryptionService {

    private static final Logger LOGGER = Logger.getLogger(BackupEncryptionService.class.getName());

    public static final String MAGIC_HEADER = "BMNDIBK1"; // 8 ASCII bytes
    public static final int FORMAT_VERSION = 1;
    public static final int GCM_IV_LENGTH_BYTES = 12;
    public static final int GCM_TAG_LENGTH_BITS = 128; // 16 bytes
    public static final int SHA256_DIGEST_LENGTH = 32; // 32 bytes

    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int BUFFER_SIZE = 64 * 1024; // 64 KB streaming buffer

    private static BackupEncryptionService instance;

    private SecretKey customSecretKey; // Used for dependency injection in unit tests

    public BackupEncryptionService() {
    }

    public static synchronized BackupEncryptionService getInstance() {
        if (instance == null) {
            instance = new BackupEncryptionService();
        }
        return instance;
    }

    /**
     * Injects a specific secret key for unit testing or key migration.
     */
    public void setCustomSecretKey(SecretKey key) {
        this.customSecretKey = key;
    }

    /**
     * Resolves the AES-256 master key.
     * If an injected key is set, returns it.
     * Otherwise loads from or creates in the secure keys directory ~/.bajimandi/keys/backup.key.
     */
    public synchronized SecretKey getMasterKey() {
        if (customSecretKey != null) {
            return customSecretKey;
        }

        try {
            Path keyPath = resolveKeyFilePath();
            File keyFile = keyPath.toFile();

            if (keyFile.exists() && keyFile.length() == 32) {
                byte[] keyBytes = Files.readAllBytes(keyPath);
                return new SecretKeySpec(keyBytes, "AES");
            }

            // Create directories if missing
            File parent = keyFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            // Generate new 256-bit AES key
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(256, new SecureRandom());
            SecretKey generatedKey = keyGen.generateKey();

            // Persist to disk
            Files.write(keyPath, generatedKey.getEncoded());
            try {
                keyFile.setReadable(false, false);
                keyFile.setReadable(true, true);
                keyFile.setWritable(false, false);
                keyFile.setWritable(true, true);
            } catch (Exception e) {
                LOGGER.fine("Could not restrict file permissions on key file: " + e.getMessage());
            }

            LOGGER.info("Generated new 256-bit AES master backup key at: " + keyPath);
            return generatedKey;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to resolve or generate AES master key", e);
            throw new AppException("Failed to initialize cryptographic master key for backup encryption", e);
        }
    }

    private Path resolveKeyFilePath() {
        String userHome = System.getProperty("user.home", ".");
        return Paths.get(userHome, ".bajimandi", "keys", "backup.key").toAbsolutePath();
    }

    /**
     * Encrypts a plaintext SQL dump file into an authenticated AES-256-GCM container file.
     *
     * @param sourcePlaintext Plaintext SQL dump file.
     * @param destEncrypted   Destination .bak file.
     * @return Hexadecimal SHA-256 checksum of the original plaintext dump.
     */
    public String encryptFile(File sourcePlaintext, File destEncrypted) {
        if (sourcePlaintext == null || !sourcePlaintext.isFile()) {
            throw new IllegalArgumentException("Source plaintext file does not exist: " + sourcePlaintext);
        }
        if (destEncrypted == null) {
            throw new IllegalArgumentException("Destination encrypted file cannot be null");
        }

        SecretKey secretKey = getMasterKey();

        // 1. Calculate SHA-256 of the plaintext file
        byte[] plaintextSha256Bytes = calculateSha256Bytes(sourcePlaintext);
        String plaintextSha256Hex = HexFormat.of().formatHex(plaintextSha256Bytes);

        // 2. Generate random 12-byte IV
        byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
        new SecureRandom().nextBytes(iv);

        // Ensure parent directory exists
        File destParent = destEncrypted.getParentFile();
        if (destParent != null && !destParent.exists()) {
            destParent.mkdirs();
        }

        try (FileOutputStream fos = new FileOutputStream(destEncrypted);
             BufferedOutputStream bos = new BufferedOutputStream(fos, BUFFER_SIZE)) {

            // Write File Container Header:
            // [Magic Header (8 bytes)]
            bos.write(MAGIC_HEADER.getBytes(StandardCharsets.US_ASCII));
            // [Version (4 bytes)]
            bos.write(ByteBuffer.allocate(4).putInt(FORMAT_VERSION).array());
            // [IV Length (4 bytes)]
            bos.write(ByteBuffer.allocate(4).putInt(GCM_IV_LENGTH_BYTES).array());
            // [IV Bytes (12 bytes)]
            bos.write(iv);
            // [Plaintext SHA-256 (32 bytes)]
            bos.write(plaintextSha256Bytes);
            bos.flush();

            // Initialize AES-256-GCM Cipher
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec);

            // Stream plaintext into CipherOutputStream
            try (CipherOutputStream cos = new CipherOutputStream(bos, cipher);
                 FileInputStream fis = new FileInputStream(sourcePlaintext);
                 BufferedInputStream bis = new BufferedInputStream(fis, BUFFER_SIZE)) {

                byte[] buffer = new byte[BUFFER_SIZE];
                int bytesRead;
                while ((bytesRead = bis.read(buffer)) != -1) {
                    cos.write(buffer, 0, bytesRead);
                }
                cos.flush();
            }

            LOGGER.info("Successfully encrypted backup: " + destEncrypted.getName() +
                    " (Plaintext SHA-256: " + plaintextSha256Hex + ")");
            return plaintextSha256Hex;

        } catch (Exception e) {
            // Clean up incomplete destination file on failure
            if (destEncrypted.exists()) {
                destEncrypted.delete();
            }
            LOGGER.log(Level.SEVERE, "Failed to encrypt backup file: " + sourcePlaintext.getName(), e);
            throw new AppException("Encryption failed: " + e.getMessage(), e);
        }
    }

    /**
     * Decrypts an encrypted container file (.bak) into plaintext SQL.
     * Verifies magic bytes, version, GCM authentication tag, and SHA-256 hash.
     *
     * @param sourceEncrypted Encrypted .bak file.
     * @param destPlaintext   Destination temporary SQL file.
     * @return Hexadecimal SHA-256 checksum of the decrypted plaintext SQL.
     */
    public String decryptFile(File sourceEncrypted, File destPlaintext) {
        if (sourceEncrypted == null || !sourceEncrypted.isFile()) {
            throw new IllegalArgumentException("Source encrypted file does not exist: " + sourceEncrypted);
        }
        if (destPlaintext == null) {
            throw new IllegalArgumentException("Destination plaintext file cannot be null");
        }

        SecretKey secretKey = getMasterKey();

        try (FileInputStream fis = new FileInputStream(sourceEncrypted);
             BufferedInputStream bis = new BufferedInputStream(fis, BUFFER_SIZE)) {

            // 1. Read and verify Magic Header (8 bytes)
            byte[] magicBytes = new byte[MAGIC_HEADER.length()];
            readFully(bis, magicBytes);
            String magicStr = new String(magicBytes, StandardCharsets.US_ASCII);
            if (!MAGIC_HEADER.equals(magicStr)) {
                throw new AppException("Invalid backup format: File header does not match Bajimandi encrypted backup signature.");
            }

            // 2. Read Version (4 bytes)
            byte[] versionBytes = new byte[4];
            readFully(bis, versionBytes);
            int version = ByteBuffer.wrap(versionBytes).getInt();
            if (version != FORMAT_VERSION) {
                throw new AppException("Unsupported backup version: " + version + " (Expected " + FORMAT_VERSION + ")");
            }

            // 3. Read IV length (4 bytes)
            byte[] ivLenBytes = new byte[4];
            readFully(bis, ivLenBytes);
            int ivLength = ByteBuffer.wrap(ivLenBytes).getInt();
            if (ivLength != GCM_IV_LENGTH_BYTES) {
                throw new AppException("Invalid IV length in header: " + ivLength);
            }

            // 4. Read IV bytes (12 bytes)
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            readFully(bis, iv);

            // 5. Read Expected Plaintext SHA-256 (32 bytes)
            byte[] expectedSha256Bytes = new byte[SHA256_DIGEST_LENGTH];
            readFully(bis, expectedSha256Bytes);
            String expectedSha256Hex = HexFormat.of().formatHex(expectedSha256Bytes);

            // 6. Initialize AES-256-GCM Cipher for Decryption
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);

            // Prepare digest to verify decrypted output on-the-fly
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            // Ensure destination directory exists
            File destParent = destPlaintext.getParentFile();
            if (destParent != null && !destParent.exists()) {
                destParent.mkdirs();
            }

            // Stream CipherInputStream into destination file
            try (CipherInputStream cis = new CipherInputStream(bis, cipher);
                 FileOutputStream fos = new FileOutputStream(destPlaintext);
                 BufferedOutputStream bos = new BufferedOutputStream(fos, BUFFER_SIZE)) {

                byte[] buffer = new byte[BUFFER_SIZE];
                int bytesRead;
                while ((bytesRead = cis.read(buffer)) != -1) {
                    digest.update(buffer, 0, bytesRead);
                    bos.write(buffer, 0, bytesRead);
                }
                bos.flush();
            }

            byte[] actualSha256Bytes = digest.digest();
            String actualSha256Hex = HexFormat.of().formatHex(actualSha256Bytes);

            // Verify decrypted plaintext matches embedded hash
            if (!Arrays.equals(expectedSha256Bytes, actualSha256Bytes)) {
                destPlaintext.delete();
                throw new AppException("Integrity violation: Decrypted plaintext SHA-256 (" + actualSha256Hex +
                        ") does not match header checksum (" + expectedSha256Hex + ")");
            }

            LOGGER.info("Successfully decrypted and verified backup: " + sourceEncrypted.getName() +
                    " (SHA-256: " + actualSha256Hex + ")");
            return actualSha256Hex;

        } catch (Exception e) {
            if (destPlaintext.exists()) {
                destPlaintext.delete();
            }
            LOGGER.log(Level.SEVERE, "Failed to decrypt backup file: " + sourceEncrypted.getName(), e);
            throw new AppException("Decryption failed (file may be corrupted or tampered): " + e.getMessage(), e);
        }
    }

    /**
     * Checks if a file has a valid Bajimandi encrypted backup header without decrypting it.
     */
    public boolean isEncryptedBackup(File file) {
        if (file == null || !file.isFile() || file.length() < 60) {
            return false;
        }

        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] header = new byte[MAGIC_HEADER.length()];
            int read = fis.read(header);
            if (read == MAGIC_HEADER.length()) {
                String magic = new String(header, StandardCharsets.US_ASCII);
                return MAGIC_HEADER.equals(magic);
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    private void readFully(InputStream is, byte[] target) throws IOException {
        int totalRead = 0;
        while (totalRead < target.length) {
            int read = is.read(target, totalRead, target.length - totalRead);
            if (read == -1) {
                throw new EOFException("Premature end of file while reading backup header");
            }
            totalRead += read;
        }
    }

    private byte[] calculateSha256Bytes(File file) {
        try (InputStream is = new FileInputStream(file);
             BufferedInputStream bis = new BufferedInputStream(is, BUFFER_SIZE)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;
            while ((bytesRead = bis.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
            return digest.digest();
        } catch (NoSuchAlgorithmException | IOException e) {
            throw new AppException("Failed to compute SHA-256 hash", e);
        }
    }
}

