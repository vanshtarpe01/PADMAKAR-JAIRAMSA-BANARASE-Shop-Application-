package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.FarmerPaymentService;
import com.bajimandi.pjb.service.FarmerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.validation.PaymentValidator;
import com.bajimandi.pjb.validation.ValidationResult;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmer Payment entry dialog.
 * Enables cash/UPI/bank payment recording, manual allocation against eligible finalized bills,
 * and advance payment tracking.
 */
public class FarmerPaymentFormDialogController {

    private static final Logger LOGGER = Logger.getLogger(FarmerPaymentFormDialogController.class.getName());

    // --- Header & Banner ---
    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;
    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;

    // --- Farmer Info Controls ---
    @FXML private ComboBox<Farmer> cmbFarmer;
    @FXML private Label lblFarmerContactInfo;
    @FXML private Label lblFarmerOutstanding;
    @FXML private Label lblFarmerAdvance;

    // --- Payment Details Controls ---
    @FXML private DatePicker dpPaymentDate;
    @FXML private TextField txtPaymentAmount;
    @FXML private ComboBox<String> cmbPaymentMode;
    @FXML private TextField txtReferenceNumber;
    @FXML private TextField txtNotes;

    // --- Bill Allocation Controls ---
    @FXML private Button btnQuickFIFO;
    @FXML private Button btnClearAllocations;
    @FXML private TableView<EligibleBillItem> tblEligibleBills;
    @FXML private TableColumn<EligibleBillItem, String> colBillNo;
    @FXML private TableColumn<EligibleBillItem, String> colBillDate;
    @FXML private TableColumn<EligibleBillItem, String> colNetPayable;
    @FXML private TableColumn<EligibleBillItem, String> colAlreadyAllocated;
    @FXML private TableColumn<EligibleBillItem, String> colRemainingOutstanding;
    @FXML private TableColumn<EligibleBillItem, Void> colAmountToAllocate;
    @FXML private Label lblBillsTablePlaceholder;

    // --- Live Financial Summary ---
    @FXML private Label lblTotalPaymentAmount;
    @FXML private Label lblTotalAllocatedAmount;
    @FXML private Label lblAllocationsCount;
    @FXML private Label lblUnallocatedAdvance;

    // --- Footer Controls ---
    @FXML private Button btnCancel;
    @FXML private Button btnSavePayment;

    // --- Services ---
    private final FarmerPaymentService paymentService = new FarmerPaymentService();
    private final FarmerService farmerService = new FarmerService();

    // --- State ---
    private final ObservableList<Farmer> activeFarmers = FXCollections.observableArrayList();
    private final ObservableList<EligibleBillItem> eligibleBills = FXCollections.observableArrayList();
    private Consumer<FarmerPayment> onSaveSuccess;

    public void preselectFarmer(Farmer farmer) {
        if (farmer == null) return;
        if (!activeFarmers.contains(farmer)) {
            activeFarmers.add(farmer);
        }
        cmbFarmer.setValue(farmer);
    }

    @FXML
    public void initialize() {
        LOGGER.info("Initializing FarmerPaymentFormDialogController...");

        setupFarmerDropdown();
        setupPaymentDetailsControls();
        setupBillsTable();
        loadActiveFarmersAsync();
    }

    private void setupFarmerDropdown() {
        cmbFarmer.setItems(activeFarmers);
        cmbFarmer.setConverter(new StringConverter<>() {
            @Override
            public String toString(Farmer f) {
                if (f == null) return "";
                String village = (f.getVillage() != null && !f.getVillage().isBlank()) ? " (" + f.getVillage() + ")" : "";
                return f.getName() + village + " [" + f.getFarmerCode() + "]";
            }

            @Override
            public Farmer fromString(String string) {
                return null;
            }
        });

        cmbFarmer.valueProperty().addListener((obs, oldF, newF) -> {
            hideError();
            if (newF != null) {
                String village = newF.getVillage() != null ? newF.getVillage() : "N/A";
                String mobile = (newF.getMobile() != null && !newF.getMobile().isBlank()) ? newF.getMobile() : "No Mobile";
                lblFarmerContactInfo.setText(String.format("Village: %s | Mobile: %s", village, mobile));

                loadFarmerFinancialsAndBillsAsync(newF.getId());
            } else {
                lblFarmerContactInfo.setText("No farmer selected");
                lblFarmerOutstanding.setText("₹ 0.00");
                lblFarmerAdvance.setText("₹ 0.00");
                eligibleBills.clear();
                updateLiveSummary();
            }
        });
    }

