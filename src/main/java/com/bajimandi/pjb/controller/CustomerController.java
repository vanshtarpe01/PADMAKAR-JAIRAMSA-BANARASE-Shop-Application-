package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Customer;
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

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Directory and Management screen.
 * Supports searching, filtering by status and balance, sorting,
 * summary financial KPIs, registering new customers, profile navigation, and deactivation.
 */
public class CustomerController {

    private static final Logger LOGGER = Logger.getLogger(CustomerController.class.getName());

    // --- Search & Filters ---
    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddCustomer;

    @FXML private ComboBox<String> cmbBalanceFilter;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnClearFilters;

    // --- KPI Stat Labels ---
    @FXML private Label lblStatTotalCustomers;
    @FXML private Label lblStatActiveCustomers;
    @FXML private Label lblStatTotalReceivable;
    @FXML private Label lblStatTotalAdvance;

    // --- Table & Columns ---
    @FXML private TableView<Customer> tblCustomers;
    @FXML private TableColumn<Customer, String> colCustomerCode;
    @FXML private TableColumn<Customer, String> colName;
    @FXML private TableColumn<Customer, String> colMobile;
    @FXML private TableColumn<Customer, String> colBusiness;
    @FXML private TableColumn<Customer, String> colVillage;
    @FXML private TableColumn<Customer, String> colCreditLimit;
    @FXML private TableColumn<Customer, String> colOutstanding;
    @FXML private TableColumn<Customer, String> colAdvance;
    @FXML private TableColumn<Customer, String> colStatus;
    @FXML private TableColumn<Customer, Void> colActions;

    @FXML private Label lblTablePlaceholder;
    @FXML private Label lblRecordCount;

    // --- Services ---
    private final CustomerService customerService = CustomerService.getInstance();

    // --- Data ---
    private final ObservableList<Customer> customerList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerController...");

