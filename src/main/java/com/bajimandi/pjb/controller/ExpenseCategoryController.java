package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.ExpenseCategory;
import com.bajimandi.pjb.service.ExpenseCategoryService;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Expense Category Management screen.
 * Handles expense deductions listing, searching, filtering, adding, editing, and deactivating categories.
 */
public class ExpenseCategoryController {

    private static final Logger LOGGER = Logger.getLogger(ExpenseCategoryController.class.getName());

    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddCategory;

    @FXML private Label lblStatTotal;
    @FXML private Label lblStatActive;
    @FXML private Label lblStatInactive;

    @FXML private HBox boxLoading;
    @FXML private TableView<ExpenseCategory> tblCategories;
    @FXML private TableColumn<ExpenseCategory, String> colCode;
    @FXML private TableColumn<ExpenseCategory, String> colName;
    @FXML private TableColumn<ExpenseCategory, String> colMarathiName;
    @FXML private TableColumn<ExpenseCategory, String> colDescription;
    @FXML private TableColumn<ExpenseCategory, String> colStatus;
    @FXML private TableColumn<ExpenseCategory, String> colCreatedAt;
    @FXML private TableColumn<ExpenseCategory, Void> colActions;

    @FXML private Label lblRecordSummary;

    private final ExpenseCategoryService expenseCategoryService = new ExpenseCategoryService();
    private final ObservableList<ExpenseCategory> categoryList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        setupTableColumns();
        setupFilters();

        // Search trigger on enter
        txtSearch.setOnAction(e -> loadExpenseCategoriesAsync());

