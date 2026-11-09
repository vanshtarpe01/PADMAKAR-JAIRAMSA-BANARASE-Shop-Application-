package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.ExpenseCategory;
import com.bajimandi.pjb.service.ExpenseCategoryService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for Expense Category Add / Edit modal dialog.
 */
public class ExpenseCategoryFormDialogController {

    private static final Logger LOGGER = Logger.getLogger(ExpenseCategoryFormDialogController.class.getName());

    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;

    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;

    @FXML private TextField txtCategoryName;
    @FXML private TextField txtMarathiName;
    @FXML private TextArea txtDescription;
    @FXML private ComboBox<String> cmbStatus;

    @FXML private Button btnCancel;
    @FXML private Button btnSave;

    private final ExpenseCategoryService expenseCategoryService = new ExpenseCategoryService();
    private ExpenseCategory currentCategory;
    private boolean isEditMode = false;
    private Consumer<ExpenseCategory> onSaveCallback;

    @FXML
    public void initialize() {
        cmbStatus.setItems(FXCollections.observableArrayList("ACTIVE", "INACTIVE"));
        cmbStatus.setValue("ACTIVE");

        // Clear error banners upon typing
        txtCategoryName.textProperty().addListener((obs, o, n) -> hideError());
        txtMarathiName.textProperty().addListener((obs, o, n) -> hideError());
    }

    /**
     * Pre-populates the form for editing an existing category, or prepares for a new category.
     *
     * @param category Category to edit, or null for new registration.
     */
    public void setCategory(ExpenseCategory category) {
        this.currentCategory = category;
        this.isEditMode = (category != null && category.getId() != null);

        if (isEditMode) {
            lblDialogTitle.setText("Edit Expense Category / खर्च प्रकार संपादन");
            lblDialogSubtitle.setText("Update name, Marathi translation, notes, and status");
            btnSave.setText("Update Category");

            txtCategoryName.setText(category.getCategoryName());
            txtMarathiName.setText(category.getMarathiName());
            txtDescription.setText(category.getDescription());
            cmbStatus.setValue(category.getStatus() != null ? category.getStatus() : "ACTIVE");
        } else {
            lblDialogTitle.setText("Add Expense Category / नवीन खर्च प्रकार");
            lblDialogSubtitle.setText("Standard deduction category for farmer mandi bills");
            btnSave.setText("Save Category");
            cmbStatus.setValue("ACTIVE");
        }
    }

    public void setOnSaveSuccess(Consumer<ExpenseCategory> callback) {
        this.onSaveCallback = callback;
    }

    @FXML
    private void handleSave() {
        hideError();

        String name = txtCategoryName.getText() != null ? txtCategoryName.getText().trim() : "";
        String marathiName = txtMarathiName.getText() != null ? txtMarathiName.getText().trim() : "";
        String description = txtDescription.getText() != null ? txtDescription.getText().trim() : "";
        String status = cmbStatus.getValue() != null ? cmbStatus.getValue() : "ACTIVE";

        if (name.isEmpty()) {
            showError("Expense category name is required.");
            txtCategoryName.requestFocus();
            return;
        }

        btnSave.setDisable(true);

        try {
            ExpenseCategory categoryToSave = isEditMode ? currentCategory : new ExpenseCategory();
            categoryToSave.setCategoryName(name);
            categoryToSave.setMarathiName(marathiName.isEmpty() ? null : marathiName);
            categoryToSave.setDescription(description.isEmpty() ? null : description);
            categoryToSave.setStatus(status);

            if (isEditMode) {
                expenseCategoryService.updateCategory(categoryToSave);
            } else {
                categoryToSave = expenseCategoryService.registerCategory(categoryToSave);
            }

            if (onSaveCallback != null) {
                onSaveCallback.accept(categoryToSave);
            }

            closeStage();

        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            btnSave.setDisable(false);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error saving expense category", e);
            showError("Failed to save expense category: " + e.getMessage());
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

