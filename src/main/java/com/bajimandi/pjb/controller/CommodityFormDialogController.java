package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.service.CommodityService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for Commodity Add / Edit modal dialog.
 */
public class CommodityFormDialogController {

    private static final Logger LOGGER = Logger.getLogger(CommodityFormDialogController.class.getName());

    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;

    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;

    @FXML private TextField txtCommodityName;
    @FXML private TextField txtMarathiName;
    @FXML private ComboBox<String> cmbUnit;
    @FXML private TextArea txtDescription;
    @FXML private ComboBox<String> cmbStatus;

    @FXML private Button btnCancel;
    @FXML private Button btnSave;

    private final CommodityService commodityService = new CommodityService();
    private Commodity currentCommodity;
    private boolean isEditMode = false;
    private Consumer<Commodity> onSaveCallback;

    @FXML
    public void initialize() {
        cmbUnit.setItems(FXCollections.observableArrayList("KG", "BAG", "QUINTAL", "CRATE", "BOX", "BUNDLE", "TON"));
        cmbUnit.setValue("KG");

        cmbStatus.setItems(FXCollections.observableArrayList("ACTIVE", "INACTIVE"));
        cmbStatus.setValue("ACTIVE");

        // Clear error banners upon typing
        txtCommodityName.textProperty().addListener((obs, o, n) -> hideError());
        txtMarathiName.textProperty().addListener((obs, o, n) -> hideError());
        cmbUnit.valueProperty().addListener((obs, o, n) -> hideError());
    }

    /**
     * Pre-populates the form for editing an existing commodity, or prepares for a new commodity.
     *
     * @param commodity Commodity to edit, or null for new registration.
     */
    public void setCommodity(Commodity commodity) {
        this.currentCommodity = commodity;
        this.isEditMode = (commodity != null && commodity.getId() != null);

        if (isEditMode) {
            lblDialogTitle.setText("Edit Commodity / माल प्रकार संपादन");
            lblDialogSubtitle.setText("Update name, unit, Marathi translation, and status");
            btnSave.setText("Update Commodity");

            txtCommodityName.setText(commodity.getName());
            txtMarathiName.setText(commodity.getMarathiName());
            cmbUnit.setValue(commodity.getUnit() != null ? commodity.getUnit().toUpperCase() : "KG");
            txtDescription.setText(commodity.getDescription());
            cmbStatus.setValue(commodity.getStatus() != null ? commodity.getStatus() : "ACTIVE");
        } else {
            lblDialogTitle.setText("Add New Commodity / नवीन माल प्रकार");
            lblDialogSubtitle.setText("Enter agricultural produce details, Marathi name, and standard unit");
            btnSave.setText("Save Commodity");
            cmbUnit.setValue("KG");
            cmbStatus.setValue("ACTIVE");
        }
    }

    public void setOnSaveSuccess(Consumer<Commodity> callback) {
        this.onSaveCallback = callback;
    }

    @FXML
    private void handleSave() {
        hideError();

        String name = txtCommodityName.getText() != null ? txtCommodityName.getText().trim() : "";
        String marathiName = txtMarathiName.getText() != null ? txtMarathiName.getText().trim() : "";
        String unit = cmbUnit.getValue() != null ? cmbUnit.getValue().trim().toUpperCase() : "KG";
        String description = txtDescription.getText() != null ? txtDescription.getText().trim() : "";
        String status = cmbStatus.getValue() != null ? cmbStatus.getValue() : "ACTIVE";

        if (name.isEmpty()) {
            showError("Commodity name is required.");
            txtCommodityName.requestFocus();
            return;
        }

        if (unit.isEmpty()) {
            showError("Unit of measure is required (e.g. KG, BAG, QUINTAL).");
            cmbUnit.requestFocus();
            return;
        }

        btnSave.setDisable(true);

        try {
            Commodity commodityToSave = isEditMode ? currentCommodity : new Commodity();
            commodityToSave.setName(name);
            commodityToSave.setMarathiName(marathiName.isEmpty() ? null : marathiName);
            commodityToSave.setUnit(unit);
            commodityToSave.setDescription(description.isEmpty() ? null : description);
            commodityToSave.setStatus(status);

            if (isEditMode) {
                commodityService.updateCommodity(commodityToSave);
            } else {
                commodityToSave = commodityService.registerCommodity(commodityToSave);
            }

            if (onSaveCallback != null) {
                onSaveCallback.accept(commodityToSave);
            }

            closeStage();

        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            btnSave.setDisable(false);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error saving commodity", e);
            showError("Failed to save commodity: " + e.getMessage());
            btnSave.setDisable(false);
        }
    }

    @FXML
    private void handleCancel() {
        closeStage();
    }

    private void showError(String message) {
        lblErrorMessage.setText(message);
        bannerError.setVisible(true);
        bannerError.setManaged(true);
    }

    private void hideError() {
        bannerError.setVisible(false);
        bannerError.setManaged(false);
    }

    private void closeStage() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }
}

