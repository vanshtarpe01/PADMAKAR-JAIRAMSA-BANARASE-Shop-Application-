package com.bajimandi.pjb;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.controller.StageManager;
import com.bajimandi.pjb.service.AuthenticationService;
import com.bajimandi.pjb.service.UserSession;
import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Main Application entry point for the Bajimandi Dalal Management System.
 * Manages JavaFX lifecycle, window initialization, authentication routing, and graceful shutdown.
 */
public class BajimandiApplication extends Application {

    private static final Logger LOGGER = Logger.getLogger(BajimandiApplication.class.getName());
    private static final String ICON_PATH = "/com/bajimandi/pjb/view/images/app-icon.png";

    @Override
    public void init() {
        LOGGER.info("Initializing Bajimandi Dalal Management System core components...");
        AppConfig config = AppConfig.getInstance();
        LOGGER.info("Configured Application: " + config.getAppName() + " v" + config.getAppVersion());

        // Load bundled Noto Sans (Latin) and Noto Sans Devanagari (Marathi) fonts into JavaFX Font registry
        String[] bundledFonts = {
                "/fonts/NotoSans-Regular.ttf",
                "/fonts/NotoSans-Bold.ttf",
                "/fonts/NotoSansDevanagari-Regular.ttf",
                "/fonts/NotoSansDevanagari-Bold.ttf"
        };
        for (String fontPath : bundledFonts) {
            try (InputStream fontStream = getClass().getResourceAsStream(fontPath)) {
                if (fontStream != null) {
                    javafx.scene.text.Font font = javafx.scene.text.Font.loadFont(fontStream, 15);
                    if (font != null) {
                        LOGGER.info("Registered bundled font: " + font.getFamily() + " (" + font.getName() + ")");
                    }
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Could not load bundled font " + fontPath + ": " + e.getMessage());
            }
        }
    }

    @Override
    public void start(Stage primaryStage) {
        try {
            AppConfig config = AppConfig.getInstance();

            // 1. Configure Application Icon
            try (InputStream iconStream = getClass().getResourceAsStream(ICON_PATH)) {
                if (iconStream != null) {
                    primaryStage.getIcons().add(new Image(iconStream));
                } else {
                    LOGGER.fine("Application icon resource not found at " + ICON_PATH + ". Proceeding with default OS icon.");
                }
            } catch (Exception e) {
                LOGGER.log(Level.FINE, "Could not set application window icon: " + e.getMessage());
            }

            // 2. Configure Stage Boundaries & Properties
            primaryStage.setMinWidth(config.getMinWindowWidth());
            primaryStage.setMinHeight(config.getMinWindowHeight());
            primaryStage.setResizable(true);

            // 3. Register Primary Stage with StageManager
            StageManager.getInstance().setPrimaryStage(primaryStage);

            // 4. Auto-initialize database schema if MySQL is reachable
            try {
                if (com.bajimandi.pjb.config.DatabaseConfig.testConnection().isSuccessful()) {
                    LOGGER.info("MySQL connection established. Verifying database schema and initial master data...");
                    new com.bajimandi.pjb.dao.DatabaseInitializer().initializeDatabase();
                    // Initialize background automatic database backup scheduler
                    com.bajimandi.pjb.service.BackupService.getInstance().initializeScheduler();
                }
            } catch (Exception e) {
                LOGGER.warning("Database auto-initialization skipped or encountered an issue: " + e.getMessage());
            }

            // 5. Determine Initial Application Screen:
            // If no owner account exists in `app_users`, show First-Time Setup; otherwise show Login.
            boolean setupRequired = false;
            try {
                setupRequired = AuthenticationService.getInstance().isInitialSetupRequired();
            } catch (Exception e) {
                LOGGER.warning("Could not query database for existing accounts (MySQL may be offline): " + e.getMessage());
            }

            if (setupRequired) {
                LOGGER.info("No owner account detected. Routing to First-Time Setup screen.");
                StageManager.getInstance().showInitialSetup();
            } else {
                LOGGER.info("Owner account exists (or database offline). Routing to Login screen.");
                StageManager.getInstance().showLogin();
            }

            LOGGER.info("Bajimandi Dalal Management System displayed successfully.");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Fatal error starting Bajimandi Dalal Management System: " + e.getMessage(), e);
            throw new RuntimeException("Application startup failed", e);
        }
    }

    @Override
    public void stop() {
        LOGGER.info("Initiating graceful shutdown of Bajimandi Dalal Management System...");
        // Stop background backup scheduler
        try {
            com.bajimandi.pjb.service.BackupService.getInstance().shutdownScheduler();
        } catch (Exception e) {
            LOGGER.fine("Could not cleanly shutdown backup scheduler: " + e.getMessage());
        }
        // Clear in-memory session upon application exit
        UserSession.getInstance().clearSession();
        LOGGER.info("Bajimandi Dalal Management System shutdown complete.");
    }

    /**
     * Primary application entry point.
     *
     * @param args Command line arguments.
     */
    public static void main(String[] args) {
        launch(args);
    }
}
