package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.service.FarmerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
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
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmers Directory list screen.
 * Handles search, status filtering, sorting, pagination, and action dispatching.
 */
public class FarmerListController {

    private static final Logger LOGGER = Logger.getLogger(FarmerListController.class.getName());

    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddFarmer;

    @FXML private Label lblStatTotalFarmers;
    @FXML private Label lblStatActiveFarmers;
    @FXML private Label lblStatTotalPayable;

    @FXML private HBox boxLoading;
    @FXML private TableView<Farmer> tblFarmers;
    @FXML private TableColumn<Farmer, String> colFarmerCode;
    @FXML private TableColumn<Farmer, String> colFarmerName;
    @FXML private TableColumn<Farmer, String> colMobile;
    @FXML private TableColumn<Farmer, String> colVillage;
    @FXML private TableColumn<Farmer, String> colTotalBills;
    @FXML private TableColumn<Farmer, String> colTotalPayable;
    @FXML private TableColumn<Farmer, String> colTotalPaid;
    @FXML private TableColumn<Farmer, String> colOutstanding;
    @FXML private TableColumn<Farmer, String> colStatus;
    @FXML private TableColumn<Farmer, Void> colActions;

    @FXML private Label lblRecordSummary;
    @FXML private ComboBox<Integer> cmbPageSize;
    @FXML private Button btnPrevPage;
    @FXML private Label lblPageIndicator;
    @FXML private Button btnNextPage;

    private final FarmerService farmerService = new FarmerService();
    private final ObservableList<Farmer> farmerList = FXCollections.observableArrayList();

    private int currentPage = 1;
    private int totalRecords = 0;
    private int totalPages = 1;

