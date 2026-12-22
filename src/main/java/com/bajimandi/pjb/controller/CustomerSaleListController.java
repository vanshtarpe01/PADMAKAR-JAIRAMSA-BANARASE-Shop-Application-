package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerSale;
import com.bajimandi.pjb.service.CustomerSalesService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import javafx.application.Platform;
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
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Sales Directory screen (`customer-sales.fxml`).
 */
public class CustomerSaleListController {

    private static final Logger LOGGER = Logger.getLogger(CustomerSaleListController.class.getName());

    // --- KPI Labels ---
    @FXML private Label lblStatTodaySales;
    @FXML private Label lblStatTodayCount;
    @FXML private Label lblStatPeriodSales;
    @FXML private Label lblStatPeriodCount;
    @FXML private Label lblStatTotalOutstanding;
    @FXML private Label lblStatDraftsCount;

    // --- Search & Filters ---
    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private ComboBox<Customer> cmbCustomerFilter;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private Button btnClearDates;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnClearFilters;
    @FXML private Button btnRefresh;
    @FXML private Button btnRecordPayment;
    @FXML private Button btnNewSale;

    // --- Table & Columns ---
    @FXML private Label lblRecordCount;
    @FXML private HBox boxLoading;
    @FXML private TableView<CustomerSale> tblSales;
    @FXML private TableColumn<CustomerSale, String> colInvoiceNo;
    @FXML private TableColumn<CustomerSale, String> colSaleDate;
    @FXML private TableColumn<CustomerSale, String> colCustomer;
    @FXML private TableColumn<CustomerSale, String> colGrossTotal;
    @FXML private TableColumn<CustomerSale, String> colDiscount;
    @FXML private TableColumn<CustomerSale, String> colNetTotal;
    @FXML private TableColumn<CustomerSale, String> colPaidAmount;
    @FXML private TableColumn<CustomerSale, String> colOutstanding;
    @FXML private TableColumn<CustomerSale, String> colStatus;
    @FXML private TableColumn<CustomerSale, String> colPaymentStatus;
    @FXML private TableColumn<CustomerSale, Void> colActions;

    // --- Services & Data ---
    private final CustomerSalesService salesService = CustomerSalesService.getInstance();
    private final ObservableList<CustomerSale> salesList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerSaleListController...");

