package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.exception.DatabaseConnectionException;
import com.bajimandi.pjb.service.AuthenticationService;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the one-time first-time application setup screen.
 * Allows the shop owner to configure administrative credentials without hardcoded defaults.
 */
public class InitialSetupController {

    private static final Logger LOGGER = Logger.getLogger(InitialSetupController.class.getName());

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private CheckBox chkShowPassword;

    @FXML private PasswordField txtConfirmPassword;
    @FXML private TextField txtConfirmPasswordVisible;
    @FXML private CheckBox chkShowConfirm;

    @FXML private Button btnCreateAccount;
    @FXML private Label lblError;
    @FXML private Label lblSuccess;

    private final AuthenticationService authService = AuthenticationService.getInstance();

    @FXML
    public void initialize() {
        // Password field show/hide synchronization
        if (txtPassword != null && txtPasswordVisible != null) {
            txtPasswordVisible.setManaged(false);
            txtPasswordVisible.setVisible(false);
            txtPassword.textProperty().bindBidirectional(txtPasswordVisible.textProperty());

            if (chkShowPassword != null) {
                chkShowPassword.selectedProperty().addListener((obs, oldVal, show) -> {
                    txtPasswordVisible.setManaged(show);
                    txtPasswordVisible.setVisible(show);
                    txtPassword.setManaged(!show);
                    txtPassword.setVisible(!show);
                });
            }
        }

        // Confirm Password field show/hide synchronization
        if (txtConfirmPassword != null && txtConfirmPasswordVisible != null) {
            txtConfirmPasswordVisible.setManaged(false);
            txtConfirmPasswordVisible.setVisible(false);
            txtConfirmPassword.textProperty().bindBidirectional(txtConfirmPasswordVisible.textProperty());

            if (chkShowConfirm != null) {
                chkShowConfirm.selectedProperty().addListener((obs, oldVal, show) -> {
                    txtConfirmPasswordVisible.setManaged(show);
                    txtConfirmPasswordVisible.setVisible(show);
                    txtConfirmPassword.setManaged(!show);
                    txtConfirmPassword.setVisible(!show);
                });
            }
        }

        // Clear errors on input
        if (txtUsername != null) txtUsername.textProperty().addListener((o, old, n) -> clearMessages());
        if (txtPassword != null) txtPassword.textProperty().addListener((o, old, n) -> clearMessages());
        if (txtConfirmPassword != null) txtConfirmPassword.textProperty().addListener((o, old, n) -> clearMessages());
    }

    @FXML
    private void onCreateAccount() {
        String username = (txtUsername != null) ? txtUsername.getText() : "";
        String password = (txtPassword != null) ? txtPassword.getText() : "";
        String confirmPassword = (txtConfirmPassword != null) ? txtConfirmPassword.getText() : "";

        clearMessages();

        if (btnCreateAccount != null) {
            btnCreateAccount.setDisable(true);
            btnCreateAccount.setText("Creating Account...");
        }

        try {
            try {
                new com.bajimandi.pjb.dao.DatabaseInitializer().initializeDatabase();
            } catch (Exception initEx) {
                LOGGER.fine("Database initialization during setup: " + initEx.getMessage());
            }

            authService.registerInitialOwner(username, password, confirmPassword);
            showSuccess("Owner account created successfully! Redirecting to login...");

            // Redirect to Login after 1.5 seconds
            new Thread(() -> {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException ignored) {}
                Platform.runLater(() -> StageManager.getInstance().showLogin());
            }).start();

        } catch (DatabaseConnectionException e) {
            LOGGER.log(Level.WARNING, "Database offline during initial setup: " + e.getMessage());
            showError("Cannot connect to local database. Please start MySQL and try again.");
            resetButton();
        } catch (AppException e) {
            showError(e.getMessage());
            resetButton();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error during owner setup: " + e.getMessage(), e);
            showError("An unexpected error occurred during account creation. Please try again.");
            resetButton();
        }
    }

    @FXML
    private void onBackToLogin() {
        StageManager.getInstance().showLogin();
    }

    private void showError(String message) {
        if (lblError != null) {
            lblError.setText(message);
            lblError.setVisible(true);
            lblError.setManaged(true);
        }
    }

    private void showSuccess(String message) {
        if (lblSuccess != null) {
            lblSuccess.setText(message);
            lblSuccess.setVisible(true);
            lblSuccess.setManaged(true);
        }
    }

    private void clearMessages() {
        if (lblError != null) {
            lblError.setText("");
            lblError.setVisible(false);
            lblError.setManaged(false);
        }
        if (lblSuccess != null) {
            lblSuccess.setText("");
            lblSuccess.setVisible(false);
            lblSuccess.setManaged(false);
        }
    }

    private void resetButton() {
        if (btnCreateAccount != null) {
            btnCreateAccount.setDisable(false);
            btnCreateAccount.setText("Create Owner Account");
        }
    }
}

