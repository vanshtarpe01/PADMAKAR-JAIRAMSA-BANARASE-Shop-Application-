package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.service.AuthenticationService;
import com.bajimandi.pjb.service.UserSession;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the owner change password form.
 * Enforces current password verification, complex password policy, and audit tracking.
 */
public class ChangePasswordController {

    private static final Logger LOGGER = Logger.getLogger(ChangePasswordController.class.getName());

    @FXML private PasswordField txtCurrentPassword;
    @FXML private TextField txtCurrentPasswordVisible;

    @FXML private PasswordField txtNewPassword;
    @FXML private TextField txtNewPasswordVisible;

    @FXML private PasswordField txtConfirmPassword;
    @FXML private TextField txtConfirmPasswordVisible;

    @FXML private CheckBox chkShowPasswords;
    @FXML private Button btnUpdatePassword;
    @FXML private Label lblStatus;

    private final AuthenticationService authService = AuthenticationService.getInstance();

    @FXML
    public void initialize() {
        setupVisibilityBindings();
    }

    private void setupVisibilityBindings() {
        if (txtCurrentPassword != null && txtCurrentPasswordVisible != null) {
            txtCurrentPasswordVisible.setManaged(false);
            txtCurrentPasswordVisible.setVisible(false);
            txtCurrentPassword.textProperty().bindBidirectional(txtCurrentPasswordVisible.textProperty());
        }

        if (txtNewPassword != null && txtNewPasswordVisible != null) {
            txtNewPasswordVisible.setManaged(false);
            txtNewPasswordVisible.setVisible(false);
            txtNewPassword.textProperty().bindBidirectional(txtNewPasswordVisible.textProperty());
        }

        if (txtConfirmPassword != null && txtConfirmPasswordVisible != null) {
            txtConfirmPasswordVisible.setManaged(false);
            txtConfirmPasswordVisible.setVisible(false);
            txtConfirmPassword.textProperty().bindBidirectional(txtConfirmPasswordVisible.textProperty());
        }

        if (chkShowPasswords != null) {
            chkShowPasswords.selectedProperty().addListener((obs, oldVal, show) -> {
                toggleFieldVisibility(txtCurrentPassword, txtCurrentPasswordVisible, show);
                toggleFieldVisibility(txtNewPassword, txtNewPasswordVisible, show);
                toggleFieldVisibility(txtConfirmPassword, txtConfirmPasswordVisible, show);
            });
        }
    }

    private void toggleFieldVisibility(PasswordField pf, TextField tf, boolean show) {
        if (pf != null && tf != null) {
            tf.setManaged(show);
            tf.setVisible(show);
            pf.setManaged(!show);
            pf.setVisible(!show);
        }
    }

    @FXML
    public void onUpdatePassword() {
        clearStatus();

        Long userId = UserSession.getInstance().getUserId();
        if (userId == null) {
            showError("No active user session. Please log in again.");
            return;
        }

        String currentPass = (txtCurrentPassword != null) ? txtCurrentPassword.getText() : "";
        String newPass = (txtNewPassword != null) ? txtNewPassword.getText() : "";
        String confirmPass = (txtConfirmPassword != null) ? txtConfirmPassword.getText() : "";

        if (currentPass.isBlank()) {
            showError("Please enter your current password.");
            return;
        }

        if (newPass.isBlank()) {
            showError("Please enter a new password.");
            return;
        }

        try {
            authService.changePassword(userId, currentPass, newPass, confirmPass);
            showSuccess("Password updated successfully! Next login requires the new password.");
            clearForm();

        } catch (AppException e) {
            LOGGER.warning("Password update rejected: " + e.getMessage());
            showError(e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error changing password: " + e.getMessage(), e);
            showError("An unexpected error occurred while updating password.");
        }
    }

    @FXML
    public void onClearForm() {
        clearForm();
        clearStatus();
    }

    private void clearForm() {
        if (txtCurrentPassword != null) txtCurrentPassword.clear();
        if (txtNewPassword != null) txtNewPassword.clear();
        if (txtConfirmPassword != null) txtConfirmPassword.clear();
    }

    private void showError(String message) {
        if (lblStatus != null) {
            lblStatus.setText(message);
            lblStatus.setStyle("-fx-text-fill: #dc2626; -fx-font-weight: bold;");
            lblStatus.setVisible(true);
            lblStatus.setManaged(true);
        }
    }

    private void showSuccess(String message) {
        if (lblStatus != null) {
            lblStatus.setText(message);
            lblStatus.setStyle("-fx-text-fill: #16a34a; -fx-font-weight: bold;");
            lblStatus.setVisible(true);
            lblStatus.setManaged(true);
        }
    }

    private void clearStatus() {
        if (lblStatus != null) {
            lblStatus.setText("");
            lblStatus.setVisible(false);
            lblStatus.setManaged(false);
        }
    }
}

