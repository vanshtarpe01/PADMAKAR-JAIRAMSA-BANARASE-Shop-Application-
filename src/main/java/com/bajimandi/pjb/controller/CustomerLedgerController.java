package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerLedgerEntry;
import com.bajimandi.pjb.model.CustomerLedgerStatement;
import com.bajimandi.pjb.service.CustomerLedgerService;
import com.bajimandi.pjb.service.CustomerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.SearchableComboBoxSupport;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Udhari Ledger screen.
 * Displays period opening balances, finalized produce purchases (Debit),
 * allocated payments (Credit), running balances, and segregated customer advances.
 */
public class CustomerLedgerController {

    private static final Logger LOGGER = Logger.getLogger(CustomerLedgerController.class.getName());

    // --- Filter Controls ---
    @FXML private ComboBox<Customer> cmbCustomer;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private ComboBox<String> cmbTransactionType;
    @FXML private Button btnLoadLedger;
    @FXML private Button btnRecordPayment;
    @FXML private Button btnPaymentHistory;
    @FXML private Button btnResetFilters;

    @FXML private HBox boxCustomerDetails;
    @FXML private Label lblCustomerDetails;

    // --- KPI Cards ---
    @FXML private Label lblStatOpeningOutstanding;
    @FXML private Label lblStatPeriodSales;
    @FXML private Label lblStatPeriodPaymentsReceived;
    @FXML private Label lblStatPeriodAllocated;
    @FXML private Label lblStatCurrentOutstanding;
    @FXML private Label lblStatCustomerAdvance;

    // --- Table & Columns ---
    @FXML private TableView<CustomerLedgerEntry> tblLedger;
    @FXML private TableColumn<CustomerLedgerEntry, String> colDate;
    @FXML private TableColumn<CustomerLedgerEntry, Void> colType;
    @FXML private TableColumn<CustomerLedgerEntry, String> colRefNo;
    @FXML private TableColumn<CustomerLedgerEntry, String> colDescription;
    @FXML private TableColumn<CustomerLedgerEntry, String> colDebit;
    @FXML private TableColumn<CustomerLedgerEntry, String> colCredit;
    @FXML private TableColumn<CustomerLedgerEntry, String> colRunningBalance;
    @FXML private Label lblTablePlaceholder;
    @FXML private Label lblRecordCount;

    // --- Services ---
    private final CustomerLedgerService ledgerService = new CustomerLedgerService();
    private final CustomerService customerService = new CustomerService();

    // --- State ---
    private final ObservableList<Customer> customerList = FXCollections.observableArrayList();
    private final ObservableList<CustomerLedgerEntry> ledgerEntries = FXCollections.observableArrayList();
    private Long pendingSelectCustomerId;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerLedgerController...");