    @FXML
    public void initialize() {
        setupTableColumns();
        setupFilters();
        setupPagination();

        // Double-click row to view profile
        tblFarmers.setRowFactory(tv -> {
            TableRow<Farmer> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && (!row.isEmpty())) {
                    Farmer selected = row.getItem();
                    openFarmerProfile(selected.getId());
                }
            });
            return row;
        });

        // Search trigger on enter or text change
        txtSearch.setOnAction(e -> {
            currentPage = 1;
            loadFarmersAsync();
        });

        // Initial load
        loadFarmersAsync();
    }

    private void setupTableColumns() {
        colFarmerCode.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFarmerCode()));
        colFarmerName.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getName()));
        colMobile.setCellValueFactory(cellData -> {
            String m = cellData.getValue().getMobile();
            return new SimpleStringProperty(m != null && !m.isBlank() ? m : "-");
        });
        colVillage.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getVillage()));
        colTotalBills.setCellValueFactory(cellData -> new SimpleStringProperty(String.valueOf(cellData.getValue().getTotalBillsCount())));
        colTotalPayable.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedTotalPayable()));
        colTotalPaid.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedTotalPaid()));

        // Outstanding balance with conditional styling
        colOutstanding.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedOutstandingBalance()));
        colOutstanding.setCellFactory(col -> new TableCell<Farmer, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    Farmer f = getTableView().getItems().get(getIndex());
                    if (f.getOutstandingBalance().compareTo(BigDecimal.ZERO) > 0) {
                        setStyle("-fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-alignment: CENTER_RIGHT;");
                    } else if (f.getUnallocatedAdvance().compareTo(BigDecimal.ZERO) > 0) {
                        setStyle("-fx-text-fill: #1d4ed8; -fx-font-weight: bold; -fx-alignment: CENTER_RIGHT;");
                    } else {
                        setStyle("-fx-text-fill: #059669; -fx-alignment: CENTER_RIGHT;");
                    }
                }
            }
        });

        // Status badge column
        colStatus.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<Farmer, String>() {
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

        // Actions column with View, Edit, and Deactivate/Reactivate
        colActions.setCellFactory(col -> new TableCell<Farmer, Void>() {
            private final Button btnView = new Button("View");
            private final Button btnEdit = new Button("Edit");
            private final Button btnToggleStatus = new Button();
            private final HBox actionBox = new HBox(6.0, btnView, btnEdit, btnToggleStatus);

            {
                btnView.getStyleClass().addAll("btn", "btn-secondary");
                btnView.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnEdit.getStyleClass().addAll("btn", "btn-secondary");
                btnEdit.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnToggleStatus.getStyleClass().addAll("btn", "btn-secondary");
                btnToggleStatus.setStyle("-fx-font-size: 11px; -fx-padding: 4px 8px;");

                btnView.setOnAction(e -> {
                    Farmer f = getTableView().getItems().get(getIndex());
                    openFarmerProfile(f.getId());
                });

                btnEdit.setOnAction(e -> {
                    Farmer f = getTableView().getItems().get(getIndex());
                    openEditFarmerDialog(f);
                });

                btnToggleStatus.setOnAction(e -> {
                    Farmer f = getTableView().getItems().get(getIndex());
                    handleToggleFarmerStatus(f);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Farmer f = getTableView().getItems().get(getIndex());
                    if (f.isActive()) {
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

        tblFarmers.setItems(farmerList);
    }

    private void setupFilters() {
        cmbStatusFilter.setItems(FXCollections.observableArrayList("All Farmers", "Active Only", "Inactive Only"));
        cmbStatusFilter.setValue("All Farmers");
        cmbStatusFilter.valueProperty().addListener((obs, o, n) -> {
            currentPage = 1;
            loadFarmersAsync();
        });

        cmbSortBy.setItems(FXCollections.observableArrayList("Name (A-Z)", "Newest Registration", "Highest Outstanding"));
        cmbSortBy.setValue("Name (A-Z)");
        cmbSortBy.valueProperty().addListener((obs, o, n) -> {
            currentPage = 1;
            loadFarmersAsync();
        });
    }

    private void setupPagination() {
        cmbPageSize.setItems(FXCollections.observableArrayList(25, 50, 100));
        cmbPageSize.setValue(25);
        cmbPageSize.valueProperty().addListener((obs, o, n) -> {
            currentPage = 1;
            loadFarmersAsync();
        });
    }

    public void loadFarmersAsync() {
        boxLoading.setVisible(true);
        boxLoading.setManaged(true);
        btnRefresh.setDisable(true);

        String query = txtSearch.getText() != null ? txtSearch.getText().trim() : "";
        String statusOption = cmbStatusFilter.getValue();
        String statusFilter = "ALL";
        if ("Active Only".equalsIgnoreCase(statusOption)) {
            statusFilter = "ACTIVE";
        } else if ("Inactive Only".equalsIgnoreCase(statusOption)) {
            statusFilter = "INACTIVE";
        }

        String sortOption = cmbSortBy.getValue();
        String sortBy = "NAME";
        if ("Newest Registration".equalsIgnoreCase(sortOption)) {
            sortBy = "NEWEST";
        } else if ("Highest Outstanding".equalsIgnoreCase(sortOption)) {
            sortBy = "OUTSTANDING";
        }

        int pageSize = cmbPageSize.getValue() != null ? cmbPageSize.getValue() : 25;
        final String finalQuery = query;
        final String finalStatusFilter = statusFilter;
        final String finalSortBy = sortBy;

        Task<List<Farmer>> task = new Task<>() {
            private int count = 0;

            @Override
            protected List<Farmer> call() {
                count = farmerService.countFarmers(finalQuery, finalStatusFilter);
                return farmerService.searchFarmers(finalQuery, finalStatusFilter, finalSortBy, currentPage, pageSize);
            }

            @Override
            protected void succeeded() {
                totalRecords = count;
                farmerList.setAll(getValue());
                updatePaginationControls();
                updateStats();

                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
                btnRefresh.setDisable(false);
            }

            @Override
            protected void failed() {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
                btnRefresh.setDisable(false);
                LOGGER.log(Level.SEVERE, "Failed loading farmers", getException());
            }
        };

        Thread thread = new Thread(task, "farmer-list-loader");
        thread.setDaemon(true);
        thread.start();
    }

    private void updatePaginationControls() {
        int pageSize = cmbPageSize.getValue() != null ? cmbPageSize.getValue() : 25;
        totalPages = Math.max(1, (int) Math.ceil((double) totalRecords / pageSize));
        if (currentPage > totalPages) {
            currentPage = totalPages;
        }

        lblPageIndicator.setText(String.format("Page %d of %d", currentPage, totalPages));
        btnPrevPage.setDisable(currentPage <= 1);
        btnNextPage.setDisable(currentPage >= totalPages);

        int start = totalRecords == 0 ? 0 : (currentPage - 1) * pageSize + 1;
        int end = Math.min(start + farmerList.size() - 1, totalRecords);
        lblRecordSummary.setText(String.format("Showing %d to %d of %d farmers", start, end, totalRecords));
    }

    private void updateStats() {
        int activeCount = 0;
        BigDecimal totalPayable = BigDecimal.ZERO;

        for (Farmer f : farmerList) {
            if (f.isActive()) {
                activeCount++;
            }
            totalPayable = totalPayable.add(f.getOutstandingBalance());
        }

        lblStatTotalFarmers.setText(String.valueOf(totalRecords));
        lblStatActiveFarmers.setText(String.valueOf(activeCount));
        lblStatTotalPayable.setText(CurrencyFormatter.format(totalPayable));
    }

    @FXML
    private void handlePrevPage() {
        if (currentPage > 1) {
            currentPage--;
            loadFarmersAsync();
        }
    }

    @FXML
    private void handleNextPage() {
        if (currentPage < totalPages) {
            currentPage++;
            loadFarmersAsync();
        }
    }

    @FXML
    private void handleRefresh() {
        loadFarmersAsync();
    }

    @FXML
    private void handleClearSearch() {
        txtSearch.clear();
        currentPage = 1;
        loadFarmersAsync();
    }

    @FXML
    private void handleAddFarmer() {
        openEditFarmerDialog(null);
    }

    private void openEditFarmerDialog(Farmer farmer) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/farmer-form-dialog.fxml"));
            Parent root = loader.load();

            FarmerFormDialogController controller = loader.getController();
            controller.setFarmer(farmer);
            controller.setOnSaveSuccess(saved -> {
                loadFarmersAsync();
            });

            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setTitle(farmer == null ? "Register New Farmer" : "Edit Farmer Details");
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening farmer form dialog", e);
            showAlertDialog(Alert.AlertType.ERROR, "Dialog Error", "Unable to open farmer form: " + e.getMessage());
        }
    }

    private void openFarmerProfile(Long farmerId) {
        NavigationManager.getInstance().navigateToFarmerProfile(farmerId);
    }

    private void handleToggleFarmerStatus(Farmer farmer) {
        if (farmer.isActive()) {
            // Deactivate Confirmation with Balance Check
            boolean hasBalance = farmer.getOutstandingBalance().compareTo(BigDecimal.ZERO) > 0 ||
                                 farmer.getUnallocatedAdvance().compareTo(BigDecimal.ZERO) > 0;

            String alertText = "Are you sure you want to deactivate farmer: " + farmer.getName() + "?\n" +
                               "Inactive farmers cannot have new bills created.";
            if (hasBalance) {
                alertText += "\n\n⚠️ CAUTION: This farmer currently has an active financial balance!\n" +
                             "Outstanding Payable: " + farmer.getFormattedOutstandingBalance() + "\n" +
                             "Unallocated Advance: " + farmer.getFormattedUnallocatedAdvance() + "\n\n" +
                             "Deactivating will preserve all financial records, but do you confirm deactivation?";
            }

            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Confirm Deactivation");
            alert.setHeaderText("Deactivate Farmer Profile");
            alert.setContentText(alertText);

            Optional<ButtonType> result = alert.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                try {
                    farmerService.deactivateFarmer(farmer.getId(), true);
                    loadFarmersAsync();
                } catch (Exception e) {
                    showAlertDialog(Alert.AlertType.ERROR, "Deactivation Error", e.getMessage());
                }
            }
        } else {
            // Reactivate Confirmation
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Confirm Reactivation");
            alert.setHeaderText("Reactivate Farmer Profile");
            alert.setContentText("Reactivate " + farmer.getName() + " so new bills and payments can be issued?");

            Optional<ButtonType> result = alert.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                try {
                    farmerService.reactivateFarmer(farmer.getId());
                    loadFarmersAsync();
                } catch (Exception e) {
                    showAlertDialog(Alert.AlertType.ERROR, "Reactivation Error", e.getMessage());
                }
            }
        }
    }

    private void showAlertDialog(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}

