package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.exception.AppException;
import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.service.ShopSettingsService;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Shop Settings management view.
 * Allows viewing, editing, and saving of Mandi business details and bill prefixes.
 */
public class ShopSettingsController {

    private static final Logger LOGGER = Logger.getLogger(ShopSettingsController.class.getName());

    @FXML private TextField txtShopName;
    @FXML private TextField txtOwnerName;
    @FXML private TextField txtShopNumber;
    @FXML private TextField txtMobile;
    @FXML private TextArea txtAddress;
    @FXML private TextField txtBillPrefix;
    @FXML private ComboBox<String> cmbLanguage;

    @FXML private Button btnSaveSettings;
    @FXML private Button btnResetChanges;
    @FXML private Label lblStatusMessage;

    private final ShopSettingsService shopSettingsService = ShopSettingsService.getInstance();
    private ShopSettings currentSettings;

    @FXML
    public void initialize() {
        if (cmbLanguage != null) {
            cmbLanguage.getItems().clear();
            cmbLanguage.getItems().addAll("English (en)", "Marathi - मराठी (mr)");
        }

        loadSettings();
    }

    private void loadSettings() {
        try {
            currentSettings = shopSettingsService.getShopSettings();

            if (txtShopName != null) txtShopName.setText(currentSettings.getShopName());
            if (txtOwnerName != null) txtOwnerName.setText(currentSettings.getOwnerName());
            if (txtShopNumber != null) txtShopNumber.setText(currentSettings.getShopNumber());
            if (txtMobile != null) txtMobile.setText(currentSettings.getMobile());
            if (txtAddress != null) txtAddress.setText(currentSettings.getAddress());
            if (txtBillPrefix != null) txtBillPrefix.setText(currentSettings.getBillPrefix());

            if (cmbLanguage != null) {
                if ("mr".equalsIgnoreCase(currentSettings.getLanguage())) {
                    cmbLanguage.setValue("Marathi - मराठी (mr)");
                } else {
                    cmbLanguage.setValue("English (en)");
                }
            }

            clearStatus();
            LOGGER.info("Loaded shop settings into form: " + currentSettings.getShopName());

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load shop settings: " + e.getMessage(), e);
            showError("Could not load shop settings from database.");
        }
    }

    @FXML
    private void onSaveSettings() {
        clearStatus();

        try {
            String shopName = (txtShopName != null) ? txtShopName.getText() : "";
            String ownerName = (txtOwnerName != null) ? txtOwnerName.getText() : "";
            String shopNumber = (txtShopNumber != null) ? txtShopNumber.getText() : "";
            String mobile = (txtMobile != null) ? txtMobile.getText() : "";
            String address = (txtAddress != null) ? txtAddress.getText() : "";
            String billPrefix = (txtBillPrefix != null) ? txtBillPrefix.getText() : "BILL-";

            String lang = "en";
            if (cmbLanguage != null && cmbLanguage.getValue() != null && cmbLanguage.getValue().contains("mr")) {
                lang = "mr";
            }

            Long settingId = (currentSettings != null) ? currentSettings.getSettingId() : null;
            ShopSettings toSave = new ShopSettings(settingId, shopName, ownerName, shopNumber, address, mobile, billPrefix, lang);

            ShopSettings saved = shopSettingsService.updateShopSettings(toSave);
            currentSettings = saved;

            showSuccess("Shop settings saved successfully! These details will appear on all future bills and receipts.");
            LOGGER.info("Shop settings saved successfully.");

        } catch (AppException e) {
            LOGGER.warning("Settings validation error: " + e.getMessage());
            showError(e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error saving shop settings: " + e.getMessage(), e);
            showError("An unexpected error occurred while saving settings.");
        }
    }

    @FXML
    private void onResetChanges() {
        loadSettings();
        showInfo("Form reset to currently saved database settings.");
    }

    private void showError(String message) {
        if (lblStatusMessage != null) {
            lblStatusMessage.setText(message);
            lblStatusMessage.setStyle("-fx-text-fill: #dc2626; -fx-font-weight: bold;");
            lblStatusMessage.setVisible(true);
            lblStatusMessage.setManaged(true);
        }
    }

    @FXML
    private void onOpenBackupRestore() {
        NavigationManager.getInstance().navigateTo(ViewType.BACKUP_RESTORE);
    }

    private void showSuccess(String message) {
        if (lblStatusMessage != null) {
            lblStatusMessage.setText(message);
            lblStatusMessage.setStyle("-fx-text-fill: #16a34a; -fx-font-weight: bold;");
            lblStatusMessage.setVisible(true);
            lblStatusMessage.setManaged(true);
        }
    }

    private void showInfo(String message) {
        if (lblStatusMessage != null) {
            lblStatusMessage.setText(message);
            lblStatusMessage.setStyle("-fx-text-fill: #2563eb; -fx-font-weight: bold;");
            lblStatusMessage.setVisible(true);
            lblStatusMessage.setManaged(true);
        }
    }

    private void clearStatus() {
        if (lblStatusMessage != null) {
            lblStatusMessage.setText("");
            lblStatusMessage.setVisible(false);
            lblStatusMessage.setManaged(false);
        }
    }
}

