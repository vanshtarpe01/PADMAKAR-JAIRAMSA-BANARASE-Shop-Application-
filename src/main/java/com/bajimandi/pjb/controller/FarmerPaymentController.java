package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerPayment;
import com.bajimandi.pjb.model.PaymentAllocation;
import com.bajimandi.pjb.service.FarmerPaymentService;
import com.bajimandi.pjb.service.FarmerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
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
import javafx.scene.layout.Pane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmer Payments Directory and Management screen.
 * Supports searching, filtering by mode/farmer/date range, summary KPI cards,
 * recording new payments, viewing payment details, and voucher printing.
 */
public class FarmerPaymentController {

    private static final Logger LOGGER = Logger.getLogger(FarmerPaymentController.class.getName());

    // --- Search & Filter Bar ---
    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbModeFilter;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddPayment;

    @FXML private ComboBox<Farmer> cmbFarmerFilter;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnClearFilters;

    // --- Mini KPI Stat Strip ---
    @FXML private Label lblStatTotalDisbursed;
    @FXML private Label lblStatTotalAllocated;
    @FXML private Label lblStatTotalAdvance;
    @FXML private Label lblStatTodayPayments;

    // --- Table & Columns ---
    @FXML private TableView<FarmerPayment> tblPayments;
    @FXML private TableColumn<FarmerPayment, String> colPaymentNo;
    @FXML private TableColumn<FarmerPayment, String> colDate;
    @FXML private TableColumn<FarmerPayment, String> colFarmer;
    @FXML private TableColumn<FarmerPayment, String> colAmount;
    @FXML private TableColumn<FarmerPayment, String> colPaymentMode;
    @FXML private TableColumn<FarmerPayment, String> colAllocated;
    @FXML private TableColumn<FarmerPayment, String> colAdvance;
    @FXML private TableColumn<FarmerPayment, String> colReference;
    @FXML private TableColumn<FarmerPayment, Void> colActions;

    @FXML private Label lblTablePlaceholder;
    @FXML private Label lblRecordCount;

    // --- Services ---
    private final FarmerPaymentService paymentService = FarmerPaymentService.getInstance();
    private final FarmerService farmerService = FarmerService.getInstance();

    // --- Data ---
    private final ObservableList<FarmerPayment> paymentsList = FXCollections.observableArrayList();
    private final ObservableList<Farmer> activeFarmers = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        LOGGER.info("Initializing FarmerPaymentController...");

