package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.service.CommodityService;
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
 * Controller for the Commodity Management screen.
 * Handles produce listing, searching, filtering, adding, editing, and deactivating commodities.
 */
public class CommodityController {

    private static final Logger LOGGER = Logger.getLogger(CommodityController.class.getName());

    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddCommodity;

    @FXML private Label lblStatTotal;
    @FXML private Label lblStatActive;
    @FXML private Label lblStatInactive;

    @FXML private HBox boxLoading;
    @FXML private TableView<Commodity> tblCommodities;
    @FXML private TableColumn<Commodity, String> colCode;
    @FXML private TableColumn<Commodity, String> colName;
    @FXML private TableColumn<Commodity, String> colMarathiName;
    @FXML private TableColumn<Commodity, String> colUnit;
    @FXML private TableColumn<Commodity, String> colDescription;
    @FXML private TableColumn<Commodity, String> colStatus;
    @FXML private TableColumn<Commodity, String> colCreatedAt;
    @FXML private TableColumn<Commodity, Void> colActions;

    @FXML private Label lblRecordSummary;

    private final CommodityService commodityService = new CommodityService();
    private final ObservableList<Commodity> commodityList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        setupTableColumns();
        setupFilters();

        // Search trigger on enter or clear
        txtSearch.setOnAction(e -> loadCommoditiesAsync());

        // Initial load
        loadCommoditiesAsync();
    }

    private void setupTableColumns() {
        colCode.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCode()));
        colName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));
        colMarathiName.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getMarathiName() != null ? data.getValue().getMarathiName() : "-"));
        colUnit.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getUnit()));
        colDescription.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getDescription() != null ? data.getValue().getDescription() : "-"));

        colCreatedAt.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCreatedAt()));

        // Status badge column
        colStatus.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<Commodity, String>() {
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
        colActions.setCellFactory(col -> new TableCell<Commodity, Void>() {
            private final Button btnEdit = new Button("Edit");
            private final Button btnToggleStatus = new Button();
            private final HBox actionBox = new HBox(6.0, btnEdit, btnToggleStatus);

            {
                btnEdit.getStyleClass().addAll("btn", "btn-secondary");
                btnEdit.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnToggleStatus.getStyleClass().addAll("btn", "btn-secondary");
                btnToggleStatus.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnEdit.setOnAction(e -> {
                    Commodity c = getTableView().getItems().get(getIndex());
                    openEditCommodityDialog(c);
                });

                btnToggleStatus.setOnAction(e -> {
                    Commodity c = getTableView().getItems().get(getIndex());
                    handleToggleStatus(c);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Commodity c = getTableView().getItems().get(getIndex());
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

        tblCommodities.setItems(commodityList);
    }

    private void setupFilters() {
        cmbStatusFilter.setItems(FXCollections.observableArrayList("All Commodities", "Active Only", "Inactive Only"));
        cmbStatusFilter.setValue("All Commodities");
        cmbStatusFilter.valueProperty().addListener((obs, o, n) -> loadCommoditiesAsync());

        cmbSortBy.setItems(FXCollections.observableArrayList("Name (A-Z)", "Newest First"));
        cmbSortBy.setValue("Name (A-Z)");
        cmbSortBy.valueProperty().addListener((obs, o, n) -> loadCommoditiesAsync());
    }

    /**
     * Loads commodities from the database in a background task to prevent UI freeze.
     */
    public void loadCommoditiesAsync() {
        if (boxLoading != null) {
            boxLoading.setVisible(true);
            boxLoading.setManaged(true);
        }

        String searchRaw = txtSearch != null ? txtSearch.getText() : null;
        String query = (searchRaw != null && !searchRaw.isBlank()) ? searchRaw.trim() : null;

        String statusSelection = cmbStatusFilter != null ? cmbStatusFilter.getValue() : "All Commodities";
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

        Task<List<Commodity>> loadTask = new Task<>() {
            @Override
            protected List<Commodity> call() {
                return commodityService.searchCommodities(query, finalStatusFilter, finalSortBy);
            }
        };

        loadTask.setOnSucceeded(e -> {
            List<Commodity> results = loadTask.getValue();
            commodityList.setAll(results);

            // Compute Stats
            int total = results.size();
            long activeCount = results.stream().filter(Commodity::isActive).count();
            long inactiveCount = total - activeCount;

            // If filtered, fetch full counts for KPIs
            if (!"ALL".equalsIgnoreCase(finalStatusFilter) || query != null) {
                Task<List<Commodity>> allTask = new Task<>() {
                    @Override
                    protected List<Commodity> call() {
                        return commodityService.getAllCommodities();
                    }
                };
                allTask.setOnSucceeded(ev -> {
                    List<Commodity> all = allTask.getValue();
                    long allActive = all.stream().filter(Commodity::isActive).count();
                    updateKpis(all.size(), allActive, all.size() - allActive);
                });
                new Thread(allTask).start();
            } else {
                updateKpis(total, activeCount, inactiveCount);
            }

            if (lblRecordSummary != null) {
                lblRecordSummary.setText("Showing " + results.size() + " commodity record(s)");
            }

            if (boxLoading != null) {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
            }
        });

        loadTask.setOnFailed(e -> {
            LOGGER.log(Level.SEVERE, "Failed to load commodities", loadTask.getException());
            if (boxLoading != null) {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
            }
            showErrorMessage("Error Loading Commodities", "Failed to retrieve commodity list from local database:\n" +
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
        loadCommoditiesAsync();
    }

    @FXML
    private void handleRefresh() {
        loadCommoditiesAsync();
    }

    @FXML
    private void handleAddCommodity() {
        openEditCommodityDialog(null);
    }

    private void openEditCommodityDialog(Commodity commodity) {
        try {
            URL fxmlUrl = getClass().getResource("/com/bajimandi/pjb/view/fxml/commodity-form-dialog.fxml");
            if (fxmlUrl == null) {
                showErrorMessage("Error", "Could not find commodity form FXML file.");
                return;
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            CommodityFormDialogController dialogController = loader.getController();
            dialogController.setCommodity(commodity);
            dialogController.setOnSaveSuccess(saved -> {
                loadCommoditiesAsync();
            });

            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setTitle(commodity == null ? "Add New Commodity" : "Edit Commodity");
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to open commodity form dialog", e);
            showErrorMessage("Error", "Could not open dialog: " + e.getMessage());
        }
    }

    private void handleToggleStatus(Commodity commodity) {
        if (commodity == null || commodity.getId() == null) return;

        if (commodity.isActive()) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Deactivate Commodity");
            confirm.setHeaderText("Deactivate produce: " + commodity.getName() + " (" + commodity.getFormattedCode() + ")?");
            confirm.setContentText("Inactive commodities cannot be selected for new mandi bills or sales.\n" +
                    "Existing bills, ledger records, and reports will preserve historical data.");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        commodityService.deactivateCommodity(commodity.getId());
                        return null;
                    }
                };
                task.setOnSucceeded(e -> loadCommoditiesAsync());
                task.setOnFailed(e -> showErrorMessage("Deactivation Failed", task.getException().getMessage()));
                new Thread(task).start();
            }
        } else {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Reactivate Commodity");
            confirm.setHeaderText("Reactivate produce: " + commodity.getName() + " (" + commodity.getFormattedCode() + ")?");
            confirm.setContentText("This commodity will immediately become available for selection in new mandi bills and customer sales.");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        commodityService.reactivateCommodity(commodity.getId());
                        return null;
                    }
                };
                task.setOnSucceeded(e -> loadCommoditiesAsync());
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