        // Initial load
        loadExpenseCategoriesAsync();
    }

    private void setupTableColumns() {
        colCode.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCode()));
        colName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCategoryName()));
        colMarathiName.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getMarathiName() != null ? data.getValue().getMarathiName() : "-"));
        colDescription.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getDescription() != null ? data.getValue().getDescription() : "-"));

        colCreatedAt.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCreatedAt()));

        // Status badge column
        colStatus.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<ExpenseCategory, String>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                } else {
                    Label badge = new Label(status);
                    badge.getStyleClass().add("badge");
                    if ("ACTIVE".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #64748b; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
                    }
                    setGraphic(badge);
                }
            }
        });

        // Action Buttons Column: Edit and Deactivate / Reactivate
        colActions.setCellFactory(col -> new TableCell<ExpenseCategory, Void>() {
            private final Button btnEdit = new Button("Edit");
            private final Button btnToggleStatus = new Button();
            private final HBox actionBox = new HBox(6.0, btnEdit, btnToggleStatus);

            {
                btnEdit.getStyleClass().addAll("btn", "btn-secondary");
                btnEdit.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnToggleStatus.getStyleClass().addAll("btn", "btn-secondary");
                btnToggleStatus.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnEdit.setOnAction(e -> {
                    ExpenseCategory c = getTableView().getItems().get(getIndex());
                    openEditCategoryDialog(c);
                });

                btnToggleStatus.setOnAction(e -> {
                    ExpenseCategory c = getTableView().getItems().get(getIndex());
                    handleToggleStatus(c);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    ExpenseCategory c = getTableView().getItems().get(getIndex());
                    if (c.isActive()) {
                        btnToggleStatus.setText("Deactivate");
                        btnToggleStatus.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px; -fx-text-fill: #ef4444;");
                    } else {
                        btnToggleStatus.setText("Reactivate");
                        btnToggleStatus.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px; -fx-text-fill: #10b981;");
                    }
                    setGraphic(actionBox);
                }
            }
        });

        tblCategories.setItems(categoryList);
    }

    private void setupFilters() {
        cmbStatusFilter.setItems(FXCollections.observableArrayList("All Categories", "Active Only", "Inactive Only"));
        cmbStatusFilter.setValue("All Categories");
        cmbStatusFilter.valueProperty().addListener((obs, o, n) -> loadExpenseCategoriesAsync());

        cmbSortBy.setItems(FXCollections.observableArrayList("Name (A-Z)", "Newest First"));
        cmbSortBy.setValue("Name (A-Z)");
        cmbSortBy.valueProperty().addListener((obs, o, n) -> loadExpenseCategoriesAsync());
    }

    /**
     * Loads categories from the database in a background task to prevent UI freeze.
     */
    public void loadExpenseCategoriesAsync() {
        if (boxLoading != null) {
            boxLoading.setVisible(true);
            boxLoading.setManaged(true);
        }

        String searchRaw = txtSearch != null ? txtSearch.getText() : null;
        String query = (searchRaw != null && !searchRaw.isBlank()) ? searchRaw.trim() : null;

        String statusSelection = cmbStatusFilter != null ? cmbStatusFilter.getValue() : "All Categories";
        String statusFilter = "ALL";
        if ("Active Only".equalsIgnoreCase(statusSelection)) {
            statusFilter = "ACTIVE";
        } else if ("Inactive Only".equalsIgnoreCase(statusSelection)) {
            statusFilter = "INACTIVE";
        }

        String sortSelection = cmbSortBy != null ? cmbSortBy.getValue() : "Name (A-Z)";
        String sortBy = "NEWEST".equalsIgnoreCase(sortSelection) || "Newest First".equalsIgnoreCase(sortSelection)
                ? "NEWEST" : "NAME";

        final String finalStatusFilter = statusFilter;
        final String finalSortBy = sortBy;

        Task<List<ExpenseCategory>> loadTask = new Task<>() {
            @Override
            protected List<ExpenseCategory> call() {
                return expenseCategoryService.searchCategories(query, finalStatusFilter, finalSortBy);
            }
        };

        loadTask.setOnSucceeded(e -> {
            List<ExpenseCategory> results = loadTask.getValue();
            categoryList.setAll(results);

            // Compute Stats
            int total = results.size();
            long activeCount = results.stream().filter(ExpenseCategory::isActive).count();
            long inactiveCount = total - activeCount;

            // If filtered, fetch full counts for KPIs
            if (!"ALL".equalsIgnoreCase(finalStatusFilter) || query != null) {
                Task<List<ExpenseCategory>> allTask = new Task<>() {
                    @Override
                    protected List<ExpenseCategory> call() {
                        return expenseCategoryService.getAllCategories();
                    }
                };
                allTask.setOnSucceeded(ev -> {
                    List<ExpenseCategory> all = allTask.getValue();
                    long allActive = all.stream().filter(ExpenseCategory::isActive).count();
                    updateKpis(all.size(), allActive, all.size() - allActive);
                });
                new Thread(allTask).start();
            } else {
                updateKpis(total, activeCount, inactiveCount);
            }

            if (lblRecordSummary != null) {
                lblRecordSummary.setText("Showing " + results.size() + " category record(s)");
            }

            if (boxLoading != null) {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
            }
        });

        loadTask.setOnFailed(e -> {
            LOGGER.log(Level.SEVERE, "Failed to load expense categories", loadTask.getException());
            if (boxLoading != null) {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
            }
            showErrorMessage("Error Loading Expense Categories", "Failed to retrieve expense category list from local database:\n" +
                    loadTask.getException().getMessage());
        });

        new Thread(loadTask).start();
    }

    private void updateKpis(long total, long active, long inactive) {
        if (lblStatTotal != null) lblStatTotal.setText(String.valueOf(total));
        if (lblStatActive != null) lblStatActive.setText(String.valueOf(active));
        if (lblStatInactive != null) lblStatInactive.setText(String.valueOf(inactive));
    }

    @FXML
    private void handleClearSearch() {
        if (txtSearch != null) {
            txtSearch.clear();
        }
        loadExpenseCategoriesAsync();
    }

    @FXML
    private void handleRefresh() {
        loadExpenseCategoriesAsync();
    }

    @FXML
    private void handleAddCategory() {
        openEditCategoryDialog(null);
    }

    private void openEditCategoryDialog(ExpenseCategory category) {
        try {
            URL fxmlUrl = getClass().getResource("/com/bajimandi/pjb/view/fxml/expense-category-form-dialog.fxml");
            if (fxmlUrl == null) {
                showErrorMessage("Error", "Could not find expense category form FXML file.");
                return;
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            ExpenseCategoryFormDialogController dialogController = loader.getController();
            dialogController.setCategory(category);
            dialogController.setOnSaveSuccess(saved -> {
                loadExpenseCategoriesAsync();
            });

            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setTitle(category == null ? "Add Expense Category" : "Edit Expense Category");
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to open expense category form dialog", e);
            showErrorMessage("Error", "Could not open dialog: " + e.getMessage());
        }
    }

    private void handleToggleStatus(ExpenseCategory category) {
        if (category == null || category.getId() == null) return;

        if (category.isActive()) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Deactivate Expense Category");
            confirm.setHeaderText("Deactivate category: " + category.getCategoryName() + " (" + category.getFormattedCode() + ")?");
            confirm.setContentText("Inactive categories cannot be deducted from newly created mandi bills.\n" +
                    "Existing bills and expense reports will preserve historical deduction details.");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        expenseCategoryService.deactivateCategory(category.getId());
                        return null;
                    }
                };
                task.setOnSucceeded(e -> loadExpenseCategoriesAsync());
                task.setOnFailed(e -> showErrorMessage("Deactivation Failed", task.getException().getMessage()));
                new Thread(task).start();
            }
        } else {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Reactivate Expense Category");
            confirm.setHeaderText("Reactivate category: " + category.getCategoryName() + " (" + category.getFormattedCode() + ")?");
            confirm.setContentText("This category will immediately become available for selection during mandi bill creation.");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        expenseCategoryService.reactivateCategory(category.getId());
                        return null;
                    }
                };
                task.setOnSucceeded(e -> loadExpenseCategoriesAsync());
                task.setOnFailed(e -> showErrorMessage("Reactivation Failed", task.getException().getMessage()));
                new Thread(task).start();
            }
        }
    }

    private void showErrorMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

