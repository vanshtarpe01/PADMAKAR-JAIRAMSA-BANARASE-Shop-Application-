package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerBill;
import com.bajimandi.pjb.service.FarmerBillingService;
import com.bajimandi.pjb.service.FarmerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import com.bajimandi.pjb.service.pdf.PdfReportService;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmer Billing Management Directory.
 * Displays all mandi auction bills, draft entries, finalized bills, status filtering,
 * date range querying, financial KPI summaries, and bill actions (View, Edit, Cancel, Print).
 */
public class FarmerBillingController {

    private static final Logger LOGGER = Logger.getLogger(FarmerBillingController.class.getName());

    // --- Filter Controls ---
    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddBill;

    @FXML private ComboBox<Farmer> cmbFarmerFilter;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnClearDates;

    // --- Mini KPI Labels ---
    @FXML private Label lblStatFinalizedCount;
    @FXML private Label lblStatTodayPayable;
    @FXML private Label lblStatTotalPayable;
    @FXML private Label lblStatDraftsCount;

    // --- Loading & Table ---
    @FXML private HBox boxLoading;
    @FXML private TableView<FarmerBill> tblBills;
    @FXML private TableColumn<FarmerBill, String> colBillNo;
    @FXML private TableColumn<FarmerBill, String> colBillDate;
    @FXML private TableColumn<FarmerBill, String> colFarmer;
    @FXML private TableColumn<FarmerBill, Integer> colBags;
    @FXML private TableColumn<FarmerBill, String> colNetWeight;
    @FXML private TableColumn<FarmerBill, String> colGrossTotal;
    @FXML private TableColumn<FarmerBill, String> colExpenseTotal;
    @FXML private TableColumn<FarmerBill, String> colNetPayable;
    @FXML private TableColumn<FarmerBill, String> colStatus;
    @FXML private TableColumn<FarmerBill, Void> colActions;

    @FXML private Label lblRecordCount;

    // --- Services ---
    private final FarmerBillingService billingService = new FarmerBillingService();
    private final FarmerService farmerService = new FarmerService();

    // --- State ---
    private final ObservableList<FarmerBill> billsList = FXCollections.observableArrayList();
    private final ObservableList<Farmer> activeFarmers = FXCollections.observableArrayList();
    private final java.util.concurrent.atomic.AtomicLong billsLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private boolean isResettingFilters = false;
    private javafx.animation.PauseTransition searchDebounce;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing FarmerBillingController...");