        setupCustomerDropdown();
        setupFilters();
        setupTableColumns();
        loadCustomersAsync();
    }

    private void setupCustomerDropdown() {
        SearchableComboBoxSupport.install(
                cmbCustomer,
                customerList,
                c -> {
                    String firm = (c.getBusinessName() != null && !c.getBusinessName().isBlank()) ? " [" + c.getBusinessName() + "]" : "";
                    String village = (c.getVillage() != null && !c.getVillage().isBlank()) ? " (" + c.getVillage() + ")" : "";
                    return c.getName() + firm + village + " [" + c.getCustomerCode() + "]";
                },
                c -> String.join(" ",
                        c.getName() != null ? c.getName() : "",
                        c.getBusinessName() != null ? c.getBusinessName() : "",
                        c.getVillage() != null ? c.getVillage() : "",
                        c.getCustomerCode() != null ? c.getCustomerCode() : "")
        );

        cmbCustomer.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                String village = newVal.getVillage() != null ? newVal.getVillage() : "N/A";
                String mobile = (newVal.getMobile() != null && !newVal.getMobile().isBlank()) ? newVal.getMobile() : "No Mobile";
                String firm = (newVal.getBusinessName() != null && !newVal.getBusinessName().isBlank()) ? " | Business: " + newVal.getBusinessName() : "";
                String limit = (newVal.getCreditLimit() != null && newVal.getCreditLimit().compareTo(java.math.BigDecimal.ZERO) >= 0)
                        ? " | Credit Limit: " + CurrencyFormatter.formatRupees(newVal.getCreditLimit()) : " | Credit Limit: Unlimited";
                lblCustomerDetails.setText(String.format("Customer: %s [%s] | Village: %s | Mobile: %s%s%s",
                        newVal.getName(), newVal.getCustomerCode(), village, mobile, firm, limit));
                lblCustomerDetails.setStyle("-fx-font-size: 12px; -fx-text-fill: #1e293b; -fx-font-weight: bold;");
                loadLedgerStatementAsync();
            } else {
                lblCustomerDetails.setText("No customer selected. Please choose a customer above to display the Udhari ledger.");
                lblCustomerDetails.setStyle("-fx-font-size: 12px; -fx-text-fill: #475569; -fx-font-style: italic;");
                clearSummaryCards();
                ledgerEntries.clear();
            }
        });
    }

    private void setupFilters() {
        cmbTransactionType.setItems(FXCollections.observableArrayList("ALL", "SALE", "PAYMENT"));
        cmbTransactionType.setValue("ALL");
        cmbTransactionType.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (cmbCustomer.getValue() != null) {
                loadLedgerStatementAsync();
            }
        });
    }

    private void setupTableColumns() {
        colDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedDate()));
        colRefNo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getReferenceNo()));
        colDescription.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDescription()));
        colDebit.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedDebit()));
        colCredit.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCredit()));
        colRunningBalance.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedRunningBalance()));

        // Type Badge Cell
        colType.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            {
                badge.setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<CustomerLedgerEntry> row = getTableRow();
                CustomerLedgerEntry entry = (row != null) ? row.getItem() : null;
                if (empty || entry == null) {
                    setGraphic(null);
                } else {
                    if (entry.isSale()) {
                        badge.setText("SALE");
                        badge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #92400e; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 11px; -fx-font-weight: bold;");
                    } else if (entry.isPayment()) {
                        badge.setText("PAYMENT");
                        badge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 11px; -fx-font-weight: bold;");
                    } else if (entry.isOpeningBalance()) {
                        badge.setText("OPENING");
                        badge.setStyle("-fx-background-color: #e0f2fe; -fx-text-fill: #0369a1; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 10px; -fx-font-weight: bold;");
                    } else {
                        badge.setText(entry.getTransactionType());
                        badge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #475569; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 10px;");
                    }
                    setGraphic(badge);
                }
            }
        });

        tblLedger.setItems(ledgerEntries);
    }

    public void selectCustomer(Long customerId) {
        if (customerId == null) return;
        this.pendingSelectCustomerId = customerId;
        if (!customerList.isEmpty()) {
            applyPendingCustomerSelection();
        }
    }

    private void applyPendingCustomerSelection() {
        if (pendingSelectCustomerId == null) return;
        for (Customer c : customerList) {
            if (pendingSelectCustomerId.equals(c.getId())) {
                cmbCustomer.setValue(c);
                pendingSelectCustomerId = null;
                break;
            }
        }
    }

    private final java.util.concurrent.atomic.AtomicLong ledgerLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);

    public void refreshOnShow() {
        loadCustomersAsync();
    }

    private void loadCustomersAsync() {
        Customer prev = cmbCustomer != null ? cmbCustomer.getValue() : null;
        Long desiredId = pendingSelectCustomerId != null ? pendingSelectCustomerId : (prev != null ? prev.getId() : null);

        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() {
                return customerService.getAllCustomers();
            }
        };

        task.setOnSucceeded(evt -> {
            customerList.setAll(task.getValue());
            LOGGER.info("Loaded " + customerList.size() + " customers for ledger view.");
            if (desiredId != null) {
                pendingSelectCustomerId = desiredId;
                applyPendingCustomerSelection();
                if (cmbCustomer.getValue() != null) {
                    loadLedgerStatementAsync();
                }
            }
        });

        task.setOnFailed(evt -> {
            LOGGER.log(Level.SEVERE, "Failed loading customers for ledger: ", task.getException());
            lblTablePlaceholder.setText(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(task.getException(), "loading customers"));
        });

        Thread t = new Thread(task, "cust-ledger-customers");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    public void handleLoadLedger() {
        loadLedgerStatementAsync();
    }

    private void loadLedgerStatementAsync() {
        Customer customer = cmbCustomer.getValue();
        if (customer == null) {
            lblTablePlaceholder.setText("Please select a customer to display statement.");
            return;
        }

        LocalDate from = dpFromDate.getValue();
        LocalDate to = dpToDate.getValue();
        if (from != null && to != null && from.isAfter(to)) {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING);
            alert.setTitle("Invalid Date Range");
            alert.setHeaderText("From Date cannot be after To Date");
            alert.setContentText("Please choose a valid From Date and To Date.");
            alert.showAndWait();
            return;
        }

        final long seq = ledgerLoadSeq.incrementAndGet();
        String type = cmbTransactionType.getValue();

        Task<CustomerLedgerStatement> task = new Task<>() {
            @Override
            protected CustomerLedgerStatement call() {
                return ledgerService.generateStatement(customer.getId(), from, to, type);
            }
        };

        task.setOnSucceeded(evt -> {
            if (ledgerLoadSeq.get() != seq) return;
            CustomerLedgerStatement stmt = task.getValue();
            populateStatement(stmt);
        });

        task.setOnFailed(evt -> {
            if (ledgerLoadSeq.get() != seq) return;
            LOGGER.log(Level.SEVERE, "Failed generating customer ledger statement: ", task.getException());
            lblTablePlaceholder.setText(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(task.getException(), "generating customer ledger"));
        });

        Thread t = new Thread(task, "cust-ledger-generate");
        t.setDaemon(true);
        t.start();
    }

    private void populateStatement(CustomerLedgerStatement stmt) {
        lblStatOpeningOutstanding.setText(CurrencyFormatter.formatRupees(stmt.getOpeningOutstanding()));
        lblStatPeriodSales.setText(CurrencyFormatter.formatRupees(stmt.getPeriodSalesTotal()));
        lblStatPeriodPaymentsReceived.setText(CurrencyFormatter.formatRupees(stmt.getPeriodPaymentsReceivedTotal()));
        lblStatPeriodAllocated.setText(CurrencyFormatter.formatRupees(stmt.getPeriodAllocatedTotal()));
        lblStatCurrentOutstanding.setText(CurrencyFormatter.formatRupees(stmt.getClosingOutstandingUdhari()));
        lblStatCustomerAdvance.setText(CurrencyFormatter.formatRupees(stmt.getTotalCustomerAdvance()));

        ledgerEntries.clear();
        if (stmt.getEntries() != null) {
            ledgerEntries.addAll(stmt.getEntries());
        }

        lblRecordCount.setText(String.format("Showing %d transaction(s) | Period: %s",
                ledgerEntries.size(), stmt.getFormattedDateRange()));

        if (ledgerEntries.isEmpty()) {
            lblTablePlaceholder.setText("No ledger transactions found for " + stmt.getCustomerName() + " in selected period.");
        }
    }

    private void clearSummaryCards() {
        lblStatOpeningOutstanding.setText("₹ 0.00");
        lblStatPeriodSales.setText("₹ 0.00");
        lblStatPeriodPaymentsReceived.setText("₹ 0.00");
        lblStatPeriodAllocated.setText("₹ 0.00");
        lblStatCurrentOutstanding.setText("₹ 0.00");
        lblStatCustomerAdvance.setText("₹ 0.00");
        lblRecordCount.setText("0 transactions recorded");
    }

    @FXML
    private void handleResetFilters() {
        dpFromDate.setValue(null);
        dpToDate.setValue(null);
        cmbTransactionType.setValue("ALL");
        if (cmbCustomer.getValue() != null) {
            loadLedgerStatementAsync();
        }
    }

    @FXML
    private void handleRecordPayment() {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(
                    getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-payment-form-dialog.fxml"));
            javafx.scene.Parent root = loader.load();

            CustomerPaymentController controller = loader.getController();
            Customer selected = cmbCustomer != null ? cmbCustomer.getValue() : null;
            if (selected != null) {
                controller.preselectCustomer(selected);
            }
            controller.setOnSaveSuccess(saved -> {
                loadCustomersAsync();
                if (cmbCustomer.getValue() != null) {
                    loadLedgerStatementAsync();
                }
            });

            javafx.stage.Stage stage = new javafx.stage.Stage();
            stage.setTitle("Record Customer Payment (Internal)");
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            StageManager.getInstance().configureModalStage(stage, root, 960, 710, 760, 560);
            stage.showAndWait();
        } catch (java.io.IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer payment dialog: " + e.getMessage(), e);
            new Alert(Alert.AlertType.ERROR, "Unable to open payment dialog: " + e.getMessage()).showAndWait();
        }
    }

    @FXML
    private void handleOpenPaymentHistory() {
        Customer selected = cmbCustomer != null ? cmbCustomer.getValue() : null;
        if (selected != null && selected.getId() != null) {
            NavigationManager.getInstance().navigateToCustomerPayments(selected.getId());
        } else {
            NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_PAYMENTS);
        }
    }
}

