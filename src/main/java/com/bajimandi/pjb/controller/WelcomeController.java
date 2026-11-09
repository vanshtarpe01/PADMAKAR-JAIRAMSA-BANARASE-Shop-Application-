package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.config.AppConfig;
import com.bajimandi.pjb.config.DatabaseConfig;
import com.bajimandi.pjb.service.DatabaseMigrationService;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the initial Welcome View.
 * Displays application identity, startup confirmation, environment details,
 * and handles asynchronous database connectivity testing.
 */
public class WelcomeController {

    private static final Logger LOGGER = Logger.getLogger(WelcomeController.class.getName());

    @FXML
    private Label appTitleLabel;

    @FXML
    private Label appSubtitleLabel;

    @FXML
    private Label startupMessageLabel;

    @FXML
    private Label dbStatusBadge;

    @FXML
    private Label dbDetailsLabel;

    @FXML
    private Button testDbButton;

    @FXML
    private ProgressIndicator dbProgressIndicator;

    @FXML
    private Label javaVersionLabel;

    @FXML
    private Label appVersionLabel;

    @FXML
    private Label modeLabel;

    @FXML
    private VBox dbStatusCard;

    @FXML
    public void initialize() {
        AppConfig config = AppConfig.getInstance();

        // Populate branding and system info
        appTitleLabel.setText(config.getAppName());
        appSubtitleLabel.setText(config.getAppSubtitle());
        startupMessageLabel.setText("System core initialized successfully. Ready for operation.");
        appVersionLabel.setText("v" + config.getAppVersion());
        javaVersionLabel.setText("Java " + System.getProperty("java.version") + " (" + System.getProperty("os.name") + ")");
        modeLabel.setText("Offline Desktop Mode (Local Database)");

        // Perform initial asynchronous database connectivity check
        performDatabaseCheck();
    }

    @FXML
    private void onTestDatabaseConnection() {
        performDatabaseCheck();
    }

    private void performDatabaseCheck() {
        // Disable button and show spinner while testing
        testDbButton.setDisable(true);
        dbProgressIndicator.setVisible(true);
        dbStatusBadge.setText("Checking connection...");
        dbStatusBadge.getStyleClass().removeAll("badge-connected", "badge-disconnected");
        dbStatusBadge.getStyleClass().add("badge-checking");
        dbDetailsLabel.setText("Attempting to connect to local MySQL database...");

        Task<DatabaseConfig.ConnectionValidationResult> checkTask = new Task<>() {
            @Override
            protected DatabaseConfig.ConnectionValidationResult call() {
                DatabaseConfig.ConnectionValidationResult result = DatabaseConfig.testConnection();
                if (result.isSuccessful()) {
                    try {
                        DatabaseMigrationService migrationService = new DatabaseMigrationService();
                        DatabaseMigrationService.MigrationResult migrationResult = migrationService.migrate();
                        if (migrationResult.isSuccess()) {
                            LOGGER.info("Automatic migration status: " + migrationResult.getMessage());
                        }
                    } catch (Exception e) {
                        LOGGER.log(Level.WARNING, "Auto-migration encountered non-fatal error: " + e.getMessage());
                    }
                }
                return result;
            }
        };

        checkTask.setOnSucceeded(event -> {
            DatabaseConfig.ConnectionValidationResult result = checkTask.getValue();
            Platform.runLater(() -> {
                dbProgressIndicator.setVisible(false);
                testDbButton.setDisable(false);
                updateDatabaseStatusUI(result);
            });
        });

        checkTask.setOnFailed(event -> {
            Throwable ex = checkTask.getException();
            LOGGER.warning("Database test task encountered unexpected failure: " + ex.getMessage());
            Platform.runLater(() -> {
                dbProgressIndicator.setVisible(false);
                testDbButton.setDisable(false);
                dbStatusBadge.setText("Offline / Check Failed");
                dbStatusBadge.getStyleClass().removeAll("badge-checking", "badge-connected");
                dbStatusBadge.getStyleClass().add("badge-disconnected");
                dbDetailsLabel.setText("Error executing connection test: " + ex.getMessage());
            });
        });

        Thread worker = new Thread(checkTask, "DB-Connection-Tester");
        worker.setDaemon(true);
        worker.start();
    }

    private void updateDatabaseStatusUI(DatabaseConfig.ConnectionValidationResult result) {
        dbStatusBadge.getStyleClass().removeAll("badge-checking", "badge-connected", "badge-disconnected");

        if (result.isSuccessful()) {
            dbStatusBadge.setText("Connected");
            dbStatusBadge.getStyleClass().add("badge-connected");
            dbDetailsLabel.setText(result.getMessage() + "\n" + result.getDetails());
        } else {
            dbStatusBadge.setText("Offline / Not Connected");
            dbStatusBadge.getStyleClass().add("badge-disconnected");
            dbDetailsLabel.setText(result.getMessage() + "\n" + result.getDetails());
        }
    }
}

