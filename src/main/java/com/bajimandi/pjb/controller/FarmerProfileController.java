package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerFinancialSummary;
import com.bajimandi.pjb.model.FarmerLedgerItem;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmer Profile screen.
 * Displays personal details, financial summary cards, and chronological ledger with running balance.
 */
public class FarmerProfileController {

    private static final Logger LOGGER = Logger.getLogger(FarmerProfileController.class.getName());

    @FXML private Button btnBack;
    @FXML private Label lblFarmerName;
    @FXML private Label lblFarmerCode;
    @FXML private Label lblStatusBadge;
    @FXML private Label lblFarmerLocation;
    @FXML private Button btnEditFarmer;
    @FXML private Button btnToggleStatus;

    // Financial KPI Cards
    @FXML private Label lblTotalBillsAmount;
    @FXML private Label lblFinalizedBillsCount;
    @FXML private Label lblTotalPayments;
    @FXML private Label lblOutstandingPayable;
    @FXML private Label lblUnallocatedAdvance;

    // Personal Info Labels
    @FXML private Label lblProfileId;
    @FXML private Label lblProfileCreated;
    @FXML private Label lblProfileMobile;
    @FXML private Label lblProfileVillage;
    @FXML private Label lblProfileAddress;
    @FXML private Label lblProfileNotes;

    // Ledger Filter Controls
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private ComboBox<String> cmbTransactionType;
    @FXML private Button btnApplyFilter;
    @FXML private Button btnClearFilter;
    @FXML private HBox boxLedgerLoading;

    // Ledger Table & Columns
    @FXML private TableView<FarmerLedgerItem> tblLedger;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerDate;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerType;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerRef;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerDesc;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerDebit;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerCredit;
    @FXML private TableColumn<FarmerLedgerItem, String> colLedgerBalance;

    // Ledger Summary Footer
    @FXML private Label lblLedgerTotalDebit;
    @FXML private Label lblLedgerTotalCredit;
    @FXML private Label lblLedgerNetBalance;

    private final FarmerService farmerService = new FarmerService();
    private final ObservableList<FarmerLedgerItem> ledgerItems = FXCollections.observableArrayList();
    private Long currentFarmerId;
    private Farmer currentFarmer;

    @FXML
    public void initialize() {
        setupLedgerTable();
        cmbTransactionType.setItems(FXCollections.observableArrayList("All Transactions", "Bills Only", "Payments Only"));
        cmbTransactionType.setValue("All Transactions");
    }

