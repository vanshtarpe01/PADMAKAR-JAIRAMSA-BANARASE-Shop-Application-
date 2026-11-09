package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerLedgerEntry;
import com.bajimandi.pjb.model.FarmerLedgerStatement;
import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.service.FarmerLedgerService;
import com.bajimandi.pjb.service.FarmerService;
import com.bajimandi.pjb.service.ShopSettingsService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmer Account Ledger screen.
 * Displays real-time chronological debit/credit ledger statements for registered farmers,
 * segregated advance balances, date range queries, and statement printing.
 */
public class FarmerLedgerController {

    private static final Logger LOGGER = Logger.getLogger(FarmerLedgerController.class.getName());

    // --- Filter & Selection Controls ---
    @FXML private ComboBox<Farmer> cmbFarmer;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private ComboBox<String> cmbTransactionType;
    @FXML private Button btnLoadLedger;
    @FXML private Button btnPrintStatement;
    @FXML private Label lblFarmerDetails;

    // --- KPI Cards ---
    @FXML private Label lblStatOpeningBalance;
    @FXML private Label lblStatPeriodBills;
    @FXML private Label lblStatPeriodPayments;
    @FXML private Label lblStatClosingPayable;
    @FXML private Label lblStatFarmerAdvance;

    // --- Table & Columns ---
    @FXML private TableView<FarmerLedgerEntry> tblLedger;
    @FXML private TableColumn<FarmerLedgerEntry, String> colDate;
    @FXML private TableColumn<FarmerLedgerEntry, String> colType;
    @FXML private TableColumn<FarmerLedgerEntry, String> colRefNo;
    @FXML private TableColumn<FarmerLedgerEntry, String> colDescription;
    @FXML private TableColumn<FarmerLedgerEntry, String> colDebit;
    @FXML private TableColumn<FarmerLedgerEntry, String> colCredit;
    @FXML private TableColumn<FarmerLedgerEntry, String> colRunningBalance;

    @FXML private Label lblTablePlaceholder;
    @FXML private Label lblRecordCount;

    // --- Services ---
    private final FarmerLedgerService ledgerService = FarmerLedgerService.getInstance();
    private final FarmerService farmerService = FarmerService.getInstance();
    private final ShopSettingsService shopSettingsService = ShopSettingsService.getInstance();

    // --- State ---
    private final ObservableList<Farmer> farmersList = FXCollections.observableArrayList();
    private final ObservableList<FarmerLedgerEntry> ledgerEntriesList = FXCollections.observableArrayList();
    private FarmerLedgerStatement currentStatement;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing FarmerLedgerController...");