        setupFilters();
        setupTable();
        loadActiveFarmersAsync();
        loadBillsAsync();
    }

    private void setupFilters() {
        // Status Filter
        cmbStatusFilter.setItems(FXCollections.observableArrayList(
                "All Statuses", "Finalized Only", "Drafts Only", "Cancelled Only"
        ));
        cmbStatusFilter.setValue("All Statuses");
        cmbStatusFilter.valueProperty().addListener((obs, o, n) -> { if (!isResettingFilters) loadBillsAsync(); });

        // Sort By
        cmbSortBy.setItems(FXCollections.observableArrayList(
                "Newest Date First", "Oldest Date First", "Highest Net Payable", "Bill Number (Desc)"
        ));
        cmbSortBy.setValue("Newest Date First");
        cmbSortBy.valueProperty().addListener((obs, o, n) -> { if (!isResettingFilters) loadBillsAsync(); });

        // Farmer Filter
        cmbFarmerFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Farmer f) {
                if (f == null || f.getId() == null) return "All Farmers";
                return f.getName() + " (" + (f.getVillage() != null ? f.getVillage() : "") + ")";
            }

            @Override
            public Farmer fromString(String string) {
                return null;
            }
        });
        cmbFarmerFilter.valueProperty().addListener((obs, o, n) -> { if (!isResettingFilters) loadBillsAsync(); });

        // Date Pickers
        dpFromDate.valueProperty().addListener((obs, o, n) -> { if (!isResettingFilters) loadBillsAsync(); });
        dpToDate.valueProperty().addListener((obs, o, n) -> { if (!isResettingFilters) loadBillsAsync(); });

        // Search debounce + Enter trigger
        searchDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(260));
        searchDebounce.setOnFinished(e -> loadBillsAsync());
        txtSearch.textProperty().addListener((obs, o, n) -> {
            if (!isResettingFilters) {
                searchDebounce.playFromStart();
            }
        });
        txtSearch.setOnAction(e -> {
            searchDebounce.stop();
            loadBillsAsync();
        });
    }

    private void setupTable() {
        colBillNo.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getBillNo()));
        colBillNo.setStyle("-fx-alignment: CENTER; -fx-font-family: monospace; -fx-font-weight: bold;");

        colBillDate.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedBillDate()));

        colFarmer.setCellValueFactory(data -> {
            FarmerBill b = data.getValue();
            String village = (b.getFarmerVillage() != null && !b.getFarmerVillage().isBlank()) ? " (" + b.getFarmerVillage() + ")" : "";
            return new javafx.beans.property.SimpleStringProperty((b.getFarmerName() != null ? b.getFarmerName() : "N/A") + village);
        });

        colBags.setCellValueFactory(data ->
                new javafx.beans.property.SimpleIntegerProperty(data.getValue().getTotalBags()).asObject());

        colNetWeight.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(String.format("%.3f", data.getValue().getTotalWeightKg().doubleValue())));

        colGrossTotal.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedGrossTotal()));

        colExpenseTotal.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedExpenseTotal()));

        colNetPayable.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedNetPayable()));
        colNetPayable.setStyle("-fx-alignment: CENTER_RIGHT; -fx-font-weight: bold; -fx-text-fill: #047857;");

        // Status Badge Column
        colStatus.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();
            {
                badge.setStyle("-fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 10px;");
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<FarmerBill> row = getTableRow();
                FarmerBill bill = (row != null) ? row.getItem() : null;
                if (empty || bill == null) {
                    setGraphic(null);
                } else {
                    if (bill.isFinalized()) {
                        BigDecimal paid = bill.getAmountPaid();
                        BigDecimal net = bill.getNetPayable();
                        if (paid.compareTo(net) >= 0 && net.compareTo(BigDecimal.ZERO) > 0) {
                            badge.setText("PAID");
                            badge.setStyle("-fx-background-color: #d1fae5; -fx-text-fill: #065f46; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 10px; -fx-border-color: #a7f3d0; -fx-border-radius: 10px;");
                        } else if (paid.compareTo(BigDecimal.ZERO) > 0) {
                            badge.setText("PARTIAL");
                            badge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 10px; -fx-border-color: #fde68a; -fx-border-radius: 10px;");
                        } else {
                            badge.setText("UNPAID");
                            badge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 10px; -fx-border-color: #fca5a5; -fx-border-radius: 10px;");
                        }
                    } else if (bill.isCancelled()) {
                        badge.setText("CANCELLED");
                        badge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #64748b; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 10px; -fx-border-color: #cbd5e1; -fx-border-radius: 10px;");
                    } else {
                        badge.setText("DRAFT");
                        badge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 10px; -fx-border-color: #fde68a; -fx-border-radius: 10px;");
                    }
                    setGraphic(badge);
                }
            }
        });

        // Action Buttons Column
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnView = new Button("View");
            private final Button btnEdit = new Button("Edit");
            private final Button btnCancel = new Button("Cancel");
            private final Button btnDelete = new Button("Delete");
            private final Button btnPrint = new Button("Print");
            private final HBox actionBox = new HBox(4.0);

            {
                btnView.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #f1f5f9; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnEdit.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #e0f2fe; -fx-text-fill: #0369a1; -fx-border-color: #bae6fd; -fx-border-radius: 4px; -fx-cursor: hand; -fx-font-weight: bold;");
                btnCancel.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-border-color: #fca5a5; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnDelete.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: transparent; -fx-text-fill: #94a3b8; -fx-cursor: hand;");
                btnPrint.setStyle("-fx-font-size: 11px; -fx-padding: 3px 7px; -fx-background-color: #f8fafc; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");

                btnView.setOnAction(e -> {
                    TableRow<FarmerBill> row = getTableRow();
                    if (row != null && row.getItem() != null) openBillDialog(row.getItem());
                });

                btnEdit.setOnAction(e -> {
                    TableRow<FarmerBill> row = getTableRow();
                    if (row != null && row.getItem() != null) openBillDialog(row.getItem());
                });

                btnCancel.setOnAction(e -> {
                    TableRow<FarmerBill> row = getTableRow();
                    if (row != null && row.getItem() != null) handleCancelBill(row.getItem());
                });

                btnDelete.setOnAction(e -> {
                    TableRow<FarmerBill> row = getTableRow();
                    if (row != null && row.getItem() != null) handleDeleteDraft(row.getItem());
                });

                btnPrint.setOnAction(e -> {
                    TableRow<FarmerBill> row = getTableRow();
                    if (row != null && row.getItem() != null) handlePrintBill(row.getItem());
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<FarmerBill> row = getTableRow();
                FarmerBill bill = (row != null) ? row.getItem() : null;
                if (empty || bill == null) {
                    setGraphic(null);
                } else {
                    actionBox.getChildren().clear();

                    actionBox.getChildren().add(btnView);

                    if (bill.isDraft()) {
                        actionBox.getChildren().addAll(btnEdit, btnDelete);
                    } else if (bill.isFinalized()) {
                        actionBox.getChildren().addAll(btnPrint, btnCancel);
                    }

                    setGraphic(actionBox);
                }
            }
        });

        tblBills.setItems(billsList);
    }

    public void refreshOnShow() {
        loadActiveFarmersAsync();
        loadBillsAsync();
    }

    private void loadActiveFarmersAsync() {
        Farmer prev = cmbFarmerFilter.getValue();
        Long prevId = (prev != null) ? prev.getId() : null;

        Task<List<Farmer>> task = new Task<>() {
            @Override
            protected List<Farmer> call() {
                return farmerService.getAllActiveFarmers();
            }

            @Override
            protected void succeeded() {
                isResettingFilters = true;
                try {
                    activeFarmers.clear();
                    Farmer all = new Farmer();
                    all.setId(null);
                    all.setName("All Farmers");
                    activeFarmers.add(all);
                    activeFarmers.addAll(getValue());
                    cmbFarmerFilter.setItems(activeFarmers);
                    Farmer match = all;
                    if (prevId != null) {
                        match = activeFarmers.stream().filter(f -> java.util.Objects.equals(f.getId(), prevId)).findFirst().orElse(all);
                    }
                    cmbFarmerFilter.setValue(match);
                } finally {
                    isResettingFilters = false;
                }
            }
        };
        Thread t = new Thread(task, "billing-farmers-filter");
        t.setDaemon(true);
        t.start();
    }

    public void loadBillsAsync() {
        LocalDate fromDate = dpFromDate.getValue();
        LocalDate toDate = dpToDate.getValue();
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            showAlert(Alert.AlertType.WARNING, "Invalid Date Range", "From Date cannot be after To Date.");
            return;
        }

        final long seq = billsLoadSeq.incrementAndGet();
        boxLoading.setVisible(true);
        boxLoading.setManaged(true);
        btnRefresh.setDisable(true);

        String query = txtSearch.getText() != null ? txtSearch.getText().trim() : "";

        String statusOption = cmbStatusFilter.getValue();
        String statusFilter = "ALL";
        if ("Finalized Only".equalsIgnoreCase(statusOption)) {
            statusFilter = "FINALIZED";
        } else if ("Drafts Only".equalsIgnoreCase(statusOption)) {
            statusFilter = "DRAFT";
        } else if ("Cancelled Only".equalsIgnoreCase(statusOption)) {
            statusFilter = "CANCELLED";
        }

        Farmer selectedFarmer = cmbFarmerFilter.getValue();
        Long farmerId = (selectedFarmer != null && selectedFarmer.getId() != null) ? selectedFarmer.getId() : null;

        String sortOption = cmbSortBy.getValue();
        String sortBy = "DATE_DESC";
        if ("Oldest Date First".equalsIgnoreCase(sortOption)) {
            sortBy = "DATE_ASC";
        } else if ("Highest Net Payable".equalsIgnoreCase(sortOption)) {
            sortBy = "AMOUNT_DESC";
        } else if ("Bill Number (Desc)".equalsIgnoreCase(sortOption)) {
            sortBy = "BILL_NO_DESC";
        }

        final String fStatus = statusFilter;
        final String fSort = sortBy;

        Task<List<FarmerBill>> task = new Task<>() {
            @Override
            protected List<FarmerBill> call() {
                return billingService.searchBills(query, farmerId, fStatus, fromDate, toDate, fSort);
            }

            @Override
            protected void succeeded() {
                if (billsLoadSeq.get() != seq) return;
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
                btnRefresh.setDisable(false);

                List<FarmerBill> results = getValue();
                billsList.setAll(results);
                lblRecordCount.setText(String.format("Showing %d bill records", results.size()));
                updateKpiStatistics(results);
            }

            @Override
            protected void failed() {
                if (billsLoadSeq.get() != seq) return;
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
                btnRefresh.setDisable(false);
                LOGGER.log(Level.SEVERE, "Failed loading bills: " + getException().getMessage(), getException());
            }
        };

        Thread t = new Thread(task, "billing-list-load");
        t.setDaemon(true);
        t.start();
    }

    private void updateKpiStatistics(List<FarmerBill> bills) {
        int finalizedCount = 0;
        int draftsCount = 0;
        BigDecimal totalNetPayable = BigDecimal.ZERO;
        BigDecimal todayNetPayable = BigDecimal.ZERO;
        LocalDate today = LocalDate.now();

        for (FarmerBill b : bills) {
            if (b.isFinalized()) {
                finalizedCount++;
                if (b.getNetPayable() != null) {
                    totalNetPayable = totalNetPayable.add(b.getNetPayable());
                    if (today.equals(b.getBillDate())) {
                        todayNetPayable = todayNetPayable.add(b.getNetPayable());
                    }
                }
            } else if (b.isDraft()) {
                draftsCount++;
            }
        }

        lblStatFinalizedCount.setText(String.valueOf(finalizedCount));
        lblStatTodayPayable.setText(CurrencyFormatter.format(todayNetPayable));
        lblStatTotalPayable.setText(CurrencyFormatter.format(totalNetPayable));
        lblStatDraftsCount.setText(draftsCount + " Drafts");
    }

    // --- Action Handlers ---

    @FXML
    private void handleClearSearch() {
        txtSearch.clear();
        loadBillsAsync();
    }

    @FXML
    private void handleClearFilters() {
        isResettingFilters = true;
        try {
            if (searchDebounce != null) searchDebounce.stop();
            txtSearch.clear();
            cmbStatusFilter.setValue("All Statuses");
            cmbSortBy.setValue("Newest Date First");
            dpFromDate.setValue(null);
            dpToDate.setValue(null);
            if (!activeFarmers.isEmpty()) {
                cmbFarmerFilter.setValue(activeFarmers.get(0));
            }
        } finally {
            isResettingFilters = false;
        }
        loadBillsAsync();
    }

    @FXML
    private void handleRefresh() {
        refreshOnShow();
    }

    @FXML
    private void handleNewBill() {
        openBillDialog(null);
    }

    private void openBillDialog(FarmerBill bill) {
        if (bill != null && bill.getId() != null) {
            Task<FarmerBill> loadTask = new Task<>() {
                @Override
                protected FarmerBill call() {
                    return billingService.getBillById(bill.getId()).orElse(bill);
                }
            };
            loadTask.setOnSucceeded(e -> launchBillDialogModal(loadTask.getValue()));
            loadTask.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Load Error",
                    com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(loadTask.getException(), "opening bill details")));
            Thread t = new Thread(loadTask, "open-bill-dialog");
            t.setDaemon(true);
            t.start();
        } else {
            launchBillDialogModal(null);
        }
    }

    private void launchBillDialogModal(FarmerBill fullBill) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/farmer-bill-form-dialog.fxml"));
            Parent root = loader.load();

            FarmerBillFormDialogController controller = loader.getController();
            controller.setBill(fullBill);
            controller.setOnSaveSuccess(saved -> loadBillsAsync());

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(fullBill == null ? "New Farmer Bill (Patti)" :
                    (fullBill.isFinalized() ? "View Finalized Bill #" + fullBill.getBillNo() : "Edit Draft Bill #" + fullBill.getBillNo()));
            StageManager.getInstance().configureModalStage(stage, root, 1040, 710, 880, 580);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening farmer bill dialog: " + e.getMessage(), e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Unable to open farmer bill form: " + e.getMessage());
        }
    }

    private void handleCancelBill(FarmerBill bill) {
        if (bill == null || bill.getId() == null) return;

        Task<BigDecimal> checkTask = new Task<>() {
            @Override
            protected BigDecimal call() {
                if (billingService.hasAllocatedPayments(bill.getId())) {
                    return billingService.getAllocatedPaymentAmount(bill.getId());
                }
                return null;
            }
        };
        checkTask.setOnSucceeded(ev -> {
            BigDecimal allocated = checkTask.getValue();
            if (allocated != null) {
                String errorMsg = String.format("Cannot cancel Bill #%s:\n\n" +
                        "It has %s in allocated payments from the farmer ledger.\n\n" +
                        "Allocated payments must be reversed or unallocated in the Payments module before this bill can be cancelled.",
                        bill.getBillNo(), CurrencyFormatter.format(allocated));
                showAlert(Alert.AlertType.ERROR, "Cancellation Blocked", errorMsg);
                return;
            }

            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Cancel Finalized Bill");
            dialog.setHeaderText("Cancel Bill #" + bill.getBillNo());
            dialog.setContentText("Enter mandatory cancellation reason:\n(e.g., Auction cancelled, Produce rejected, Entry error)");

            Optional<String> result = dialog.showAndWait();
            if (result.isPresent()) {
                String reason = result.get().trim();
                if (reason.isBlank()) {
                    showAlert(Alert.AlertType.WARNING, "Reason Required", "Cancellation reason cannot be empty.");
                    return;
                }
                Task<Void> cancelTask = new Task<>() {
                    @Override
                    protected Void call() {
                        billingService.cancelBill(bill.getId(), reason);
                        return null;
                    }
                };
                cancelTask.setOnSucceeded(e2 -> {
                    showAlert(Alert.AlertType.INFORMATION, "Bill Cancelled", "Bill #" + bill.getBillNo() + " has been cancelled.");
                    loadBillsAsync();
                });
                cancelTask.setOnFailed(e2 -> {
                    LOGGER.log(Level.SEVERE, "Failed cancelling bill", cancelTask.getException());
                    showAlert(Alert.AlertType.ERROR, "Cancellation Error",
                            com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(cancelTask.getException(), "cancelling bill"));
                });
                Thread ct = new Thread(cancelTask, "cancel-bill");
                ct.setDaemon(true);
                ct.start();
            }
        });
        checkTask.setOnFailed(ev -> showAlert(Alert.AlertType.ERROR, "Check Error",
                com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(checkTask.getException(), "checking bill payment allocations")));
        Thread t = new Thread(checkTask, "check-bill-allocations");
        t.setDaemon(true);
        t.start();
    }

    private void handleDeleteDraft(FarmerBill bill) {
        if (bill == null || bill.getId() == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Deletion");
        alert.setHeaderText("Delete Draft Bill #" + bill.getBillNo());
        alert.setContentText("Are you sure you want to permanently delete this draft bill? This action cannot be undone.");

        Optional<ButtonType> res = alert.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            Task<Void> delTask = new Task<>() {
                @Override
                protected Void call() {
                    billingService.deleteDraft(bill.getId());
                    return null;
                }
            };
            delTask.setOnSucceeded(e -> loadBillsAsync());
            delTask.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Deletion Error",
                    com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(delTask.getException(), "deleting draft bill")));
            Thread t = new Thread(delTask, "delete-draft-bill");
            t.setDaemon(true);
            t.start();
        }
    }

    private void handlePrintBill(FarmerBill bill) {
        if (bill == null || bill.getId() == null) return;
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Farmer Mandi Bill PDF");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Documents (*.pdf)", "*.pdf"));
        String safeBillNo = bill.getBillNo() != null ? bill.getBillNo().replaceAll("[^a-zA-Z0-9_-]", "_") : "Bill";
        fileChooser.setInitialFileName("MandiBill_" + safeBillNo + ".pdf");

        Window window = (tblBills != null && tblBills.getScene() != null) ? tblBills.getScene().getWindow() : null;
        File file = fileChooser.showSaveDialog(window);
        if (file == null) return;

        Task<File> pdfTask = new Task<>() {
            @Override
            protected File call() {
                FarmerBill fullBill = billingService.getBillById(bill.getId()).orElse(bill);
                PdfReportService.getInstance().exportFarmerBillPdf(fullBill, file);
                return file;
            }
        };
        pdfTask.setOnSucceeded(e -> {
            File out = pdfTask.getValue();
            showAlert(Alert.AlertType.INFORMATION, "PDF Generated",
                    "Farmer mandi bill PDF saved successfully to:\n" + out.getAbsolutePath());
            PdfReportService.getInstance().openPdf(out);
        });
        pdfTask.setOnFailed(e -> {
            LOGGER.log(Level.SEVERE, "Failed printing farmer bill", pdfTask.getException());
            showAlert(Alert.AlertType.ERROR, "Print Error",
                    com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(pdfTask.getException(), "generating farmer bill PDF"));
        });
        Thread t = new Thread(pdfTask, "bill-list-pdf");
        t.setDaemon(true);
        t.start();
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}

