package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.service.FarmerService;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for Farmer registration and edit dialog modal.
 */
public class FarmerFormDialogController {

    private static final Logger LOGGER = Logger.getLogger(FarmerFormDialogController.class.getName());

    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;

    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;

    @FXML private VBox bannerWarning;
    @FXML private Label lblWarningMessage;
    @FXML private CheckBox chkConfirmDuplicate;

    @FXML private TextField txtFarmerName;
    @FXML private TextField txtMobileNumber;
    @FXML private TextField txtVillage;
    @FXML private TextArea txtAddress;
    @FXML private TextArea txtNotes;
    @FXML private ComboBox<String> cmbStatus;

    @FXML private Button btnCancel;
    @FXML private Button btnSave;

    private final FarmerService farmerService = new FarmerService();
    private Farmer currentFarmer;
    private boolean isEditMode = false;
    private Consumer<Farmer> onSaveCallback;

    @FXML
    public void initialize() {
        cmbStatus.setItems(FXCollections.observableArrayList("ACTIVE", "INACTIVE"));
        cmbStatus.setValue("ACTIVE");

        // Clear error banners upon typing
        txtFarmerName.textProperty().addListener((obs, o, n) -> hideError());
        txtVillage.textProperty().addListener((obs, o, n) -> hideError());
        txtMobileNumber.textProperty().addListener((obs, o, n) -> hideError());
    }

    /**
     * Initializes the form with a farmer to edit, or null for registering a new farmer.
     *
     * @param farmer Farmer to edit, or null for new registration.
     */
    public void setFarmer(Farmer farmer) {
        this.currentFarmer = farmer;
        this.isEditMode = (farmer != null && farmer.getId() != null);

        if (isEditMode) {
            lblDialogTitle.setText("Edit Farmer Details / शेतकरी माहिती संपादन");
            lblDialogSubtitle.setText("Update contact, village, and status for " + farmer.getName());
            btnSave.setText("Update Farmer");

            txtFarmerName.setText(farmer.getName());
            txtMobileNumber.setText(farmer.getMobile());
            txtVillage.setText(farmer.getVillage());
            txtAddress.setText(farmer.getAddress());
            txtNotes.setText(farmer.getNotes());
            cmbStatus.setValue(farmer.getStatus() != null ? farmer.getStatus() : "ACTIVE");
        } else {
            lblDialogTitle.setText("Register New Farmer / नवीन शेतकरी नोंदणी");
            lblDialogSubtitle.setText("Fill in farmer contact and village details");
            btnSave.setText("Save Farmer");
            cmbStatus.setValue("ACTIVE");
        }
    }

    public void setOnSaveSuccess(Consumer<Farmer> callback) {
        this.onSaveCallback = callback;
    }

    @FXML
    private void handleSave() {
        hideError();

        String name = txtFarmerName.getText() != null ? txtFarmerName.getText().trim() : "";
        String mobile = txtMobileNumber.getText() != null ? txtMobileNumber.getText().trim() : "";
        String village = txtVillage.getText() != null ? txtVillage.getText().trim() : "";
        String address = txtAddress.getText() != null ? txtAddress.getText().trim() : "";
        String notes = txtNotes.getText() != null ? txtNotes.getText().trim() : "";
        String status = cmbStatus.getValue() != null ? cmbStatus.getValue() : "ACTIVE";

        if (name.isEmpty()) {
            showError("Farmer Name is required.");
            txtFarmerName.requestFocus();
            return;
        }

        if (village.isEmpty()) {
            showError("Village / Town is required.");
            txtVillage.requestFocus();
            return;
        }

        Farmer farmerToSave = isEditMode ? currentFarmer : new Farmer();
        farmerToSave.setName(name);
        farmerToSave.setMobile(mobile);
        farmerToSave.setVillage(village);
        farmerToSave.setAddress(address);
        farmerToSave.setNotes(notes);
        farmerToSave.setStatus(status);

        // Check for duplicates
        if (!chkConfirmDuplicate.isSelected()) {
            List<Farmer> duplicates = farmerService.checkDuplicates(farmerToSave);
            if (!duplicates.isEmpty()) {
                StringBuilder sb = new StringBuilder("Notice: Found existing farmer(s) with matching contact or name:\n");
                for (Farmer d : duplicates) {
                    sb.append("• ").append(d.getName()).append(" (Village: ").append(d.getVillage())
                      .append(", Mobile: ").append(d.getMobile() != null ? d.getMobile() : "N/A").append(")\n");
                }
                sb.append("Check the confirmation box below if you wish to proceed.");
                showWarning(sb.toString().trim());
                return;
            }
        }

        btnSave.setDisable(true);
        btnSave.setText("Saving...");

        try {
            if (isEditMode) {
                farmerService.updateFarmer(farmerToSave);
            } else {
                farmerToSave = farmerService.registerFarmer(farmerToSave);
            }

            if (onSaveCallback != null) {
                onSaveCallback.accept(farmerToSave);
            }

            closeStage();

        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Validation error saving farmer: " + e.getMessage());
            showError(e.getMessage());
            btnSave.setDisable(false);
            btnSave.setText(isEditMode ? "Update Farmer" : "Save Farmer");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed saving farmer: " + e.getMessage(), e);
            showError("An error occurred while saving: " + e.getMessage());
            btnSave.setDisable(false);
            btnSave.setText(isEditMode ? "Update Farmer" : "Save Farmer");
        }
    }

    @FXML
    private void handleCancel() {
        closeStage();
    }

    private void showError(String msg) {
        lblErrorMessage.setText(msg);
        bannerError.setVisible(true);
        bannerError.setManaged(true);
    }

    private void hideError() {
        bannerError.setVisible(false);
        bannerError.setManaged(false);
    }

    private void showWarning(String msg) {
        lblWarningMessage.setText(msg);
        bannerWarning.setVisible(true);
        bannerWarning.setManaged(true);
    }

    private void closeStage() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }
}

