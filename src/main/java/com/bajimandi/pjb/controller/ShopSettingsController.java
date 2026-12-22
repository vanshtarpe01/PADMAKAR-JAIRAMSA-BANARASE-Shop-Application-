package com.bajimandi.pjb.controller;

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
    @FXML private TextField txtDefaultCommissionPct;
    @FXML private TextField txtAvailableCommissionPcts;

    @FXML private Button btnSaveSettings;
    @FXML private Button btnResetChanges;
    @FXML private Label lblStatusMessage;

    private final ShopSettingsService shopSettingsService = ShopSettingsService.getInstance();
    private final com.bajimandi.pjb.service.CommissionConfigService commissionConfigService = new com.bajimandi.pjb.service.CommissionConfigService();
    private ShopSettings currentSettings;

    @FXML
    public void initialize() {
        if (cmbLanguage != null) {
            cmbLanguage.getItems().clear();
            cmbLanguage.getItems().addAll("English (en)");
        }

        loadSettings();
    }

    public void loadSettings() {
        clearStatus();
        javafx.concurrent.Task<Void> loadTask = new javafx.concurrent.Task<>() {
            private ShopSettings loaded;
            private java.math.BigDecimal defPct;
            private java.util.List<java.math.BigDecimal> pcts;

            @Override
            protected Void call() {
                loaded = shopSettingsService.getShopSettings();
                defPct = commissionConfigService.getDefaultPercentage();
                pcts = commissionConfigService.getAvailablePercentages();
                return null;
            }

            @Override
            protected void succeeded() {
                currentSettings = loaded;
                if (currentSettings != null) {
                    if (txtShopName != null) txtShopName.setText(currentSettings.getShopName());
                    if (txtOwnerName != null) txtOwnerName.setText(currentSettings.getOwnerName());
                    if (txtShopNumber != null) txtShopNumber.setText(currentSettings.getShopNumber());
                    if (txtMobile != null) txtMobile.setText(currentSettings.getMobile());
                    if (txtAddress != null) txtAddress.setText(currentSettings.getAddress());
                    if (txtBillPrefix != null) txtBillPrefix.setText(currentSettings.getBillPrefix());
                }
                if (cmbLanguage != null) {
                    cmbLanguage.setValue("English (en)");
                }
                if (txtDefaultCommissionPct != null && defPct != null) {
                    txtDefaultCommissionPct.setText(defPct.stripTrailingZeros().toPlainString());
                }
                if (txtAvailableCommissionPcts != null && pcts != null) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < pcts.size(); i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(pcts.get(i).stripTrailingZeros().toPlainString());
                    }
                    txtAvailableCommissionPcts.setText(sb.toString());
                }
                LOGGER.info("Loaded shop settings into form: " + (currentSettings != null ? currentSettings.getShopName() : ""));
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed to load shop settings", getException());
                showError("Could not load shop settings from database.");
            }
        };
        Thread t = new Thread(loadTask, "load-shop-settings");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void onSaveSettings() {
        clearStatus();

        String shopName = (txtShopName != null && txtShopName.getText() != null) ? txtShopName.getText() : "";
        String ownerName = (txtOwnerName != null && txtOwnerName.getText() != null) ? txtOwnerName.getText() : "";
        String shopNumber = (txtShopNumber != null && txtShopNumber.getText() != null) ? txtShopNumber.getText() : "";
        String mobile = (txtMobile != null && txtMobile.getText() != null) ? txtMobile.getText() : "";
        String address = (txtAddress != null && txtAddress.getText() != null) ? txtAddress.getText() : "";
        String billPrefix = (txtBillPrefix != null && txtBillPrefix.getText() != null) ? txtBillPrefix.getText() : "BILL-";
        String lang = "en";

        // Validate commission settings BEFORE saving shop settings so partial saves cannot happen
        final java.math.BigDecimal defaultPct;
        final java.util.List<java.math.BigDecimal> availableList = new java.util.ArrayList<>();
        try {
            if (txtDefaultCommissionPct != null) {
                String defRaw = txtDefaultCommissionPct.getText() != null
                        ? txtDefaultCommissionPct.getText().replace("%", "").trim() : "";
                if (defRaw.isBlank()) {
                    showError("Default Commission (%) cannot be empty.");
                    txtDefaultCommissionPct.requestFocus();
                    return;
                }
                defaultPct = new java.math.BigDecimal(defRaw);
                if (defaultPct.compareTo(java.math.BigDecimal.ZERO) < 0 || defaultPct.compareTo(new java.math.BigDecimal("100")) > 0) {
                    showError("Default Commission (%) must be between 0 and 100.");
                    txtDefaultCommissionPct.requestFocus();
                    return;
                }
            } else {
                defaultPct = new java.math.BigDecimal("2.00");
            }

            if (txtAvailableCommissionPcts != null) {
                String availRaw = txtAvailableCommissionPcts.getText() != null ? txtAvailableCommissionPcts.getText().trim() : "";
                if (availRaw.isBlank()) {
                    showError("Available Commission Options cannot be blank (e.g. 1, 1.5, 2, 2.5, 3, 4, 5).");
                    txtAvailableCommissionPcts.requestFocus();
                    return;
                }
                for (String tok : availRaw.split("[,;\\s]+")) {
                    String clean = tok.trim().replace("%", "");
                    if (!clean.isEmpty()) {
                        java.math.BigDecimal pct = new java.math.BigDecimal(clean);
                        if (pct.compareTo(java.math.BigDecimal.ZERO) < 0 || pct.compareTo(new java.math.BigDecimal("100")) > 0) {
                            showError("Commission preset '" + clean + "%' must be between 0 and 100.");
                            txtAvailableCommissionPcts.requestFocus();
                            return;
                        }
                        availableList.add(pct);
                    }
                }
                if (availableList.isEmpty()) {
                    showError("Please enter at least one valid numeric commission percentage.");
                    txtAvailableCommissionPcts.requestFocus();
                    return;
                }
            }
        } catch (NumberFormatException nfe) {
            showError("Please enter valid numeric percentages (e.g., 2.0 and presets 1, 1.5, 2, 2.5, 3, 4, 5).");
            return;
        }

        Long settingId = (currentSettings != null) ? currentSettings.getSettingId() : null;
        ShopSettings toSave = new ShopSettings(settingId, shopName, ownerName, shopNumber, address, mobile, billPrefix, lang);

        if (btnSaveSettings != null) btnSaveSettings.setDisable(true);
        if (btnResetChanges != null) btnResetChanges.setDisable(true);

        javafx.concurrent.Task<ShopSettings> saveTask = new javafx.concurrent.Task<>() {
            @Override
            protected ShopSettings call() {
                ShopSettings saved = shopSettingsService.updateShopSettings(toSave);
                if (txtDefaultCommissionPct != null) {
                    commissionConfigService.saveCommissionSettings(defaultPct, availableList);
                }
                return saved;
            }
        };

        saveTask.setOnSucceeded(e -> {
            if (btnSaveSettings != null) btnSaveSettings.setDisable(false);
            if (btnResetChanges != null) btnResetChanges.setDisable(false);
            currentSettings = saveTask.getValue();
            NavigationManager.getInstance().refreshHeaderProfile();
            showSuccess("Shop settings and commission configuration saved successfully!");
            LOGGER.info("Shop settings saved successfully.");
        });

        saveTask.setOnFailed(e -> {
            if (btnSaveSettings != null) btnSaveSettings.setDisable(false);
            if (btnResetChanges != null) btnResetChanges.setDisable(false);
            Throwable ex = saveTask.getException();
            LOGGER.log(Level.WARNING, "Failed saving shop settings", ex);
            showError(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(ex, "saving shop settings"));
        });

        Thread t = new Thread(saveTask, "save-shop-settings");
        t.setDaemon(true);
        t.start();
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