        setupControls();
        setupTableColumns();
        loadFarmersAsync();
    }

    private void setupControls() {
        // Transaction Type Filter
        cmbTransactionType.setItems(FXCollections.observableArrayList(
                "All Transactions",
                "Bills Only (Patti)",
                "Payments Only (Disbursements)"
        ));
        cmbTransactionType.setValue("All Transactions");
        cmbTransactionType.setOnAction(e -> applyTransactionTypeFilter());

        // Farmer String Converter
        cmbFarmer.setConverter(new StringConverter<>() {
            @Override
            public String toString(Farmer f) {
                if (f == null) return "";
                String village = (f.getVillage() != null && !f.getVillage().isBlank()) ? " (" + f.getVillage() + ")" : "";
                return f.getFullName() + village;
            }

            @Override
            public Farmer fromString(String string) {
                return null;
            }
        });

        cmbFarmer.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) {
                String details = String.format("Selected: %s | Village: %s | Mobile: %s",
                        newV.getFullName(),
                        newV.getVillage() != null ? newV.getVillage() : "N/A",
                        newV.getMobile() != null ? newV.getMobile() : "N/A");
                lblFarmerDetails.setText(details);
                lblFarmerDetails.setStyle("-fx-font-size: 12px; -fx-text-fill: #0f172a; -fx-font-weight: bold;");
                handleLoadLedger();
            } else {
                lblFarmerDetails.setText("No farmer selected. Please choose a farmer above to display the account ledger.");
                lblFarmerDetails.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569; -fx-font-style: italic;");
                clearStatementDisplay();
            }
        });
    }

    private void setupTableColumns() {
        colDate.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedDate() != null ? data.getValue().getFormattedDate() : "-"));

        colType.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getTransactionType() != null ? data.getValue().getTransactionType() : "-"));

        // Type Badge styling
        colType.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String type, boolean empty) {
                super.updateItem(type, empty);
                if (empty || type == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label badge = new Label(type);
                    if ("BILL".equalsIgnoreCase(type)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #1e3a8a; -fx-background-color: #dbeafe; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    } else if ("PAYMENT".equalsIgnoreCase(type)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #15803d; -fx-background-color: #dcfce7; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #475569; -fx-background-color: #f1f5f9; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    }
                    setGraphic(badge);
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                }
            }
        });

        colRefNo.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getReferenceNumber() != null ? data.getValue().getReferenceNumber() : "-"));

        colDescription.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getDescription() != null ? data.getValue().getDescription() : "-"));

        colDebit.setCellValueFactory(data -> {
            FarmerLedgerEntry e = data.getValue();
            if (e.getDebit() == null || e.getDebit().compareTo(BigDecimal.ZERO) == 0) {
                return new SimpleStringProperty("-");
            }
            return new SimpleStringProperty(e.getFormattedDebit());
        });

        colDebit.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (!"-".equals(item)) {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #b91c1c;");
                    } else {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #94a3b8;");
                    }
                }
            }
        });

        colCredit.setCellValueFactory(data -> {
            FarmerLedgerEntry e = data.getValue();
            if (e.getCredit() == null || e.getCredit().compareTo(BigDecimal.ZERO) == 0) {
                return new SimpleStringProperty("-");
            }
            return new SimpleStringProperty(e.getFormattedCredit());
        });

        colCredit.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (!"-".equals(item)) {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #0284c7;");
                    } else {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #94a3b8;");
                    }
                }
            }
        });

        colRunningBalance.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedRunningBalance() != null ? data.getValue().getFormattedRunningBalance() : "₹ 0.00"));

        tblLedger.setItems(ledgerEntriesList);
    }

    private void loadFarmersAsync() {
        Task<List<Farmer>> task = new Task<>() {
            @Override
            protected List<Farmer> call() throws Exception {
                return farmerService.getAllActiveFarmers();
            }
        };

        task.setOnSucceeded(e -> {
            farmersList.setAll(task.getValue());
            cmbFarmer.setItems(farmersList);
        });

        task.setOnFailed(e -> LOGGER.log(Level.WARNING, "Failed to load farmers: " + task.getException().getMessage()));
        new Thread(task).start();
    }

    /**
     * Programmatically loads the ledger statement for the specified farmer.
     *
     * @param farmerId The farmer ID to load.
     */
    public void loadFarmerLedger(Long farmerId) {
        if (farmerId == null) return;

        // If farmers are already loaded, find and select
        for (Farmer f : cmbFarmer.getItems()) {
            if (farmerId.equals(f.getId())) {
                cmbFarmer.setValue(f);
                return;
            }
        }

        // If not in list yet, load from service
        Task<Farmer> task = new Task<>() {
            @Override
            protected Farmer call() throws Exception {
                return farmerService.getFarmerById(farmerId).orElse(null);
            }
        };

        task.setOnSucceeded(e -> {
            Farmer f = task.getValue();
            if (f != null) {
                if (!cmbFarmer.getItems().contains(f)) {
                    cmbFarmer.getItems().add(f);
                }
                cmbFarmer.setValue(f);
            }
        });

        new Thread(task).start();
    }

    @FXML
    public void handleLoadLedger() {
        Farmer selectedFarmer = cmbFarmer.getValue();
        if (selectedFarmer == null || selectedFarmer.getId() == null) {
            lblTablePlaceholder.setText("Please select a farmer above to display account statement");
            return;
        }

        Long farmerId = selectedFarmer.getId();
        LocalDate fromDate = dpFromDate.getValue();
        LocalDate toDate = dpToDate.getValue();

        lblTablePlaceholder.setText("Calculating ledger statement and running balances...");

        Task<FarmerLedgerStatement> task = new Task<>() {
            @Override
            protected FarmerLedgerStatement call() throws Exception {
                return ledgerService.getLedgerStatement(farmerId, fromDate, toDate);
            }
        };

        task.setOnSucceeded(e -> {
            currentStatement = task.getValue();
            displayStatement(currentStatement);
        });

        task.setOnFailed(e -> {
            LOGGER.log(Level.SEVERE, "Failed loading ledger statement: " + task.getException().getMessage(), task.getException());
            lblTablePlaceholder.setText("Error loading statement: " + task.getException().getMessage());
        });

        new Thread(task).start();
    }

    private void displayStatement(FarmerLedgerStatement statement) {
        if (statement == null) {
            clearStatementDisplay();
            return;
        }

        lblStatOpeningBalance.setText(statement.getFormattedOpeningBalance());
        lblStatPeriodBills.setText(statement.getFormattedPeriodBills());
        lblStatPeriodPayments.setText(statement.getFormattedPeriodPayments());
        lblStatClosingPayable.setText(statement.getFormattedClosingBalance());
        lblStatFarmerAdvance.setText(statement.getFormattedFarmerAdvance());

        applyTransactionTypeFilter();
    }

    private void applyTransactionTypeFilter() {
        if (currentStatement == null) {
            ledgerEntriesList.clear();
            lblRecordCount.setText("0 transactions recorded");
            return;
        }

        String filter = cmbTransactionType.getValue();
        List<FarmerLedgerEntry> filtered = new ArrayList<>();

        for (FarmerLedgerEntry entry : currentStatement.getEntries()) {
            if ("Bills Only (Patti)".equals(filter)) {
                if ("BILL".equalsIgnoreCase(entry.getTransactionType())) {
                    filtered.add(entry);
                }
            } else if ("Payments Only (Disbursements)".equals(filter)) {
                if ("PAYMENT".equalsIgnoreCase(entry.getTransactionType())) {
                    filtered.add(entry);
                }
            } else {
                filtered.add(entry);
            }
        }

        ledgerEntriesList.setAll(filtered);
        lblRecordCount.setText(String.format("Showing %d transaction%s", filtered.size(), filtered.size() == 1 ? "" : "s"));

        if (filtered.isEmpty()) {
            lblTablePlaceholder.setText("No ledger transactions found in the specified date range.");
        }
    }

    private void clearStatementDisplay() {
        currentStatement = null;
        ledgerEntriesList.clear();
        lblStatOpeningBalance.setText("₹ 0.00");
        lblStatPeriodBills.setText("₹ 0.00");
        lblStatPeriodPayments.setText("₹ 0.00");
        lblStatClosingPayable.setText("₹ 0.00");
        lblStatFarmerAdvance.setText("₹ 0.00");
        lblRecordCount.setText("0 transactions recorded");
        lblTablePlaceholder.setText("Please select a farmer above to display account statement");
    }

    @FXML
    private void handlePrintStatement() {
        Farmer selectedFarmer = cmbFarmer.getValue();
        if (selectedFarmer == null || currentStatement == null) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("No Statement Loaded");
            alert.setHeaderText("Please Select a Farmer");
            alert.setContentText("Select a farmer and load their ledger statement before printing.");
            alert.showAndWait();
            return;
        }

        ShopSettings settings = shopSettingsService.getShopSettings();
        String shopName = settings != null && settings.getShopName() != null ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        String ownerName = settings != null && settings.getOwnerName() != null ? settings.getOwnerName() : "Padmakar Jairamsa Banarase";
        String shopNumber = settings != null && settings.getShopNumber() != null ? settings.getShopNumber() : "Shop No. 12";

        StringBuilder sb = new StringBuilder();
        sb.append("========================================================================\n");
        sb.append(String.format("%38s\n", shopName.toUpperCase()));
        sb.append(String.format("%45s\n", "Mandi Commission Agent / अडत व्यापारी"));
        sb.append(String.format("%38s\n", shopNumber));
        sb.append("========================================================================\n");
        sb.append("FARMER ACCOUNT LEDGER STATEMENT / शेतकरी खातेवही उतारा\n");
        sb.append("Farmer Name:  ").append(selectedFarmer.getFullName());
        if (selectedFarmer.getVillage() != null) sb.append(" (").append(selectedFarmer.getVillage()).append(")");
        sb.append("\n");
        sb.append("Mobile:       ").append(selectedFarmer.getMobile() != null ? selectedFarmer.getMobile() : "N/A").append("\n");
        sb.append("Statement Date: ").append(DateTimeUtil.formatDate(LocalDate.now())).append("\n");
        if (dpFromDate.getValue() != null || dpToDate.getValue() != null) {
            sb.append("Period:       ")
              .append(dpFromDate.getValue() != null ? DateTimeUtil.formatDate(dpFromDate.getValue()) : "All Prior")
              .append(" to ")
              .append(dpToDate.getValue() != null ? DateTimeUtil.formatDate(dpToDate.getValue()) : "Present")
              .append("\n");
        }
        sb.append("------------------------------------------------------------------------\n");
        sb.append(String.format("%-11s %-8s %-12s %-20s %-10s %-10s %s\n",
                "Date", "Type", "Ref No", "Particulars", "Debit (+)", "Credit (-)", "Payable Balance"));
        sb.append("------------------------------------------------------------------------\n");

        sb.append(String.format("%-11s %-8s %-12s %-20s %-10s %-10s %s\n",
                "-", "OPENING", "-", "Opening Balance", "-", "-", currentStatement.getFormattedOpeningBalance()));

        for (FarmerLedgerEntry entry : ledgerEntriesList) {
            String debit = (entry.getDebit() != null && entry.getDebit().compareTo(BigDecimal.ZERO) > 0)
                    ? entry.getFormattedDebit() : "-";
            String credit = (entry.getCredit() != null && entry.getCredit().compareTo(BigDecimal.ZERO) > 0)
                    ? entry.getFormattedCredit() : "-";

            String desc = entry.getDescription() != null ? entry.getDescription() : "-";
            if (desc.length() > 20) desc = desc.substring(0, 18) + "..";

            sb.append(String.format("%-11s %-8s %-12s %-20s %-10s %-10s %s\n",
                    entry.getFormattedDate() != null ? entry.getFormattedDate() : "-",
                    entry.getTransactionType() != null ? entry.getTransactionType() : "-",
                    entry.getReferenceNumber() != null ? entry.getReferenceNumber() : "-",
                    desc,
                    debit,
                    credit,
                    entry.getFormattedRunningBalance() != null ? entry.getFormattedRunningBalance() : "-"));
        }

        sb.append("------------------------------------------------------------------------\n");
        sb.append(String.format("Total Period Finalized Bills (Debit):          %s\n", currentStatement.getFormattedPeriodBills()));
        sb.append(String.format("Total Period Allocated Payments (Credit):     %s\n", currentStatement.getFormattedPeriodPayments()));
        sb.append(String.format("CLOSING OUTSTANDING PAYABLE (एकूण देणे शिल्लक): %s\n", currentStatement.getFormattedClosingBalance()));
        sb.append(String.format("AVAILABLE FARMER ADVANCE (उपलब्ध अनामत):      %s\n", currentStatement.getFormattedFarmerAdvance()));
        sb.append("========================================================================\n\n\n");
        sb.append("___________________________                  ___________________________\n");
        sb.append("     Farmer Signature                             Dalal Signature\n");
        sb.append("     (शेतकरी स्वाक्षरी)                             (").append(ownerName).append(")\n");
        sb.append("========================================================================\n");

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Farmer Ledger Statement Preview");
        alert.setHeaderText("Account Ledger Statement - " + selectedFarmer.getFullName());

        TextArea textArea = new TextArea(sb.toString());
        textArea.setEditable(false);
        textArea.setWrapText(false);
        textArea.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px;");
        textArea.setPrefWidth(660);
        textArea.setPrefHeight(480);

        alert.getDialogPane().setContent(textArea);
        alert.showAndWait();
    }
}

