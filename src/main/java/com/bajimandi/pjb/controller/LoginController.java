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
import javafx.scene.layout.VBox;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the owner authentication login screen.
 * Handles credential input, password visibility toggle, validation, and session initialization.
 */
public class LoginController {

    private static final Logger LOGGER = Logger.getLogger(LoginController.class.getName());

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private TextField txtPasswordVisible;
    @FXML private CheckBox chkShowPassword;
    @FXML private Button btnLogin;
    @FXML private Label lblError;
    @FXML private VBox setupNoticeBox;

    private final AuthenticationService authService = AuthenticationService.getInstance();

    @FXML
    public void initialize() {
        // 1. Bidirectional bind hidden password and visible password fields
        if (txtPassword != null && txtPasswordVisible != null) {
            txtPasswordVisible.setManaged(false);
            txtPasswordVisible.setVisible(false);

            txtPassword.textProperty().bindBidirectional(txtPasswordVisible.textProperty());

            if (chkShowPassword != null) {
                chkShowPassword.selectedProperty().addListener((obs, oldVal, show) -> {
                    if (show) {
                        txtPasswordVisible.setManaged(true);
                        txtPasswordVisible.setVisible(true);
                        txtPassword.setManaged(false);
                        txtPassword.setVisible(false);
                        txtPasswordVisible.requestFocus();
                        txtPasswordVisible.positionCaret(txtPasswordVisible.getText().length());
                    } else {
                        txtPassword.setManaged(true);
                        txtPassword.setVisible(true);
                        txtPasswordVisible.setManaged(false);
                        txtPasswordVisible.setVisible(false);
                        txtPassword.requestFocus();
                        txtPassword.positionCaret(txtPassword.getText().length());
                    }
                });
            }
        }

        // 2. Clear error on input
        if (txtUsername != null) {
            txtUsername.textProperty().addListener((obs, o, n) -> clearError());
            txtUsername.setOnAction(e -> onLogin());
        }
        if (txtPassword != null) {
            txtPassword.setOnAction(e -> onLogin());
        }
        if (txtPasswordVisible != null) {
            txtPasswordVisible.setOnAction(e -> onLogin());
        }

        // 3. Check if initial setup is required
        checkInitialSetupNotice();
    }

    private void checkInitialSetupNotice() {
        try {
            boolean setupNeeded = authService.isInitialSetupRequired();
            if (setupNoticeBox != null) {
                setupNoticeBox.setVisible(setupNeeded);
                setupNoticeBox.setManaged(setupNeeded);
            }
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Database status during login init: " + e.getMessage());
            if (setupNoticeBox != null) {
                setupNoticeBox.setVisible(true);
                setupNoticeBox.setManaged(true);
            }
        }
    }

    @FXML
    private void onLogin() {
        String username = (txtUsername != null) ? txtUsername.getText() : "";
        String password = (txtPassword != null) ? txtPassword.getText() : "";

        if (username.isBlank()) {
            showError("Please enter your username.");
            if (txtUsername != null) txtUsername.requestFocus();
            return;
        }

        if (password.isBlank()) {
            showError("Please enter your password.");
            if (txtPassword != null) txtPassword.requestFocus();
            return;
        }

        // Prevent accidental multiple submissions
        setLoadingState(true);

        // Execute login
        try {
            authService.login(username, password);
            LOGGER.info("Login succeeded. Transitioning to main application.");

            // Transition to main layout
            Platform.runLater(() -> StageManager.getInstance().showMainLayout());

        } catch (DatabaseConnectionException e) {
            LOGGER.log(Level.WARNING, "Database connection failure during login: " + e.getMessage());
            showError("Cannot connect to local database. Please ensure MySQL is running.");
            setLoadingState(false);
        } catch (AppException e) {
            LOGGER.warning("Authentication failed: " + e.getMessage());
            showError(e.getMessage());
            setLoadingState(false);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error during login: " + e.getMessage(), e);
            showError("An unexpected error occurred during login. Please try again.");
            setLoadingState(false);
        }
    }

    @FXML
    private void onGoToInitialSetup() {
        StageManager.getInstance().showInitialSetup();
    }

    private void showError(String message) {
        if (lblError != null) {
            lblError.setText(message);
            lblError.setVisible(true);
            lblError.setManaged(true);
        }
    }

    private void clearError() {
        if (lblError != null) {
            lblError.setText("");
            lblError.setVisible(false);
            lblError.setManaged(false);
        }
    }

    private void setLoadingState(boolean loading) {
        if (btnLogin != null) {
            btnLogin.setDisable(loading);
            btnLogin.setText(loading ? "Authenticating..." : "Login to System");
        }
    }
}