    private void setupPaymentDetailsControls() {
        dpPaymentDate.setValue(LocalDate.now());

        cmbPaymentMode.setItems(FXCollections.observableArrayList("CASH", "UPI", "BANK"));
        cmbPaymentMode.setValue("CASH");

        txtPaymentAmount.textProperty().addListener((obs, oldVal, newVal) -> {
            hideError();
            updateLiveSummary();
        });
    }

    private void setupBillsTable() {
        colBillNo.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getBillNo()));

        colBillDate.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedBillDate()));

        colNetPayable.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedNetPayable()));

        colAlreadyAllocated.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedAlreadyAllocated()));

        colRemainingOutstanding.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedRemainingOutstanding()));

        // Custom Cell with editable TextField and "Full" button
        colAmountToAllocate.setCellFactory(col -> new TableCell<>() {
            private final TextField txtAlloc = new TextField();
            private final Button btnFull = new Button("Full");
            private final HBox cellBox = new HBox(6.0, txtAlloc, btnFull);

            {
                cellBox.setAlignment(Pos.CENTER);
                txtAlloc.setPrefWidth(95.0);
                txtAlloc.setStyle("-fx-font-size: 12px; -fx-alignment: CENTER_RIGHT; -fx-pref-height: 28px;");

                btnFull.setStyle("-fx-font-size: 10px; -fx-padding: 3px 6px; -fx-background-color: #f1f5f9; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnFull.setTooltip(new Tooltip("Allocate remaining bill balance"));

                txtAlloc.textProperty().addListener((obs, oldVal, newVal) -> {
                    if (getIndex() < getTableView().getItems().size() && getIndex() >= 0) {
                        EligibleBillItem item = getTableView().getItems().get(getIndex());
                        if (newVal == null || newVal.isBlank()) {
                            item.setAmountToAllocate(BigDecimal.ZERO);
                        } else {
                            try {
                                BigDecimal parsed = new BigDecimal(newVal.trim());
                                if (parsed.compareTo(BigDecimal.ZERO) < 0) {
                                    parsed = BigDecimal.ZERO;
                                }
                                item.setAmountToAllocate(parsed);
                            } catch (NumberFormatException ignored) {
                                // Ignore typing formatting error
                            }
                        }
                        updateLiveSummary();
                    }
                });

                btnFull.setOnAction(e -> {
                    if (getIndex() < getTableView().getItems().size() && getIndex() >= 0) {
                        EligibleBillItem item = getTableView().getItems().get(getIndex());
                        txtAlloc.setText(item.getRemainingOutstanding().toString());
                    }
                });
            }

            @Override
            protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                } else {
                    EligibleBillItem item = getTableView().getItems().get(getIndex());
                    BigDecimal currentAlloc = item.getAmountToAllocate();
                    if (currentAlloc.compareTo(BigDecimal.ZERO) > 0) {
                        txtAlloc.setText(currentAlloc.toString());
                    } else {
                        txtAlloc.setText("");
                    }
                    setGraphic(cellBox);
                }
            }
        });

        tblEligibleBills.setItems(eligibleBills);
    }

    private void loadActiveFarmersAsync() {
        Task<List<Farmer>> task = new Task<>() {
            @Override
            protected List<Farmer> call() {
                return farmerService.getAllActiveFarmers();
            }

            @Override
            protected void succeeded() {
                activeFarmers.setAll(getValue());
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed loading active farmers: " + getException().getMessage(), getException());
            }
        };
        Thread t = new Thread(task, "payment-form-farmers");
        t.setDaemon(true);
        t.start();
    }

    private void loadFarmerFinancialsAndBillsAsync(Long farmerId) {
        Task<Void> task = new Task<>() {
            private FarmerFinancialSummary summary;
            private List<EligibleBillItem> bills;

            @Override
            protected Void call() {
                summary = paymentService.getFarmerFinancialSummary(farmerId);
                bills = paymentService.getEligibleBillsForFarmer(farmerId);
                return null;
            }

            @Override
            protected void succeeded() {
                if (summary != null) {
                    lblFarmerOutstanding.setText(summary.getFormattedOutstandingPayable());
                    lblFarmerAdvance.setText(summary.getFormattedUnallocatedAdvance());
                }
                eligibleBills.setAll(bills);
                updateLiveSummary();
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed loading bills for farmer " + farmerId, getException());
            }
        };
        Thread t = new Thread(task, "payment-form-bills");
        t.setDaemon(true);
        t.start();
    }

    public void setPreSelectedFarmer(Farmer farmer) {
        if (farmer != null) {
            for (Farmer f : activeFarmers) {
                if (f.getId().equals(farmer.getId())) {
                    cmbFarmer.setValue(f);
                    break;
                }
            }
        }
    }

    public void setOnSaveSuccess(Consumer<FarmerPayment> callback) {
        this.onSaveSuccess = callback;
    }

    // --- Quick Allocation Handlers ---

    @FXML
    private void handleQuickFIFO() {
        hideError();

        BigDecimal paymentAmount = parsePaymentAmount();
        if (paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            showError("Please enter a valid payment amount first to auto-allocate.");
            txtPaymentAmount.requestFocus();
            return;
        }

        BigDecimal remainingToAllocate = paymentAmount;

        for (EligibleBillItem item : eligibleBills) {
            if (remainingToAllocate.compareTo(BigDecimal.ZERO) <= 0) {
                item.setAmountToAllocate(BigDecimal.ZERO);
                continue;
            }

            BigDecimal billDue = item.getRemainingOutstanding();
            if (billDue.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal alloc = remainingToAllocate.min(billDue);
                item.setAmountToAllocate(alloc);
                remainingToAllocate = remainingToAllocate.subtract(alloc);
            } else {
                item.setAmountToAllocate(BigDecimal.ZERO);
            }
        }

        tblEligibleBills.refresh();
        updateLiveSummary();
    }

    @FXML
    private void handleClearAllocations() {
        for (EligibleBillItem item : eligibleBills) {
            item.setAmountToAllocate(BigDecimal.ZERO);
        }
        tblEligibleBills.refresh();
        updateLiveSummary();
    }

    // --- Live Financial Summary Calculation ---

    private void updateLiveSummary() {
        BigDecimal paymentAmount = parsePaymentAmount();
        lblTotalPaymentAmount.setText(CurrencyFormatter.format(paymentAmount));

        BigDecimal totalAllocated = BigDecimal.ZERO;
        int allocCount = 0;

        for (EligibleBillItem item : eligibleBills) {
            BigDecimal alloc = item.getAmountToAllocate();
            if (alloc != null && alloc.compareTo(BigDecimal.ZERO) > 0) {
                totalAllocated = totalAllocated.add(alloc);
                allocCount++;
            }
        }

        lblTotalAllocatedAmount.setText(CurrencyFormatter.format(totalAllocated));
        lblAllocationsCount.setText(allocCount + " Bills receiving payment");

        BigDecimal advance = paymentAmount.subtract(totalAllocated);

        if (advance.compareTo(BigDecimal.ZERO) < 0) {
            // Over-allocated
            lblUnallocatedAdvance.setText("- " + CurrencyFormatter.format(advance.negate()));
            lblUnallocatedAdvance.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
            showError("Total allocations (₹ " + totalAllocated + ") exceed payment amount (₹ " + paymentAmount + ")!");
        } else {
            lblUnallocatedAdvance.setText(CurrencyFormatter.format(advance));
            lblUnallocatedAdvance.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #1d4ed8;");
            hideError();
        }
    }

    private BigDecimal parsePaymentAmount() {
        String str = txtPaymentAmount.getText() != null ? txtPaymentAmount.getText().trim() : "";
        if (!str.isBlank()) {
            try {
                BigDecimal val = new BigDecimal(str);
                return val.compareTo(BigDecimal.ZERO) > 0 ? val.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            } catch (NumberFormatException ignored) {}
        }
        return BigDecimal.ZERO;
    }

    // --- Save Payment Action ---

    @FXML
    private void handleSavePayment() {
        hideError();

        Farmer farmer = cmbFarmer.getValue();
        if (farmer == null) {
            showError("Please select a registered farmer.");
            cmbFarmer.requestFocus();
            return;
        }

        LocalDate date = dpPaymentDate.getValue();
        if (date == null) {
            showError("Please select a payment date.");
            dpPaymentDate.requestFocus();
            return;
        }

        BigDecimal amount = parsePaymentAmount();
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            showError("Payment amount must be greater than zero.");
            txtPaymentAmount.requestFocus();
            return;
        }

        String mode = cmbPaymentMode.getValue();
        String refNo = txtReferenceNumber.getText() != null ? txtReferenceNumber.getText().trim() : "";
        String notes = txtNotes.getText() != null ? txtNotes.getText().trim() : "";

        // Collect Allocations
        List<PaymentAllocation> allocations = new ArrayList<>();
        BigDecimal totalAllocated = BigDecimal.ZERO;

        for (EligibleBillItem item : eligibleBills) {
            BigDecimal alloc = item.getAmountToAllocate();
            if (alloc != null && alloc.compareTo(BigDecimal.ZERO) > 0) {
                if (alloc.compareTo(item.getRemainingOutstanding()) > 0) {
                    showError(String.format("Allocation for Bill #%s (₹ %.2f) exceeds remaining due (₹ %.2f).",
                            item.getBillNo(), alloc.doubleValue(), item.getRemainingOutstanding().doubleValue()));
                    return;
                }
                PaymentAllocation pa = new PaymentAllocation(item.getBillId(), alloc);
                pa.setBillNo(item.getBillNo());
                allocations.add(pa);
                totalAllocated = totalAllocated.add(alloc);
            }
        }

        if (totalAllocated.compareTo(amount) > 0) {
            showError(String.format("Total allocations (₹ %.2f) cannot exceed payment amount (₹ %.2f).",
                    totalAllocated.doubleValue(), amount.doubleValue()));
            return;
        }

        FarmerPayment payment = new FarmerPayment(farmer.getId(), date, amount, mode);
        payment.setReferenceNumber(refNo.isBlank() ? null : refNo);
        payment.setNotes(notes.isBlank() ? null : notes);
        payment.setAllocations(allocations);

        // Validate strictly
        ValidationResult valResult = PaymentValidator.validatePayment(payment);
        if (!valResult.isValid()) {
            showError(valResult.getAllErrorsJoined());
            return;
        }

        // Confirmation Dialog
        BigDecimal advance = payment.getUnallocatedAdvance();
        String confirmMsg = String.format(
                "Confirm recording payment for farmer %s?\n\n" +
                "• Payment Amount: %s\n" +
                "• Payment Mode: %s\n" +
                "• Allocated to Bills: %s (%d bills)\n" +
                "• Retained as Advance: %s\n\n" +
                "⚠️ This will record the payment and update the farmer's outstanding ledger balances.",
                farmer.getName(), CurrencyFormatter.format(amount), mode,
                CurrencyFormatter.format(totalAllocated), allocations.size(),
                CurrencyFormatter.format(advance)
        );

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Payment");
        alert.setHeaderText("Record Farmer Payment");
        alert.setContentText(confirmMsg);

        if (alert.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        // Prevent double submission
        btnSavePayment.setDisable(true);

        Task<FarmerPayment> saveTask = new Task<>() {
            @Override
            protected FarmerPayment call() {
                return paymentService.recordPayment(payment);
            }

            @Override
            protected void succeeded() {
                btnSavePayment.setDisable(false);
                FarmerPayment saved = getValue();
                LOGGER.info("Payment saved successfully: " + saved.getPaymentNumber());

                Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
                successAlert.setTitle("Payment Recorded");
                successAlert.setHeaderText("Payment Recorded Successfully");
                successAlert.setContentText(String.format("Payment %s for %s has been recorded.\n\n" +
                                "Allocated: %s\nUnallocated Advance: %s\n\nFarmer ledger has been updated.",
                        saved.getPaymentNumber(), saved.getFormattedAmount(),
                        saved.getFormattedAllocatedAmount(), saved.getFormattedUnallocatedAdvance()));
                successAlert.showAndWait();

                if (onSaveSuccess != null) {
                    onSaveSuccess.accept(saved);
                }
                closeDialog();
            }

            @Override
            protected void failed() {
                btnSavePayment.setDisable(false);
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed saving farmer payment: " + ex.getMessage(), ex);
                showError("Unable to record payment: " + ex.getMessage());
            }
        };

        Thread t = new Thread(saveTask, "save-farmer-payment");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleCancel() {
        closeDialog();
    }

    private void closeDialog() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }

    private void showError(String msg) {
        lblErrorMessage.setText(msg);
        bannerError.setVisible(true);
        bannerError.setManaged(true);
    }

    private void hideError() {
        bannerError.setVisible(false);
        bannerError.setManaged(false);
    }
}
