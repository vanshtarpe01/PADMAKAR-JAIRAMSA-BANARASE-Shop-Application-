package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerPayment;
import com.bajimandi.pjb.service.CustomerPaymentService;
import com.bajimandi.pjb.service.CustomerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the internal Customer Payments Directory screen.
 * Displays internal payment records, multi-field filters, live KPI cards,
 * and view payment details / reversal actions.
 */
public class CustomerPaymentHistoryController {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentHistoryController.class.getName());

    // --- Search & Filter Bar ---
    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbModeFilter;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddPayment;

    @FXML private ComboBox<Customer> cmbCustomerFilter;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnClearFilters;

    // --- Mini KPI Stat Strip ---
    @FXML private Label lblStatTodayCollections;
    @FXML private Label lblStatTotalReceived;
    @FXML private Label lblStatTotalAllocated;
    @FXML private Label lblStatTotalAdvance;

    // --- Table & Columns ---
    @FXML private TableView<CustomerPayment> tblPayments;
    @FXML private TableColumn<CustomerPayment, String> colPaymentNo;
    @FXML private TableColumn<CustomerPayment, String> colDate;
    @FXML private TableColumn<CustomerPayment, String> colCustomer;
    @FXML private TableColumn<CustomerPayment, String> colAmount;
    @FXML private TableColumn<CustomerPayment, String> colPaymentMode;
    @FXML private TableColumn<CustomerPayment, String> colAllocated;
    @FXML private TableColumn<CustomerPayment, String> colAdvance;
    @FXML private TableColumn<CustomerPayment, Void> colStatus;
    @FXML private TableColumn<CustomerPayment, String> colReference;
    @FXML private TableColumn<CustomerPayment, Void> colActions;
    @FXML private Label lblTablePlaceholder;
    @FXML private Label lblRecordCount;

    // --- Services ---
    private final CustomerPaymentService paymentService = new CustomerPaymentService();
    private final CustomerService customerService = new CustomerService();

    // --- State ---
    private final ObservableList<CustomerPayment> paymentList = FXCollections.observableArrayList();
    private final ObservableList<Customer> customerFilterList = FXCollections.observableArrayList();
    private final java.util.concurrent.atomic.AtomicLong paymentsLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private Long pendingFilterCustomerId;
    private boolean isResettingFilters = false;
    private javafx.animation.PauseTransition searchDebounce;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerPaymentHistoryController...");

        setupFilters();
        setupTableColumns();
        loadCustomersForFilterAsync();
        loadPaymentsAsync();
    }

    private void setupFilters() {
        // Mode filter
        cmbModeFilter.setItems(FXCollections.observableArrayList("ALL", "CASH", "UPI", "BANK"));
        cmbModeFilter.setValue("ALL");
        cmbModeFilter.valueProperty().addListener((obs, oldVal, newVal) -> { if (!isResettingFilters) loadPaymentsAsync(); });

        // Status filter
        cmbStatusFilter.setItems(FXCollections.observableArrayList("ALL", "ACTIVE", "REVERSED"));
        cmbStatusFilter.setValue("ALL");
        cmbStatusFilter.valueProperty().addListener((obs, oldVal, newVal) -> { if (!isResettingFilters) loadPaymentsAsync(); });

        // Sort By
        cmbSortBy.setItems(FXCollections.observableArrayList(
                "Date (Newest First)",
                "Date (Oldest First)",
                "Amount (High to Low)",
                "Payment No (Newest First)"
        ));
        cmbSortBy.setValue("Date (Newest First)");
        cmbSortBy.valueProperty().addListener((obs, oldVal, newVal) -> { if (!isResettingFilters) loadPaymentsAsync(); });

        // Search text debounce / enter key
        searchDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(260));
        searchDebounce.setOnFinished(e -> loadPaymentsAsync());
        txtSearch.textProperty().addListener((obs, o, n) -> { if (!isResettingFilters) searchDebounce.playFromStart(); });
        txtSearch.setOnAction(evt -> {
            searchDebounce.stop();
            loadPaymentsAsync();
        });

        // Date pickers
        dpFromDate.valueProperty().addListener((obs, oldVal, newVal) -> { if (!isResettingFilters) loadPaymentsAsync(); });
        dpToDate.valueProperty().addListener((obs, oldVal, newVal) -> { if (!isResettingFilters) loadPaymentsAsync(); });

        // Customer filter converter
        cmbCustomerFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Customer c) {
                if (c == null) return "All Customers";
                return c.getName() + " [" + c.getCustomerCode() + "]";
            }

            @Override
            public Customer fromString(String string) {
                return null;
            }
        });
        cmbCustomerFilter.valueProperty().addListener((obs, oldVal, newVal) -> { if (!isResettingFilters) loadPaymentsAsync(); });
    }

    private void setupTableColumns() {
        colPaymentNo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getPaymentNumber()));
        colDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedPaymentDate()));
        colCustomer.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCustomerDetails()));
        colAmount.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedAmount()));
        colPaymentMode.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getPaymentMode()));
        colAllocated.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedTotalAllocated()));
        colAdvance.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedUnallocatedAdvance()));
        colReference.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getReferenceNumber() != null && !data.getValue().getReferenceNumber().isBlank()
                        ? data.getValue().getReferenceNumber() : "-"));

        // Status Badge Cell
        colStatus.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            {
                badge.setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<CustomerPayment> row = getTableRow();
                CustomerPayment p = (row != null) ? row.getItem() : null;
                if (empty || p == null) {
                    setGraphic(null);
                } else {
                    if (p.isReversed()) {
                        badge.setText("REVERSED");
                        badge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 11px; -fx-font-weight: bold;");
                    } else {
                        badge.setText("ACTIVE");
                        badge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 11px; -fx-font-weight: bold;");
                    }
                    setGraphic(badge);
                }
            }
        });

        // Action Buttons Cell
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnView = new Button("View");
            private final HBox box = new HBox(6.0, btnView);
            {
                box.setAlignment(Pos.CENTER);
                btnView.setStyle("-fx-background-color: #f1f5f9; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-font-size: 11px; -fx-cursor: hand; -fx-padding: 4px 10px;");
                btnView.setOnAction(evt -> {
                    TableRow<CustomerPayment> row = getTableRow();
                    if (row != null && row.getItem() != null) {
                        openPaymentDetailsDialog(row.getItem());
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<CustomerPayment> row = getTableRow();
                if (empty || row == null || row.getItem() == null) {
                    setGraphic(null);
                } else {
                    setGraphic(box);
                }
            }
        });

        tblPayments.setItems(paymentList);

        // Double click row opens details
        tblPayments.setRowFactory(tv -> {
            TableRow<CustomerPayment> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && (!row.isEmpty())) {
                    openPaymentDetailsDialog(row.getItem());
                }
            });
            return row;
        });
    }

    public void refreshOnShow() {
        loadCustomersForFilterAsync();
        loadPaymentsAsync();
    }

    public void filterByCustomer(Long customerId) {
        if (customerId == null) return;
        this.pendingFilterCustomerId = customerId;
        for (Customer c : customerFilterList) {
            if (c != null && customerId.equals(c.getId())) {
                this.pendingFilterCustomerId = null;
                cmbCustomerFilter.setValue(c);
                return;
            }
        }
    }

    public void loadPaymentsAsync() {
        final long seq = paymentsLoadSeq.incrementAndGet();
        String query = (txtSearch.getText() != null) ? txtSearch.getText().trim() : "";
        Customer selCustomer = cmbCustomerFilter.getValue();
        Long customerId = (selCustomer != null) ? selCustomer.getId() : null;
        String mode = cmbModeFilter.getValue();
        String status = cmbStatusFilter.getValue();
        LocalDate fromDate = dpFromDate.getValue();
        LocalDate toDate = dpToDate.getValue();

        String sortKey = "DATE_DESC";
        if (cmbSortBy.getValue() != null) {
            if (cmbSortBy.getValue().contains("Oldest")) sortKey = "DATE_ASC";
            else if (cmbSortBy.getValue().contains("Amount")) sortKey = "AMOUNT_DESC";
            else if (cmbSortBy.getValue().contains("Payment No")) sortKey = "PAYMENT_NO_DESC";
        }

        final String finalSort = sortKey;

        Task<List<CustomerPayment>> task = new Task<>() {
            @Override
            protected List<CustomerPayment> call() {
                return paymentService.searchPayments(query, customerId, mode, status, fromDate, toDate, finalSort);
            }
        };

        task.setOnSucceeded(evt -> {
            if (paymentsLoadSeq.get() != seq) return;
            paymentList.setAll(task.getValue());
            lblRecordCount.setText(String.format("Showing %d customer payment(s)", paymentList.size()));
            updateKPIs();
        });

        task.setOnFailed(evt -> {
            if (paymentsLoadSeq.get() != seq) return;
            LOGGER.log(Level.SEVERE, "Failed searching customer payments: ", task.getException());
            lblTablePlaceholder.setText(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(task.getException(), "loading payments"));
        });

        Thread t = new Thread(task, "cust-payments-search");
        t.setDaemon(true);
        t.start();
    }

    private void updateKPIs() {
        BigDecimal totalReceived = BigDecimal.ZERO;
        BigDecimal totalAllocated = BigDecimal.ZERO;
        BigDecimal totalAdvance = BigDecimal.ZERO;
        BigDecimal todayCollections = BigDecimal.ZERO;
        LocalDate today = LocalDate.now();

        for (CustomerPayment p : paymentList) {
            if (p.isActive()) {
                totalReceived = totalReceived.add(p.getAmount());
                totalAllocated = totalAllocated.add(p.getTotalAllocated());
                totalAdvance = totalAdvance.add(p.getUnallocatedAdvance());

                if (today.equals(p.getPaymentDate())) {
                    todayCollections = todayCollections.add(p.getAmount());
                }
            }
        }

        lblStatTodayCollections.setText(CurrencyFormatter.formatRupees(todayCollections));
        lblStatTotalReceived.setText(CurrencyFormatter.formatRupees(totalReceived));
        lblStatTotalAllocated.setText(CurrencyFormatter.formatRupees(totalAllocated));
        lblStatTotalAdvance.setText(CurrencyFormatter.formatRupees(totalAdvance));
    }

    private void loadCustomersForFilterAsync() {
        Customer prev = cmbCustomerFilter != null ? cmbCustomerFilter.getValue() : null;
        Long desiredId = pendingFilterCustomerId != null ? pendingFilterCustomerId : (prev != null ? prev.getId() : null);

        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() {
                return customerService.getAllCustomers();
            }
        };

        task.setOnSucceeded(evt -> {
            isResettingFilters = true;
            try {
                customerFilterList.clear();
                customerFilterList.add(null); // Represents "All Customers"
                customerFilterList.addAll(task.getValue());
                cmbCustomerFilter.setItems(customerFilterList);
                Customer match = null;
                if (desiredId != null) {
                    match = customerFilterList.stream().filter(c -> c != null && desiredId.equals(c.getId())).findFirst().orElse(null);
                    pendingFilterCustomerId = null;
                }
                cmbCustomerFilter.setValue(match);
            } finally {
                isResettingFilters = false;
            }
            if (desiredId != null) {
                loadPaymentsAsync();
            }
        });

        task.setOnFailed(evt -> LOGGER.log(Level.WARNING, "Failed loading customers for filter", task.getException()));

        Thread t = new Thread(task, "cust-payments-filter-load");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleClearSearch() {
        if (searchDebounce != null) searchDebounce.stop();
        txtSearch.clear();
        loadPaymentsAsync();
    }

    @FXML
    private void handleRefresh() {
        refreshOnShow();
    }

    @FXML
    private void handleClearFilters() {
        isResettingFilters = true;
        try {
            if (searchDebounce != null) searchDebounce.stop();
            txtSearch.clear();
            cmbModeFilter.setValue("ALL");
            cmbStatusFilter.setValue("ALL");
            cmbCustomerFilter.setValue(null);
            dpFromDate.setValue(null);
            dpToDate.setValue(null);
            cmbSortBy.setValue("Date (Newest First)");
        } finally {
            isResettingFilters = false;
        }
        loadPaymentsAsync();
    }

    @FXML
    private void handleNewPayment() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-payment-form-dialog.fxml"));
            Parent root = loader.load();

            CustomerPaymentController controller = loader.getController();
            controller.setOnSaveSuccess(saved -> loadPaymentsAsync());

            Stage stage = new Stage();
            stage.setTitle("Record Customer Payment (Internal)");
            stage.initModality(Modality.APPLICATION_MODAL);
            StageManager.getInstance().configureModalStage(stage, root, 960, 710, 760, 560);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to open customer payment dialog: " + e.getMessage(), e);
            Alert alert = new Alert(Alert.AlertType.ERROR, "Failed to open payment dialog: " + e.getMessage());
            alert.showAndWait();
        }
    }

    private void openPaymentDetailsDialog(CustomerPayment payment) {
        if (payment == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-payment-details-dialog.fxml"));
            Parent root = loader.load();

            CustomerPaymentDetailsDialogController controller = loader.getController();
            controller.setPayment(payment.getPaymentId(), () -> loadPaymentsAsync());

            Stage stage = new Stage();
            stage.setTitle("Customer Payment Details #" + payment.getPaymentNumber());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(root));
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to open payment details dialog: " + e.getMessage(), e);
            Alert alert = new Alert(Alert.AlertType.ERROR, "Failed to open payment details dialog: " + e.getMessage());
            alert.showAndWait();
        }
    }
}

