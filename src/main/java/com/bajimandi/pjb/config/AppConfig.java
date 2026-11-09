package com.bajimandi.pjb.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages application-wide configuration settings.
 * Loads properties from classpath application.properties, with optional override
 * from an external configuration file or environment variables.
 */
public final class AppConfig {

    private static final Logger LOGGER = Logger.getLogger(AppConfig.class.getName());
    private static final String DEFAULT_PROPERTIES_FILE = "application.properties";

    private static volatile AppConfig instance;

    // Application Metadata
    private final String appName;
    private final String appVersion;
    private final String appSubtitle;
    private final String defaultLanguage;

    // Window Settings
    private final double windowWidth;
    private final double windowHeight;
    private final double minWindowWidth;
    private final double minWindowHeight;

    // Database Settings
    private final String dbHost;
    private final int dbPort;
    private final String dbName;
    private final String dbUsername;
    private final String dbPassword;
    private final int dbTimeoutSeconds;
    private final boolean dbUseSsl;
    private final boolean dbAllowPublicKeyRetrieval;
    private final String dbServerTimeZone;

    // Path Settings
    private final Path configPath;
    private final Path dataDirectory;

    private AppConfig(Properties props, Path loadedConfigPath) {
        this.appName = props.getProperty("app.name", "Bajimandi Dalal Management System");
        this.appVersion = props.getProperty("app.version", "1.0.0-SNAPSHOT");
        this.appSubtitle = props.getProperty("app.subtitle", "Mandi Billing and Account Management");
        this.defaultLanguage = props.getProperty("app.default.language", "en");

        this.windowWidth = parseDouble(props.getProperty("app.window.width"), 1280.0);
        this.windowHeight = parseDouble(props.getProperty("app.window.height"), 800.0);
        this.minWindowWidth = parseDouble(props.getProperty("app.window.minWidth"), 1000.0);
        this.minWindowHeight = parseDouble(props.getProperty("app.window.minHeight"), 650.0);

        this.dbHost = getEnvOrProperty("BAJIMANDI_DB_HOST", props, "db.host", "localhost");
        this.dbPort = parseInt(getEnvOrProperty("BAJIMANDI_DB_PORT", props, "db.port", "3306"), 3306);
        this.dbName = getEnvOrProperty("BAJIMANDI_DB_NAME", props, "db.name", "bajimandi_db");
        this.dbUsername = getEnvOrProperty("BAJIMANDI_DB_USER", props, "db.username", "bajimandi_user");
        this.dbPassword = getEnvOrProperty("BAJIMANDI_DB_PASSWORD", props, "db.password", "bajimandi_secure_pass123");

        this.dbTimeoutSeconds = parseInt(props.getProperty("db.connection.timeout.seconds"), 5);
        this.dbUseSsl = Boolean.parseBoolean(props.getProperty("db.use.ssl", "false"));
        this.dbAllowPublicKeyRetrieval = Boolean.parseBoolean(props.getProperty("db.allow.public.key.retrieval", "true"));
        this.dbServerTimeZone = props.getProperty("db.server.time.zone", "UTC");

        this.configPath = loadedConfigPath;
        this.dataDirectory = resolveDataDirectory();
    }

    /**
     * Obtains the singleton instance of AppConfig.
     */
    public static AppConfig getInstance() {
        if (instance == null) {
            synchronized (AppConfig.class) {
                if (instance == null) {
                    instance = loadConfiguration();
                }
            }
        }
        return instance;
    }

    /**
     * Reloads configuration from disk and classpath (useful for testing or manual refresh).
     */
    public static synchronized void reload() {
        instance = loadConfiguration();
    }

    private static AppConfig loadConfiguration() {
        Properties properties = new Properties();
        Path loadedPath = null;

        // 1. Load defaults from classpath
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream(DEFAULT_PROPERTIES_FILE)) {
            if (in != null) {
                properties.load(in);
                LOGGER.info("Loaded default configuration from classpath: " + DEFAULT_PROPERTIES_FILE);
            } else {
                LOGGER.warning("Default " + DEFAULT_PROPERTIES_FILE + " not found on classpath. Using fallback values.");
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to read classpath configuration: " + e.getMessage(), e);
        }

        // 2. Check for external configuration override (working directory or config directory)
        Path[] searchPaths = new Path[]{
            Paths.get("application.properties"),
            Paths.get("config", "application.properties")
        };

        for (Path externalPath : searchPaths) {
            File externalFile = externalPath.toFile();
            if (externalFile.exists() && externalFile.isFile()) {
                try (InputStream extIn = new FileInputStream(externalFile)) {
                    properties.load(extIn);
                    loadedPath = externalPath.toAbsolutePath();
                    LOGGER.info("Applied external configuration override from: " + loadedPath);
                    break;
                } catch (IOException e) {
                    LOGGER.log(Level.WARNING, "Failed to load external configuration from " + externalPath + ": " + e.getMessage(), e);
                }
            }
        }

        return new AppConfig(properties, loadedPath);
    }

    private static String getEnvOrProperty(String envName, Properties props, String propKey, String defaultValue) {
        String envValue = System.getenv(envName);
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }
        String propValue = props.getProperty(propKey);
        if (propValue != null && !propValue.isBlank()) {
            return propValue.trim();
        }
        return defaultValue;
    }

    private static Path resolveDataDirectory() {
        String userHome = System.getProperty("user.home", ".");
        Path appData = Paths.get(userHome, ".bajimandi");
        File dir = appData.toFile();
        if (!dir.exists()) {
            // Directory will be created if needed in future phases
            LOGGER.fine("Application data directory target: " + appData.toAbsolutePath());
        }
        return appData.toAbsolutePath();
    }

    private static int parseInt(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String value, double fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    // --- Getters ---

    public String getAppName() {
        return appName;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public String getAppSubtitle() {
        return appSubtitle;
    }

    public String getDefaultLanguage() {
        return defaultLanguage;
    }

    public double getWindowWidth() {
        return windowWidth;
    }

    public double getWindowHeight() {
        return windowHeight;
    }

    public double getMinWindowWidth() {
        return minWindowWidth;
    }

    public double getMinWindowHeight() {
        return minWindowHeight;
    }

    public String getDbHost() {
        return dbHost;
    }

    public int getDbPort() {
        return dbPort;
    }

    public String getDbName() {
        return dbName;
    }

    public String getDbUsername() {
        return dbUsername;
    }

    public String getDbPassword() {
        return dbPassword;
    }

    public int getDbTimeoutSeconds() {
        return dbTimeoutSeconds;
    }

    public boolean isDbUseSsl() {
        return dbUseSsl;
    }

    public boolean isDbAllowPublicKeyRetrieval() {
        return dbAllowPublicKeyRetrieval;
    }

    public String getDbServerTimeZone() {
        return dbServerTimeZone;
    }

    public Path getConfigPath() {
        return configPath;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }
}