        setupFilters();
        setupTableColumns();
        loadActiveFarmersAsync();
        loadPaymentsAsync();
    }

    private void setupFilters() {
        // Mode filter
        cmbModeFilter.setItems(FXCollections.observableArrayList("All Modes", "CASH", "UPI", "BANK"));
        cmbModeFilter.setValue("All Modes");
        cmbModeFilter.setOnAction(e -> loadPaymentsAsync());

        // Sort By filter
        cmbSortBy.setItems(FXCollections.observableArrayList(
                "Newest Date First",
                "Oldest Date First",
                "Highest Amount First",
                "Lowest Amount First",
                "Payment Number (A-Z)"
        ));
        cmbSortBy.setValue("Newest Date First");
        cmbSortBy.setOnAction(e -> loadPaymentsAsync());

        // Date pickers
        dpFromDate.valueProperty().addListener((obs, oldV, newV) -> loadPaymentsAsync());
        dpToDate.valueProperty().addListener((obs, oldV, newV) -> loadPaymentsAsync());

        // Debounced search text listener
        txtSearch.textProperty().addListener((obs, oldV, newV) -> {
            btnClearSearch.setVisible(newV != null && !newV.isEmpty());
            loadPaymentsAsync();
        });
        btnClearSearch.setVisible(false);

        // Farmer ComboBox string converter
        cmbFarmerFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Farmer f) {
                if (f == null) return "All Farmers";
                if (f.getId() == null) return f.getFullName();
                String village = (f.getVillage() != null && !f.getVillage().isBlank()) ? " (" + f.getVillage() + ")" : "";
                return f.getFullName() + village;
            }

            @Override
            public Farmer fromString(String string) {
                return null;
            }
        });

        cmbFarmerFilter.setOnAction(e -> loadPaymentsAsync());
    }

    private void setupTableColumns() {
        colPaymentNo.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getPaymentNumber() != null ? data.getValue().getPaymentNumber() : "PAY-" + data.getValue().getPaymentId()));

        colDate.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedDate() != null ? data.getValue().getFormattedDate() : "-"));

        colFarmer.setCellValueFactory(data -> {
            FarmerPayment p = data.getValue();
            String name = p.getFarmerName() != null ? p.getFarmerName() : "Farmer #" + p.getFarmerId();
            if (p.getFarmerVillage() != null && !p.getFarmerVillage().isBlank()) {
                name += " (" + p.getFarmerVillage() + ")";
            }
            return new SimpleStringProperty(name);
        });

        colAmount.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedAmount() != null ? data.getValue().getFormattedAmount() : "₹ 0.00"));

        colPaymentMode.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getPaymentMode() != null ? data.getValue().getPaymentMode().toUpperCase() : "CASH"));

        // Custom cell factory for payment mode badge
        colPaymentMode.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String mode, boolean empty) {
                super.updateItem(mode, empty);
                if (empty || mode == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label badge = new Label(mode);
                    badge.getStyleClass().add("badge");
                    if ("UPI".equals(mode)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #15803d; -fx-background-color: #dcfce7; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    } else if ("BANK".equals(mode)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #0369a1; -fx-background-color: #e0f2fe; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #b45309; -fx-background-color: #fef3c7; -fx-padding: 2px 7px; -fx-background-radius: 4px;");
                    }
                    setGraphic(badge);
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                }
            }
        });

        colAllocated.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedAllocatedAmount() != null ? data.getValue().getFormattedAllocatedAmount() : "₹ 0.00"));

        colAdvance.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedUnallocatedAdvance() != null ? data.getValue().getFormattedUnallocatedAdvance() : "₹ 0.00"));

        colAdvance.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    FarmerPayment p = getTableRow() != null ? getTableRow().getItem() : null;
                    if (p != null && p.getUnallocatedAdvance() != null && p.getUnallocatedAdvance().compareTo(BigDecimal.ZERO) > 0) {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #059669;");
                    } else {
                        setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #64748b;");
                    }
                }
            }
        });

        colReference.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getReferenceNumber() != null && !data.getValue().getReferenceNumber().isBlank()
                        ? data.getValue().getReferenceNumber() : "-"));

        // Actions column: View Details and Print Voucher
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnView = new Button("View");
            private final Button btnPrint = new Button("Print");
            private final HBox box = new HBox(6.0, btnView, btnPrint);

            {
                box.setAlignment(Pos.CENTER);
                btnView.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #e0f2fe; -fx-text-fill: #0369a1; -fx-border-color: #bae6fd; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnPrint.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #f8fafc; -fx-text-fill: #475569; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");

                btnView.setOnAction(e -> {
                    FarmerPayment p = getTableRow().getItem();
                    if (p != null) {
                        handleViewDetails(p);
                    }
                });

                btnPrint.setOnAction(e -> {
                    FarmerPayment p = getTableRow().getItem();
                    if (p != null) {
                        handlePrintVoucher(p);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    setGraphic(box);
                }
            }
        });

        tblPayments.setItems(paymentsList);
    }

    private void loadActiveFarmersAsync() {
        Task<List<Farmer>> task = new Task<>() {
            @Override
            protected List<Farmer> call() throws Exception {
                return farmerService.getAllActiveFarmers();
            }
        };

        task.setOnSucceeded(e -> {
            activeFarmers.clear();
            Farmer allOption = new Farmer();
            allOption.setId(null);
            allOption.setFullName("All Farmers");
            activeFarmers.add(allOption);
            activeFarmers.addAll(task.getValue());

            cmbFarmerFilter.setItems(activeFarmers);
            cmbFarmerFilter.setValue(allOption);
        });

        task.setOnFailed(e -> LOGGER.log(Level.WARNING, "Failed to load active farmers: " + task.getException().getMessage()));
        new Thread(task).start();
    }

    public void loadPaymentsAsync() {
        String search = txtSearch != null ? txtSearch.getText() : null;
        String modeStr = cmbModeFilter != null ? cmbModeFilter.getValue() : "All Modes";
        String mode = ("All Modes".equals(modeStr) || modeStr == null) ? null : modeStr;

        Farmer selectedFarmer = cmbFarmerFilter != null ? cmbFarmerFilter.getValue() : null;
        Long farmerId = (selectedFarmer != null && selectedFarmer.getId() != null) ? selectedFarmer.getId() : null;

        LocalDate fromDate = dpFromDate != null ? dpFromDate.getValue() : null;
        LocalDate toDate = dpToDate != null ? dpToDate.getValue() : null;
        String sortBy = cmbSortBy != null ? cmbSortBy.getValue() : "Newest Date First";

        if (lblTablePlaceholder != null) {
            lblTablePlaceholder.setText("Loading payment records...");
        }

        Task<List<FarmerPayment>> task = new Task<>() {
            @Override
            protected List<FarmerPayment> call() throws Exception {
                return paymentService.searchPayments(search, farmerId, mode, fromDate, toDate, sortBy);
            }
        };

        task.setOnSucceeded(e -> {
            List<FarmerPayment> results = task.getValue();
            paymentsList.setAll(results);

            if (lblRecordCount != null) {
                lblRecordCount.setText(String.format("Showing %d payment%s", results.size(), results.size() == 1 ? "" : "s"));
            }

            if (lblTablePlaceholder != null) {
                lblTablePlaceholder.setText("No farmer payment records found matching criteria.");
            }

            updateKpiCards(results);
        });

        task.setOnFailed(e -> {
            LOGGER.log(Level.SEVERE, "Failed loading payments: " + task.getException().getMessage(), task.getException());
            if (lblTablePlaceholder != null) {
                lblTablePlaceholder.setText("Error loading payments: " + task.getException().getMessage());
            }
        });

        new Thread(task).start();
    }

    private void updateKpiCards(List<FarmerPayment> currentFilteredPayments) {
        // Query overall and today's stats asynchronously for accuracy
        Task<Void> statsTask = new Task<>() {
            private BigDecimal totalDisbursed = BigDecimal.ZERO;
            private BigDecimal totalAllocated = BigDecimal.ZERO;
            private BigDecimal totalAdvance = BigDecimal.ZERO;
            private BigDecimal todayDisbursed = BigDecimal.ZERO;

            @Override
            protected Void call() throws Exception {
                // Compute from filtered view or overall
                totalDisbursed = paymentService.getTotalPaymentsAmount();
                todayDisbursed = paymentService.getTodayPaymentsAmount();

                for (FarmerPayment p : currentFilteredPayments) {
                    if (p.getAllocatedAmount() != null) {
                        totalAllocated = totalAllocated.add(p.getAllocatedAmount());
                    }
                    if (p.getUnallocatedAdvance() != null) {
                        totalAdvance = totalAdvance.add(p.getUnallocatedAdvance());
                    }
                }
                return null;
            }

            @Override
            protected void succeeded() {
                if (lblStatTotalDisbursed != null) {
                    lblStatTotalDisbursed.setText(CurrencyFormatter.formatRupees(totalDisbursed));
                }
                if (lblStatTotalAllocated != null) {
                    lblStatTotalAllocated.setText(CurrencyFormatter.formatRupees(totalAllocated));
                }
                if (lblStatTotalAdvance != null) {
                    lblStatTotalAdvance.setText(CurrencyFormatter.formatRupees(totalAdvance));
                }
                if (lblStatTodayPayments != null) {
                    lblStatTodayPayments.setText(CurrencyFormatter.formatRupees(todayDisbursed));
                }
            }
        };

        new Thread(statsTask).start();
    }

    // --- Action Handlers ---

    @FXML
    private void handleClearSearch() {
        if (txtSearch != null) {
            txtSearch.clear();
        }
    }

    @FXML
    private void handleClearFilters() {
        if (txtSearch != null) txtSearch.clear();
        if (cmbModeFilter != null) cmbModeFilter.setValue("All Modes");
        if (cmbSortBy != null) cmbSortBy.setValue("Newest Date First");
        if (dpFromDate != null) dpFromDate.setValue(null);
        if (dpToDate != null) dpToDate.setValue(null);
        if (!activeFarmers.isEmpty() && cmbFarmerFilter != null) {
            cmbFarmerFilter.setValue(activeFarmers.get(0));
        }
        loadPaymentsAsync();
    }

    @FXML
    private void handleRefresh() {
        loadPaymentsAsync();
    }

    @FXML
    private void handleNewPayment() {
        openPaymentFormDialog(null);
    }

    /**
     * Opens the payment form dialog optionally pre-selecting a farmer.
     *
     * @param preselectedFarmer Optional farmer to pre-populate.
     */
    public void openPaymentFormDialog(Farmer preselectedFarmer) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/farmer-payment-form-dialog.fxml"));
            Parent root = loader.load();

            FarmerPaymentFormDialogController controller = loader.getController();
            if (preselectedFarmer != null) {
                controller.preselectFarmer(preselectedFarmer);
            }

            controller.setOnSaveSuccess(savedPayment -> {
                loadPaymentsAsync();
                // Optionally open details/voucher immediately
                handleViewDetails(savedPayment);
            });

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Record Farmer Payment / शेतकरी पेमेंट नोंदणी");
            stage.setScene(new Scene(root));
            stage.setResizable(true);
            stage.setMinWidth(920);
            stage.setMinHeight(650);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening farmer payment form dialog: " + e.getMessage(), e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open payment form: " + e.getMessage());
        }
    }

    private void handleViewDetails(FarmerPayment payment) {
        if (payment == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/farmer-payment-detail-dialog.fxml"));
            Parent root = loader.load();

            FarmerPaymentDetailDialogController controller = loader.getController();
            controller.loadPayment(payment);

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Payment Voucher - " + (payment.getPaymentNumber() != null ? payment.getPaymentNumber() : "PAY-" + payment.getPaymentId()));
            stage.setScene(new Scene(root));
            stage.setResizable(true);
            stage.setMinWidth(740);
            stage.setMinHeight(600);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening payment detail dialog: " + e.getMessage(), e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open payment voucher details: " + e.getMessage());
        }
    }

    private void handlePrintVoucher(FarmerPayment payment) {
        if (payment == null) return;
        handleViewDetails(payment);
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

