package com.bajimandi.pjb.service;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.exception.AppException;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Executes a consistent, non-blocking logical dump of the local MySQL database using mysqldump.
 * <p>
 * Security & Reliability Guarantee:
 * - Credentials are NEVER passed as command-line arguments or logged.
 * - Written to an ephemeral options file (--defaults-extra-file) deleted immediately in a finally block.
 * - Dumps with --single-transaction, --quick, --routines, --triggers to guarantee transactional consistency
 *   without locking operational financial tables.
 */
public class DatabaseDumpService {

    private static final Logger LOGGER = Logger.getLogger(DatabaseDumpService.class.getName());

    private static final long DUMP_TIMEOUT_MINUTES = 10;

    private static final List<String> STANDARD_WINDOWS_MYSQLDUMP_PATHS = List.of(
            "C:\\Program Files\\MySQL\\MySQL Server 8.0\\bin\\mysqldump.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.4\\bin\\mysqldump.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.3\\bin\\mysqldump.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.2\\bin\\mysqldump.exe",
            "C:\\Program Files\\MySQL\\MySQL Server 8.1\\bin\\mysqldump.exe",
            "C:\\Program Files (x86)\\MySQL\\MySQL Server 8.0\\bin\\mysqldump.exe"
    );

    private static DatabaseDumpService instance;

    public DatabaseDumpService() {
    }

    public static synchronized DatabaseDumpService getInstance() {
        if (instance == null) {
            instance = new DatabaseDumpService();
        }
        return instance;
    }

    /**
     * Resolves the executable path to mysqldump.exe.
     *
     * @param customPath Optional user-configured path.
     * @return Absolute path to mysqldump executable.
     */
    public String resolveMysqlDumpPath(String customPath) {
        // 1. Check custom configured path
        if (customPath != null && !customPath.isBlank()) {
            File customFile = new File(customPath.trim());
            if (customFile.isFile() && customFile.canExecute()) {
                return customFile.getAbsolutePath();
            }
        }

        // 2. Check standard Windows MySQL installations
        for (String path : STANDARD_WINDOWS_MYSQLDUMP_PATHS) {
            File file = new File(path);
            if (file.isFile() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }

        // 3. Check system PATH via where.exe
        try {
            Process process = new ProcessBuilder("where.exe", "mysqldump").start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                if (line != null && !line.isBlank()) {
                    File found = new File(line.trim());
                    if (found.isFile() && found.canExecute()) {
                        return found.getAbsolutePath();
                    }
                }
            }
            process.waitFor(3, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.fine("Could not resolve mysqldump from PATH: " + e.getMessage());
        }

        // Fallback to "mysqldump" command
        return "mysqldump";
    }

    /**
     * Executes mysqldump to produce an unencrypted, complete SQL dump file.
     *
     * @param targetSqlFile  Temporary destination .sql file.
     * @param customDumpPath Optional user-configured path to mysqldump.exe.
     * @return Execution duration in milliseconds.
     */
    public long executeDump(File targetSqlFile, String customDumpPath) {
        if (targetSqlFile == null) {
            throw new IllegalArgumentException("Target SQL dump file cannot be null");
        }

        AppConfig config = AppConfig.getInstance();
        String mysqldumpExe = resolveMysqlDumpPath(customDumpPath);

        LOGGER.info("Starting database dump using: " + mysqldumpExe + " -> " + targetSqlFile.getAbsolutePath());

        File tempConfigFile = null;
        long startTime = System.currentTimeMillis();

        try {
            // 1. Create secure temporary MySQL defaults options file
            tempConfigFile = createTemporaryDefaultsFile(
                    config.getDbHost(),
                    config.getDbPort(),
                    config.getDbUsername(),
                    config.getDbPassword()
            );

            // Ensure destination directory exists
            File parent = targetSqlFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            // 2. Build command arguments:
            // mysqldump --defaults-extra-file=<path> --single-transaction --quick --routines --triggers --hex-blob --default-character-set=utf8mb4 <db_name>
            List<String> command = new ArrayList<>();
            command.add(mysqldumpExe);
            command.add("--defaults-extra-file=" + tempConfigFile.getAbsolutePath());
            command.add("--single-transaction");
            command.add("--quick");
            command.add("--routines");
            command.add("--triggers");
            command.add("--hex-blob");
            command.add("--default-character-set=utf8mb4");
            command.add(config.getDbName());

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectOutput(targetSqlFile);

            Process process = pb.start();

            // Read error stream in background
            StringBuilder errorOutput = new StringBuilder();
            Thread errorReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        // Filter out harmless client options warning if present
                        if (!line.contains("Using a password on the command line interface can be insecure")) {
                            errorOutput.append(line).append(System.lineSeparator());
                        }
                    }
                } catch (IOException ignored) {
                }
            });
            errorReader.start();

            boolean finished = process.waitFor(DUMP_TIMEOUT_MINUTES, TimeUnit.MINUTES);
            errorReader.join(2000);

            if (!finished) {
                process.destroyForcibly();
                throw new AppException("mysqldump timed out after " + DUMP_TIMEOUT_MINUTES + " minutes.");
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                String errMsg = errorOutput.toString().trim();
                LOGGER.severe("mysqldump exited with error code " + exitCode + ": " + errMsg);
                throw new AppException("mysqldump failed (Exit " + exitCode + "): " + errMsg);
            }

            long duration = System.currentTimeMillis() - startTime;
            LOGGER.info("mysqldump completed successfully in " + duration + " ms. Size: " + targetSqlFile.length() + " bytes");
            return duration;

        } catch (AppException ae) {
            if (targetSqlFile.exists()) {
                targetSqlFile.delete();
            }
            throw ae;
        } catch (Exception e) {
            if (targetSqlFile.exists()) {
                targetSqlFile.delete();
            }
            LOGGER.log(Level.SEVERE, "Unexpected error executing database dump", e);
            throw new AppException("Failed to execute database dump: " + e.getMessage(), e);
        } finally {
            // Secure cleanup of temporary options file
            wipeAndDeleteFile(tempConfigFile);
        }
    }

    private File createTemporaryDefaultsFile(String host, int port, String username, String password) throws IOException {
        File tempFile = File.createTempFile("bajimandi_dump_", ".cnf");
        try {
            tempFile.setReadable(false, false);
            tempFile.setReadable(true, true);
            tempFile.setWritable(false, false);
            tempFile.setWritable(true, true);
        } catch (Exception ignored) {
        }

        try (FileWriter writer = new FileWriter(tempFile, StandardCharsets.UTF_8)) {
            writer.write("[client]" + System.lineSeparator());
            writer.write("host=" + (host != null ? host : "localhost") + System.lineSeparator());
            writer.write("port=" + port + System.lineSeparator());
            writer.write("user=" + (username != null ? username : "bajimandi_user") + System.lineSeparator());
            writer.write("password=" + (password != null ? password : "") + System.lineSeparator());
            writer.flush();
        }
        return tempFile;
    }

    private void wipeAndDeleteFile(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        try {
            long length = file.length();
            byte[] zeros = new byte[(int) Math.min(length, 4096)];
            Arrays.fill(zeros, (byte) 0);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                long remaining = length;
                while (remaining > 0) {
                    int toWrite = (int) Math.min(remaining, zeros.length);
                    fos.write(zeros, 0, toWrite);
                    remaining -= toWrite;
                }
                fos.flush();
            }
        } catch (Exception e) {
            LOGGER.fine("Could not overwrite temp file: " + e.getMessage());
        } finally {
            file.delete();
        }
    }
}