        setupFilters();
        setupTableColumns();
        loadCustomersAsync();
    }

    private void setupFilters() {
        // Status filter
        cmbStatusFilter.setItems(FXCollections.observableArrayList("All Statuses", "Active Only", "Inactive Only"));
        cmbStatusFilter.setValue("Active Only");
        cmbStatusFilter.setOnAction(e -> { if (!isResettingFilters) loadCustomersAsync(); });

        // Balance filter
        cmbBalanceFilter.setItems(FXCollections.observableArrayList(
                "All Balances",
                "With Outstanding Balance",
                "Settled / Zero Balance",
                "With Advance"
        ));
        cmbBalanceFilter.setValue("All Balances");
        cmbBalanceFilter.setOnAction(e -> { if (!isResettingFilters) loadCustomersAsync(); });

        // Sort By
        cmbSortBy.setItems(FXCollections.observableArrayList(
                "Name (A-Z)",
                "Name (Z-A)",
                "Highest Outstanding First",
                "Lowest Outstanding First",
                "Newest Registration First",
                "Oldest Registration First"
        ));
        cmbSortBy.setValue("Name (A-Z)");
        cmbSortBy.setOnAction(e -> { if (!isResettingFilters) loadCustomersAsync(); });

        // Debounced Search text listener
        searchDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(260));
        searchDebounce.setOnFinished(e -> loadCustomersAsync());
        txtSearch.textProperty().addListener((obs, oldV, newV) -> {
            btnClearSearch.setVisible(newV != null && !newV.isEmpty());
            if (!isResettingFilters) {
                searchDebounce.playFromStart();
            }
        });
        txtSearch.setOnAction(e -> {
            searchDebounce.stop();
            loadCustomersAsync();
        });
        btnClearSearch.setVisible(false);
    }

    private final java.util.concurrent.atomic.AtomicLong custLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private boolean isResettingFilters = false;
    private javafx.animation.PauseTransition searchDebounce;

    private void setupTableColumns() {
        colCustomerCode.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCustomerCode()));

        colName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));

        colMobile.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getMobile() != null && !data.getValue().getMobile().isBlank()
                        ? data.getValue().getMobile() : "-"));

        colBusiness.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getBusinessName() != null && !data.getValue().getBusinessName().isBlank()
                        ? data.getValue().getBusinessName() : "-"));

        colVillage.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getVillage() != null && !data.getValue().getVillage().isBlank()
                        ? data.getValue().getVillage() : "-"));

        colCreditLimit.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCreditLimit()));
        colCreditLimit.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    Customer c = getTableRow() != null ? getTableRow().getItem() : null;
                    if (c != null && c.hasCreditLimit()) {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #1e3a8a;");
                    } else {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #64748b; -fx-font-style: italic;");
                    }
                }
            }
        });

        colOutstanding.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedOutstanding()));
        colOutstanding.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    Customer c = getTableRow() != null ? getTableRow().getItem() : null;
                    if (c != null && c.getCurrentOutstanding().compareTo(BigDecimal.ZERO) > 0) {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #b91c1c;");
                    } else {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #64748b;");
                    }
                }
            }
        });

        colAdvance.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedAdvance()));
        colAdvance.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    Customer c = getTableRow() != null ? getTableRow().getItem() : null;
                    if (c != null && c.getCustomerAdvance().compareTo(BigDecimal.ZERO) > 0) {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #059669;");
                    } else {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #64748b;");
                    }
                }
            }
        });

        colStatus.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label badge = new Label(status);
                    if ("ACTIVE".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #15803d; -fx-background-color: #dcfce7; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #64748b; -fx-background-color: #f1f5f9; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    }
                    setGraphic(badge);
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                }
            }
        });

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnProfile = new Button("Profile");
            private final Button btnEdit = new Button("Edit");
            private final Button btnToggle = new Button();
            private final HBox box = new HBox(5.0, btnProfile, btnEdit, btnToggle);

            {
                box.setAlignment(Pos.CENTER);
                btnProfile.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #e0f2fe; -fx-text-fill: #0369a1; -fx-border-color: #bae6fd; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnEdit.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #f8fafc; -fx-text-fill: #475569; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");

                btnProfile.setOnAction(e -> {
                    Customer c = getTableRow().getItem();
                    if (c != null) {
                        NavigationManager.getInstance().navigateToCustomerProfile(c.getId());
                    }
                });

                btnEdit.setOnAction(e -> {
                    Customer c = getTableRow().getItem();
                    if (c != null) {
                        openCustomerFormDialog(c);
                    }
                });

                btnToggle.setOnAction(e -> {
                    Customer c = getTableRow().getItem();
                    if (c != null) {
                        handleToggleStatus(c);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    Customer c = getTableRow().getItem();
                    if (c.isActive()) {
                        btnToggle.setText("Deactivate");
                        btnToggle.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #fff1f2; -fx-text-fill: #be123c; -fx-border-color: #fecdd3; -fx-border-radius: 4px; -fx-cursor: hand;");
                    } else {
                        btnToggle.setText("Activate");
                        btnToggle.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #f0fdf4; -fx-text-fill: #15803d; -fx-border-color: #bbf7d0; -fx-border-radius: 4px; -fx-cursor: hand;");
                    }
                    setGraphic(box);
                }
            }
        });

        tblCustomers.setItems(customerList);
    }

    public void loadCustomersAsync() {
        String query = txtSearch != null ? txtSearch.getText() : null;

        String statusOption = cmbStatusFilter != null ? cmbStatusFilter.getValue() : "Active Only";
        String statusFilter = "ACTIVE";
        if ("All Statuses".equalsIgnoreCase(statusOption)) {
            statusFilter = "ALL";
        } else if ("Inactive Only".equalsIgnoreCase(statusOption)) {
            statusFilter = "INACTIVE";
        }

        String balanceOption = cmbBalanceFilter != null ? cmbBalanceFilter.getValue() : "All Balances";
        String balanceFilter = "ALL";
        if ("With Outstanding Balance".equalsIgnoreCase(balanceOption)) {
            balanceFilter = "WITH_OUTSTANDING";
        } else if ("Settled / Zero Balance".equalsIgnoreCase(balanceOption)) {
            balanceFilter = "ZERO_BALANCE";
        } else if ("With Advance".equalsIgnoreCase(balanceOption)) {
            balanceFilter = "WITH_ADVANCE";
        }

        String sortOption = cmbSortBy != null ? cmbSortBy.getValue() : "Name (A-Z)";
        String sortBy = "NAME_ASC";
        if ("Name (Z-A)".equalsIgnoreCase(sortOption)) {
            sortBy = "NAME_DESC";
        } else if ("Highest Outstanding First".equalsIgnoreCase(sortOption)) {
            sortBy = "OUTSTANDING_DESC";
        } else if ("Lowest Outstanding First".equalsIgnoreCase(sortOption)) {
            sortBy = "OUTSTANDING_ASC";
        } else if ("Newest Registration First".equalsIgnoreCase(sortOption)) {
            sortBy = "NEWEST_FIRST";
        } else if ("Oldest Registration First".equalsIgnoreCase(sortOption)) {
            sortBy = "OLDEST_FIRST";
        }

        final String finalStatusFilter = statusFilter;
        final long seq = custLoadSeq.incrementAndGet();
        final String finalBalanceFilter = balanceFilter;
        final String finalSortBy = sortBy;

        if (lblTablePlaceholder != null) {
            lblTablePlaceholder.setText("Loading customer accounts...");
        }

        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() throws Exception {
                return customerService.searchCustomers(query, finalStatusFilter, finalBalanceFilter, finalSortBy, 0, 1000);
            }
        };

        task.setOnSucceeded(e -> {
            if (custLoadSeq.get() != seq) return;
            List<Customer> results = task.getValue();
            customerList.setAll(results);

            if (lblRecordCount != null) {
                lblRecordCount.setText(String.format("Showing %d customer%s", results.size(), results.size() == 1 ? "" : "s"));
            }

            if (lblTablePlaceholder != null) {
                lblTablePlaceholder.setText("No customers found matching the search criteria.");
            }

            updateKpiCards(results, seq);
        });

        task.setOnFailed(e -> {
            if (custLoadSeq.get() != seq) return;
            LOGGER.log(Level.SEVERE, "Failed loading customers: " + task.getException().getMessage(), task.getException());
            if (lblTablePlaceholder != null) {
                lblTablePlaceholder.setText(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(task.getException(), "loading customers"));
            }
        });

        Thread t = new Thread(task, "search-customers");
        t.setDaemon(true);
        t.start();
    }

    private void updateKpiCards(List<Customer> currentFilteredCustomers, long seq) {
        Task<Void> statsTask = new Task<>() {
            private int totalCount = 0;
            private int activeCount = 0;
            private BigDecimal totalReceivable = BigDecimal.ZERO;
            private BigDecimal totalAdvance = BigDecimal.ZERO;

            @Override
            protected Void call() throws Exception {
                totalCount = customerService.countFiltered(null, "ALL", "ALL");
                activeCount = customerService.countFiltered(null, "ACTIVE", "ALL");

                for (Customer c : currentFilteredCustomers) {
                    if (c.getCurrentOutstanding() != null) {
                        totalReceivable = totalReceivable.add(c.getCurrentOutstanding());
                    }
                    if (c.getCustomerAdvance() != null) {
                        totalAdvance = totalAdvance.add(c.getCustomerAdvance());
                    }
                }
                return null;
            }

            @Override
            protected void succeeded() {
                if (custLoadSeq.get() != seq) return;
                if (lblStatTotalCustomers != null) {
                    lblStatTotalCustomers.setText(String.valueOf(totalCount));
                }
                if (lblStatActiveCustomers != null) {
                    lblStatActiveCustomers.setText(String.valueOf(activeCount));
                }
                if (lblStatTotalReceivable != null) {
                    lblStatTotalReceivable.setText(CurrencyFormatter.format(totalReceivable));
                }
                if (lblStatTotalAdvance != null) {
                    lblStatTotalAdvance.setText(CurrencyFormatter.format(totalAdvance));
                }
            }
        };

        Thread t = new Thread(statsTask, "customers-kpi");
        t.setDaemon(true);
        t.start();
    }

    // --- Action Handlers ---

    @FXML
    private void handleClearSearch() {
        if (searchDebounce != null) searchDebounce.stop();
        if (txtSearch != null) txtSearch.clear();
        loadCustomersAsync();
    }

    @FXML
    private void handleClearFilters() {
        isResettingFilters = true;
        try {
            if (searchDebounce != null) searchDebounce.stop();
            if (txtSearch != null) txtSearch.clear();
            if (cmbStatusFilter != null) cmbStatusFilter.setValue("Active Only");
            if (cmbBalanceFilter != null) cmbBalanceFilter.setValue("All Balances");
            if (cmbSortBy != null) cmbSortBy.setValue("Name (A-Z)");
        } finally {
            isResettingFilters = false;
        }
        loadCustomersAsync();
    }

    @FXML
    private void handleRefresh() {
        loadCustomersAsync();
    }

    @FXML
    private void handleNewCustomer() {
        openCustomerFormDialog(null);
    }

    private void openCustomerFormDialog(Customer customerToEdit) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-form-dialog.fxml"));
            Parent root = loader.load();

            CustomerFormDialogController controller = loader.getController();
            controller.setCustomer(customerToEdit);
            controller.setOnSaveSuccess(saved -> loadCustomersAsync());

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(customerToEdit == null ? "Register New Customer" : "Edit Customer");
            stage.setScene(new Scene(root));
            stage.setResizable(true);
            stage.setMinWidth(720);
            stage.setMinHeight(580);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer form dialog: " + e.getMessage(), e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open customer form: " + e.getMessage());
        }
    }

    private void handleToggleStatus(Customer customer) {
        if (customer == null || customer.getId() == null) return;

        boolean isCurrentlyActive = customer.isActive();
        String actionName = isCurrentlyActive ? "Deactivate" : "Activate";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(actionName + " Customer");
        confirm.setHeaderText(actionName + " Customer Account - " + customer.getName());
        confirm.setContentText(String.format(
                "Are you sure you want to %s customer '%s' (%s)?\n\n" +
                "Current Outstanding: %s\n" +
                "Customer Advance: %s\n\n" +
                (isCurrentlyActive
                        ? "Deactivated customers remain in database history and can be reactivated anytime."
                        : "Reactivating will restore normal trading for this customer."),
                actionName.toLowerCase(), customer.getName(), customer.getCustomerCode(),
                customer.getFormattedOutstanding(), customer.getFormattedAdvance()));

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            Task<Boolean> task = new Task<>() {
                @Override
                protected Boolean call() throws Exception {
                    return isCurrentlyActive
                            ? customerService.deactivateCustomer(customer.getId())
                            : customerService.reactivateCustomer(customer.getId());
                }
            };

            task.setOnSucceeded(e -> {
                loadCustomersAsync();
                showAlert(Alert.AlertType.INFORMATION, "Status Updated",
                        String.format("Customer '%s' has been successfully %sd.", customer.getName(), actionName.toLowerCase()));
            });

            task.setOnFailed(e -> {
                LOGGER.log(Level.SEVERE, "Failed toggling customer status: " + task.getException().getMessage(), task.getException());
                showAlert(Alert.AlertType.ERROR, "Error", "Failed to update customer status: " + task.getException().getMessage());
            });

            new Thread(task).start();
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