    private void setupLedgerTable() {
        colLedgerDate.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedDate()));

        colLedgerType.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getTransactionType()));
        colLedgerType.setCellFactory(col -> new TableCell<FarmerLedgerItem, String>() {
            @Override
            protected void updateItem(String type, boolean empty) {
                super.updateItem(type, empty);
                if (empty || type == null) {
                    setGraphic(null);
                } else {
                    Label badge = new Label(type);
                    badge.getStyleClass().add("badge");
                    if ("BILL".equalsIgnoreCase(type)) {
                        badge.setStyle("-fx-background-color: #dbeafe; -fx-text-fill: #1d4ed8; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
                    }
                    setGraphic(badge);
                }
            }
        });

        colLedgerRef.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getReferenceNo()));
        colLedgerDesc.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getDescription()));
        colLedgerDebit.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedDebit()));
        colLedgerCredit.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedCredit()));

        colLedgerBalance.setCellValueFactory(cellData -> new SimpleStringProperty(cellData.getValue().getFormattedRunningBalance()));
        colLedgerBalance.setCellFactory(col -> new TableCell<FarmerLedgerItem, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    FarmerLedgerItem rowItem = getTableView().getItems().get(getIndex());
                    if (rowItem.getRunningBalance().compareTo(BigDecimal.ZERO) > 0) {
                        setStyle("-fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-alignment: CENTER_RIGHT;");
                    } else if (rowItem.getRunningBalance().compareTo(BigDecimal.ZERO) < 0) {
                        setStyle("-fx-text-fill: #1d4ed8; -fx-font-weight: bold; -fx-alignment: CENTER_RIGHT;");
                    } else {
                        setStyle("-fx-text-fill: #059669; -fx-alignment: CENTER_RIGHT;");
                    }
                }
            }
        });

        tblLedger.setItems(ledgerItems);
    }

    /**
     * Loads the farmer profile and ledger for the specified farmer ID.
     *
     * @param farmerId The farmer ID to load.
     */
    public void loadFarmer(Long farmerId) {
        if (farmerId == null) {
            return;
        }
        this.currentFarmerId = farmerId;

        // Async load personal details and financial summary
        Task<FarmerDataWrapper> task = new Task<>() {
            @Override
            protected FarmerDataWrapper call() {
                Optional<Farmer> farmerOpt = farmerService.getFarmerById(farmerId);
                FarmerFinancialSummary summary = farmerService.getFinancialSummary(farmerId);
                return new FarmerDataWrapper(farmerOpt.orElse(null), summary);
            }

            @Override
            protected void succeeded() {
                FarmerDataWrapper data = getValue();
                if (data.farmer != null) {
                    currentFarmer = data.farmer;
                    renderFarmerDetails(data.farmer, data.summary);
                    loadLedgerAsync();
                } else {
                    showAlertDialog(Alert.AlertType.ERROR, "Not Found", "Farmer record not found for ID: " + farmerId);
                    handleBack();
                }
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed loading farmer profile: " + farmerId, getException());
                showAlertDialog(Alert.AlertType.ERROR, "Database Error", "Failed loading farmer data: " + getException().getMessage());
            }
        };

        Thread thread = new Thread(task, "farmer-profile-loader");
        thread.setDaemon(true);
        thread.start();
    }

    private void renderFarmerDetails(Farmer farmer, FarmerFinancialSummary summary) {
        lblFarmerName.setText(farmer.getName());
        lblFarmerCode.setText("[" + farmer.getFarmerCode() + "]");
        lblStatusBadge.setText(farmer.getStatus());

        if (farmer.isActive()) {
            lblStatusBadge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
            btnToggleStatus.setText("🚫 Deactivate");
            btnToggleStatus.setStyle("-fx-text-fill: #ef4444;");
        } else {
            lblStatusBadge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #64748b; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
            btnToggleStatus.setText("✔ Reactivate");
            btnToggleStatus.setStyle("-fx-text-fill: #10b981;");
        }

        String location = farmer.getVillage() != null ? farmer.getVillage() : "Unknown Village";
        if (farmer.getMobile() != null && !farmer.getMobile().isBlank()) {
            location += " • 📱 " + farmer.getMobile();
        }
        lblFarmerLocation.setText(location);

        // Personal Info Card
        lblProfileId.setText(farmer.getFarmerCode() + " (DB ID: #" + farmer.getId() + ")");
        lblProfileCreated.setText(farmer.getFormattedCreatedAt());
        lblProfileMobile.setText(farmer.getMobile() != null && !farmer.getMobile().isBlank() ? farmer.getMobile() : "Not Provided");
        lblProfileVillage.setText(farmer.getVillage() != null ? farmer.getVillage() : "-");
        lblProfileAddress.setText(farmer.getAddress() != null && !farmer.getAddress().isBlank() ? farmer.getAddress() : "None");
        lblProfileNotes.setText(farmer.getNotes() != null && !farmer.getNotes().isBlank() ? farmer.getNotes() : "No additional notes");

        // Financial KPI Cards
        lblTotalBillsAmount.setText(summary.getFormattedTotalBills());
        lblFinalizedBillsCount.setText(summary.getFinalizedBillsCount() + " finalized bills");
        lblTotalPayments.setText(summary.getFormattedTotalPayments());
        lblOutstandingPayable.setText(summary.getFormattedOutstandingPayable());
        lblUnallocatedAdvance.setText(summary.getFormattedUnallocatedAdvance());
    }

    private void loadLedgerAsync() {
        if (currentFarmerId == null) {
            return;
        }

        boxLedgerLoading.setVisible(true);
        boxLedgerLoading.setManaged(true);

        LocalDate fromDate = dpFromDate.getValue();
        LocalDate toDate = dpToDate.getValue();
        String typeOption = cmbTransactionType.getValue();
        String typeFilter = "ALL";
        if ("Bills Only".equalsIgnoreCase(typeOption)) {
            typeFilter = "BILLS";
        } else if ("Payments Only".equalsIgnoreCase(typeOption)) {
            typeFilter = "PAYMENTS";
        }

        final String finalTypeFilter = typeFilter;
        Task<List<FarmerLedgerItem>> task = new Task<>() {
            @Override
            protected List<FarmerLedgerItem> call() {
                return farmerService.getLedger(currentFarmerId, fromDate, toDate, finalTypeFilter);
            }

            @Override
            protected void succeeded() {
                ledgerItems.setAll(getValue());
                updateLedgerFooter();
                boxLedgerLoading.setVisible(false);
                boxLedgerLoading.setManaged(false);
            }

            @Override
            protected void failed() {
                boxLedgerLoading.setVisible(false);
                boxLedgerLoading.setManaged(false);
                LOGGER.log(Level.SEVERE, "Failed loading ledger for farmer: " + currentFarmerId, getException());
            }
        };

        Thread thread = new Thread(task, "farmer-ledger-loader");
        thread.setDaemon(true);
        thread.start();
    }

    private void updateLedgerFooter() {
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;

        for (FarmerLedgerItem item : ledgerItems) {
            totalDebit = totalDebit.add(item.getDebitAmount());
            totalCredit = totalCredit.add(item.getCreditAmount());
        }

        BigDecimal netBalance = totalCredit.subtract(totalDebit);

        lblLedgerTotalDebit.setText(CurrencyFormatter.format(totalDebit));
        lblLedgerTotalCredit.setText(CurrencyFormatter.format(totalCredit));
        lblLedgerNetBalance.setText(CurrencyFormatter.format(netBalance));

        if (netBalance.compareTo(BigDecimal.ZERO) > 0) {
            lblLedgerNetBalance.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #b91c1c;");
        } else if (netBalance.compareTo(BigDecimal.ZERO) < 0) {
            lblLedgerNetBalance.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #1d4ed8;");
        } else {
            lblLedgerNetBalance.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #059669;");
        }
    }

    @FXML
    private void handleApplyLedgerFilter() {
        loadLedgerAsync();
    }

    @FXML
    private void handleClearLedgerFilter() {
        dpFromDate.setValue(null);
        dpToDate.setValue(null);
        cmbTransactionType.setValue("All Transactions");
        loadLedgerAsync();
    }

    @FXML
    private void handleBack() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMERS);
    }

    @FXML
    private void handleEditFarmer() {
        if (currentFarmer == null) {
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/farmer-form-dialog.fxml"));
            Parent root = loader.load();

            FarmerFormDialogController controller = loader.getController();
            controller.setFarmer(currentFarmer);
            controller.setOnSaveSuccess(saved -> {
                loadFarmer(currentFarmerId);
            });

            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setTitle("Edit Farmer Details");
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening farmer edit dialog", e);
            showAlertDialog(Alert.AlertType.ERROR, "Dialog Error", "Unable to open edit dialog: " + e.getMessage());
        }
    }

    @FXML
    private void handleToggleStatus() {
        if (currentFarmer == null) {
            return;
        }

        if (currentFarmer.isActive()) {
            FarmerFinancialSummary summary = farmerService.getFinancialSummary(currentFarmerId);
            boolean hasBalance = summary.hasUnresolvedBalance();

            String alertText = "Are you sure you want to deactivate farmer: " + currentFarmer.getName() + "?\n" +
                               "Inactive farmers cannot have new bills created.";
            if (hasBalance) {
                alertText += "\n\n⚠️ CAUTION: This farmer currently has an active financial balance!\n" +
                             "Outstanding Payable: " + summary.getFormattedOutstandingPayable() + "\n" +
                             "Unallocated Advance: " + summary.getFormattedUnallocatedAdvance() + "\n\n" +
                             "Deactivating will preserve all financial records, but do you confirm deactivation?";
            }

            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Confirm Deactivation");
            alert.setHeaderText("Deactivate Farmer Profile");
            alert.setContentText(alertText);

            Optional<ButtonType> result = alert.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                try {
                    farmerService.deactivateFarmer(currentFarmerId, true);
                    loadFarmer(currentFarmerId);
                } catch (Exception e) {
                    showAlertDialog(Alert.AlertType.ERROR, "Deactivation Error", e.getMessage());
                }
            }
        } else {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Confirm Reactivation");
            alert.setHeaderText("Reactivate Farmer Profile");
            alert.setContentText("Reactivate " + currentFarmer.getName() + " so new bills and payments can be issued?");

            Optional<ButtonType> result = alert.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                try {
                    farmerService.reactivateFarmer(currentFarmerId);
                    loadFarmer(currentFarmerId);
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

    private static class FarmerDataWrapper {
        final Farmer farmer;
        final FarmerFinancialSummary summary;

        FarmerDataWrapper(Farmer farmer, FarmerFinancialSummary summary) {
            this.farmer = farmer;
            this.summary = summary;
        }
    }
}