        setupFilters();
        setupTableColumns();
        loadCustomersFilterAsync();
        loadSalesAsync();
    }

    private final java.util.concurrent.atomic.AtomicLong salesLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private Long pendingCustomerId;
    private boolean isResettingFilters = false;
    private javafx.animation.PauseTransition searchDebounce;

    private void setupFilters() {
        // Status Filter
        cmbStatusFilter.setItems(FXCollections.observableArrayList(
                "All Statuses", "Draft Only", "Finalized Only", "Cancelled Only"
        ));
        cmbStatusFilter.setValue("All Statuses");
        cmbStatusFilter.setOnAction(e -> { if (!isResettingFilters) loadSalesAsync(); });

        // Sort By Filter
        cmbSortBy.setItems(FXCollections.observableArrayList(
                "Newest Date First", "Oldest Date First",
                "Highest Net Total", "Lowest Net Total",
                "Invoice Number"
        ));
        cmbSortBy.setValue("Newest Date First");
        cmbSortBy.setOnAction(e -> { if (!isResettingFilters) loadSalesAsync(); });

        // Customer selection triggers refresh
        cmbCustomerFilter.setOnAction(e -> { if (!isResettingFilters) loadSalesAsync(); });

        // Date pickers trigger refresh
        dpFromDate.setOnAction(e -> { if (!isResettingFilters) loadSalesAsync(); });
        dpToDate.setOnAction(e -> { if (!isResettingFilters) loadSalesAsync(); });

        // Debounced Search trigger
        searchDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(260));
        searchDebounce.setOnFinished(e -> loadSalesAsync());
        txtSearch.textProperty().addListener((obs, o, n) -> {
            if (!isResettingFilters) searchDebounce.playFromStart();
        });
        txtSearch.setOnAction(e -> {
            searchDebounce.stop();
            loadSalesAsync();
        });
    }

    public void refreshOnShow() {
        loadCustomersFilterAsync();
        loadSalesAsync();
    }

    private void loadCustomersFilterAsync() {
        Customer prev = cmbCustomerFilter != null ? cmbCustomerFilter.getValue() : null;
        Long desiredId = pendingCustomerId != null ? pendingCustomerId : (prev != null ? prev.getId() : null);

        cmbCustomerFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Customer c) {
                if (c == null) return "All Customers";
                String bus = (c.getBusinessName() != null && !c.getBusinessName().isBlank()) ? " (" + c.getBusinessName() + ")" : "";
                return String.format("[%s] %s%s", c.getCustomerCode(), c.getName(), bus);
            }

            @Override
            public Customer fromString(String string) {
                return null;
            }
        });

        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() {
                return salesService.getAllActiveCustomers();
            }

            @Override
            protected void succeeded() {
                isResettingFilters = true;
                try {
                    ObservableList<Customer> list = FXCollections.observableArrayList();
                    list.add(null); // Represents "All Customers"
                    list.addAll(getValue());
                    cmbCustomerFilter.setItems(list);
                    Customer match = null;
                    if (desiredId != null) {
                        match = list.stream().filter(c -> c != null && desiredId.equals(c.getId())).findFirst().orElse(null);
                        pendingCustomerId = null;
                    }
                    cmbCustomerFilter.setValue(match);
                } finally {
                    isResettingFilters = false;
                }
                if (desiredId != null) {
                    loadSalesAsync();
                }
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.WARNING, "Failed loading customer filter", getException());
            }
        };
        Thread t = new Thread(task, "sales-customer-filter");
        t.setDaemon(true);
        t.start();
    }

    public void filterByCustomer(Long customerId) {
        if (customerId == null) return;
        this.pendingCustomerId = customerId;
        if (cmbCustomerFilter.getItems() != null && !cmbCustomerFilter.getItems().isEmpty()) {
            for (Customer c : cmbCustomerFilter.getItems()) {
                if (c != null && customerId.equals(c.getId())) {
                    this.pendingCustomerId = null;
                    cmbCustomerFilter.setValue(c);
                    return;
                }
            }
        }
    }

    private void setupTableColumns() {
        colInvoiceNo.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getInvoiceNo()));

        colSaleDate.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFormattedSaleDate()));

        colCustomer.setCellValueFactory(cellData -> {
            CustomerSale sale = cellData.getValue();
            String name = sale.getCustomerName();
            if (sale.getCustomerBusinessName() != null && !sale.getCustomerBusinessName().isBlank()) {
                name += " (" + sale.getCustomerBusinessName() + ")";
            }
            return new SimpleStringProperty(name);
        });

        colGrossTotal.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFormattedGrossTotal()));

        colDiscount.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFormattedDiscount()));

        colNetTotal.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFormattedNetTotal()));

        colPaidAmount.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFormattedAmountReceived()));

        colOutstanding.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getFormattedOutstandingAmount()));

        // Status Badge column
        colStatus.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(status);
                    if ("FINALIZED".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-border-color: #86efac; -fx-border-radius: 4px;");
                    } else if ("CANCELLED".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-border-color: #fca5a5; -fx-border-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-background-color: #f1f5f9; -fx-text-fill: #475569; -fx-border-color: #cbd5e1; -fx-border-radius: 4px;");
                    }
                    HBox box = new HBox(badge);
                    box.setAlignment(Pos.CENTER);
                    setGraphic(box);
                    setText(null);
                }
            }
        });

        // Payment Status Badge column
        colPaymentStatus.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getPaymentStatus()));
        colPaymentStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(status);
                    if ("FULLY_PAID".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2px 6px; -fx-background-radius: 4px; -fx-background-color: #dcfce7; -fx-text-fill: #15803d;");
                    } else if ("PARTIALLY_PAID".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2px 6px; -fx-background-radius: 4px; -fx-background-color: #fef3c7; -fx-text-fill: #b45309;");
                    } else if ("UNPAID".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 2px 6px; -fx-background-radius: 4px; -fx-background-color: #fee2e2; -fx-text-fill: #b91c1c;");
                    } else {
                        badge.setStyle("-fx-font-size: 10px; -fx-padding: 2px 6px; -fx-background-radius: 4px; -fx-background-color: #f1f5f9; -fx-text-fill: #64748b;");
                    }
                    HBox box = new HBox(badge);
                    box.setAlignment(Pos.CENTER);
                    setGraphic(box);
                    setText(null);
                }
            }
        });

        // Actions column
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnView = new Button("View");
            private final Button btnPay = new Button("Pay");
            private final Button btnEdit = new Button("Edit");
            private final Button btnCancel = new Button("Cancel");
            private final Button btnDelete = new Button("Delete");
            private final HBox box = new HBox(6.0, btnView, btnPay, btnEdit, btnCancel, btnDelete);

            {
                box.setAlignment(Pos.CENTER);

                btnView.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #f1f5f9; -fx-text-fill: #334155; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnPay.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-border-color: #86efac; -fx-border-radius: 4px; -fx-font-weight: bold; -fx-cursor: hand;");
                btnEdit.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #eff6ff; -fx-text-fill: #1d4ed8; -fx-border-color: #bfdbfe; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnCancel.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #fff1f2; -fx-text-fill: #be123c; -fx-border-color: #fecdd3; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnDelete.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #fef2f2; -fx-text-fill: #991b1b; -fx-border-color: #fecaca; -fx-border-radius: 4px; -fx-cursor: hand;");

                btnView.setOnAction(e -> {
                    CustomerSale sale = getTableRow().getItem();
                    if (sale != null) openDetailsDialog(sale.getSaleId());
                });

                btnPay.setOnAction(e -> {
                    CustomerSale sale = getTableRow().getItem();
                    if (sale != null) openPaymentDialog(sale.getCustomerId());
                });

                btnEdit.setOnAction(e -> {
                    CustomerSale sale = getTableRow().getItem();
                    if (sale != null) openFormDialog(sale);
                });

                btnCancel.setOnAction(e -> {
                    CustomerSale sale = getTableRow().getItem();
                    if (sale != null) handleCancelSaleRow(sale);
                });

                btnDelete.setOnAction(e -> {
                    CustomerSale sale = getTableRow().getItem();
                    if (sale != null) handleDeleteDraftRow(sale);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    CustomerSale sale = getTableRow().getItem();
                    boolean isDraft = sale.isDraft();
                    boolean isFinalized = sale.isFinalized();
                    boolean canPay = isFinalized && !sale.isFullyPaid();

                    btnPay.setVisible(canPay);
                    btnPay.setManaged(canPay);

                    btnEdit.setVisible(isDraft);
                    btnEdit.setManaged(isDraft);

                    btnDelete.setVisible(isDraft);
                    btnDelete.setManaged(isDraft);

                    btnCancel.setVisible(isFinalized);
                    btnCancel.setManaged(isFinalized);

                    setGraphic(box);
                }
            }
        });

        tblSales.setItems(salesList);
    }

    public void loadSalesAsync() {
        if (boxLoading != null) {
            boxLoading.setVisible(true);
            boxLoading.setManaged(true);
        }

        String query = txtSearch != null ? txtSearch.getText() : null;

        Customer cust = (cmbCustomerFilter != null) ? cmbCustomerFilter.getValue() : null;
        Long customerId = cust != null ? cust.getId() : null;

        String statusOption = cmbStatusFilter != null ? cmbStatusFilter.getValue() : "All Statuses";
        String statusFilter = "ALL";
        if ("Draft Only".equalsIgnoreCase(statusOption)) statusFilter = "DRAFT";
        else if ("Finalized Only".equalsIgnoreCase(statusOption)) statusFilter = "FINALIZED";
        else if ("Cancelled Only".equalsIgnoreCase(statusOption)) statusFilter = "CANCELLED";

        LocalDate from = dpFromDate != null ? dpFromDate.getValue() : null;
        LocalDate to = dpToDate != null ? dpToDate.getValue() : null;

        String sortOption = cmbSortBy != null ? cmbSortBy.getValue() : "Newest Date First";
        String sortBy = "DATE_DESC";
        if ("Oldest Date First".equalsIgnoreCase(sortOption)) sortBy = "DATE_ASC";
        else if ("Highest Net Total".equalsIgnoreCase(sortOption)) sortBy = "TOTAL_DESC";
        else if ("Lowest Net Total".equalsIgnoreCase(sortOption)) sortBy = "TOTAL_ASC";
        else if ("Invoice Number".equalsIgnoreCase(sortOption)) sortBy = "INVOICE_ASC";

        final long seq = salesLoadSeq.incrementAndGet();
        final String finalStatusFilter = statusFilter;
        final String finalSortBy = sortBy;

        Task<List<CustomerSale>> task = new Task<>() {
            @Override
            protected List<CustomerSale> call() {
                return salesService.searchSales(query, customerId, finalStatusFilter, from, to, finalSortBy, 0, 200);
            }

            @Override
            protected void succeeded() {
                if (salesLoadSeq.get() != seq) return;
                if (boxLoading != null) {
                    boxLoading.setVisible(false);
                    boxLoading.setManaged(false);
                }
                List<CustomerSale> results = getValue();
                salesList.setAll(results);
                if (lblRecordCount != null) {
                    lblRecordCount.setText(String.format("Showing %d invoices", results.size()));
                }
                updateKpis(results, seq);
            }

            @Override
            protected void failed() {
                if (salesLoadSeq.get() != seq) return;
                if (boxLoading != null) {
                    boxLoading.setVisible(false);
                    boxLoading.setManaged(false);
                }
                LOGGER.log(Level.SEVERE, "Failed loading customer sales", getException());
            }
        };

        Thread t = new Thread(task, "search-customer-sales");
        t.setDaemon(true);
        t.start();
    }

    private void updateKpis(List<CustomerSale> currentFilteredSales, long seq) {
        Task<Void> statsTask = new Task<>() {
            private BigDecimal todaySales = BigDecimal.ZERO;
            private int todayCount = 0;
            private int draftsCount = 0;
            private BigDecimal periodSales = BigDecimal.ZERO;
            private BigDecimal totalOutstanding = BigDecimal.ZERO;

            @Override
            protected Void call() {
                todaySales = salesService.getTodayFinalizedSalesTotal();
                todayCount = salesService.getTodayFinalizedSalesCount();
                draftsCount = salesService.getDraftSalesCount();

                for (CustomerSale s : currentFilteredSales) {
                    if (s.isFinalized()) {
                        if (s.getNetTotal() != null) {
                            periodSales = periodSales.add(s.getNetTotal());
                        }
                        if (s.getOutstandingAmount() != null) {
                            totalOutstanding = totalOutstanding.add(s.getOutstandingAmount());
                        }
                    }
                }
                return null;
            }

            @Override
            protected void succeeded() {
                if (salesLoadSeq.get() != seq) return;
                if (lblStatTodaySales != null) lblStatTodaySales.setText(CurrencyFormatter.format(todaySales));
                if (lblStatTodayCount != null) lblStatTodayCount.setText(todayCount + " finalized invoices");
                if (lblStatPeriodSales != null) lblStatPeriodSales.setText(CurrencyFormatter.format(periodSales));
                if (lblStatPeriodCount != null) lblStatPeriodCount.setText(currentFilteredSales.size() + " matching invoices");
                if (lblStatTotalOutstanding != null) lblStatTotalOutstanding.setText(CurrencyFormatter.format(totalOutstanding));
                if (lblStatDraftsCount != null) lblStatDraftsCount.setText(String.valueOf(draftsCount));
            }
        };

        Thread t = new Thread(statsTask, "sales-kpi-stats");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleRefresh() {
        refreshOnShow();
    }

    @FXML
    private void handleClearSearch() {
        if (txtSearch != null) {
            if (searchDebounce != null) searchDebounce.stop();
            txtSearch.clear();
            loadSalesAsync();
        }
    }

    @FXML
    private void handleClearDates() {
        isResettingFilters = true;
        try {
            if (dpFromDate != null) dpFromDate.setValue(null);
            if (dpToDate != null) dpToDate.setValue(null);
        } finally {
            isResettingFilters = false;
        }
        loadSalesAsync();
    }

    @FXML
    private void handleClearFilters() {
        isResettingFilters = true;
        try {
            if (searchDebounce != null) searchDebounce.stop();
            if (txtSearch != null) txtSearch.clear();
            if (cmbCustomerFilter != null) cmbCustomerFilter.setValue(null);
            if (cmbStatusFilter != null) cmbStatusFilter.setValue("All Statuses");
            if (dpFromDate != null) dpFromDate.setValue(null);
            if (dpToDate != null) dpToDate.setValue(null);
            if (cmbSortBy != null) cmbSortBy.setValue("Newest Date First");
        } finally {
            isResettingFilters = false;
        }
        loadSalesAsync();
    }

    @FXML
    private void handleNewSale() {
        openFormDialog(null);
    }

    @FXML
    private void handleRecordPayment() {
        Customer selected = cmbCustomerFilter != null ? cmbCustomerFilter.getValue() : null;
        openPaymentDialog(selected != null ? selected.getId() : null);
    }

    private void openPaymentDialog(Long customerId) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-payment-form-dialog.fxml"));
            Parent root = loader.load();

            CustomerPaymentController controller = loader.getController();
            if (customerId != null) {
                controller.preselectCustomerById(customerId);
            }
            controller.setOnSaveSuccess(saved -> loadSalesAsync());

            Stage stage = new Stage();
            stage.setTitle("Record Customer Payment (Internal)");
            stage.initModality(Modality.APPLICATION_MODAL);
            StageManager.getInstance().configureModalStage(stage, root, 960, 710, 760, 560);
            stage.showAndWait();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer payment dialog", e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open payment dialog: " + e.getMessage());
        }
    }

    private void openFormDialog(CustomerSale saleToEdit) {
        if (saleToEdit != null && saleToEdit.getSaleId() != null) {
            Task<CustomerSale> fetchTask = new Task<>() {
                @Override
                protected CustomerSale call() {
                    return salesService.getSaleById(saleToEdit.getSaleId()).orElse(saleToEdit);
                }
            };
            fetchTask.setOnSucceeded(ev -> launchSaleDialogModal(fetchTask.getValue()));
            fetchTask.setOnFailed(ev -> showAlert(Alert.AlertType.ERROR, "Load Error",
                    com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(fetchTask.getException(), "loading invoice details")));
            Thread t = new Thread(fetchTask, "open-sale-dialog");
            t.setDaemon(true);
            t.start();
        } else {
            launchSaleDialogModal(null);
        }
    }

    private void launchSaleDialogModal(CustomerSale fullSale) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-sale-form-dialog.fxml"));
            Parent root = loader.load();

            CustomerSaleController controller = loader.getController();
            if (fullSale != null) {
                controller.setSaleToEdit(fullSale);
            }
            controller.setOnSaveSuccess(saved -> loadSalesAsync());

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(fullSale == null ? "New Customer Sale" : "Edit Customer Sale - " + fullSale.getInvoiceNo());
            StageManager.getInstance().configureModalStage(stage, root, 1000, 690, 780, 580);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer sale form dialog", e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open sale dialog: " + e.getMessage());
        }
    }

    private void openDetailsDialog(Long saleId) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-sale-details-dialog.fxml"));
            Parent root = loader.load();

            CustomerSaleDetailsDialogController controller = loader.getController();
            controller.loadSale(saleId);
            controller.setOnStateChanged(this::loadSalesAsync);

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Customer Sales Invoice Details");
            StageManager.getInstance().configureModalStage(stage, root, 920, 660, 750, 560);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening sale details dialog", e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open invoice details: " + e.getMessage());
        }
    }

    private void handleCancelSaleRow(CustomerSale sale) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Cancel Finalized Invoice");
        dialog.setHeaderText("Cancel Invoice " + sale.getInvoiceNo() + " (" + sale.getCustomerName() + ")");
        dialog.setContentText("Enter cancellation reason (mandatory):");

        Optional<String> result = dialog.showAndWait();
        if (result.isPresent()) {
            String reason = result.get().trim();
            if (reason.isBlank()) {
                showAlert(Alert.AlertType.ERROR, "Cancellation Error", "Cancellation reason is mandatory.");
                return;
            }

            Task<Boolean> task = new Task<>() {
                @Override
                protected Boolean call() {
                    return salesService.cancelSale(sale.getSaleId(), reason);
                }

                @Override
                protected void succeeded() {
                    loadSalesAsync();
                }

                @Override
                protected void failed() {
                    showAlert(Alert.AlertType.ERROR, "Cancellation Failed", getException().getMessage());
                }
            };
            new Thread(task).start();
        }
    }

    private void handleDeleteDraftRow(CustomerSale sale) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Draft Invoice");
        confirm.setHeaderText("Delete draft invoice " + sale.getInvoiceNo() + "?");
        confirm.setContentText("This draft invoice will be permanently removed. Proceed?");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            Task<Boolean> task = new Task<>() {
                @Override
                protected Boolean call() {
                    return salesService.deleteDraft(sale.getSaleId());
                }

                @Override
                protected void succeeded() {
                    loadSalesAsync();
                }

                @Override
                protected void failed() {
                    showAlert(Alert.AlertType.ERROR, "Delete Failed", getException().getMessage());
                }
            };
            new Thread(task).start();
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Platform.runLater(() -> {
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(content);
            alert.showAndWait();
        });
    }
}

