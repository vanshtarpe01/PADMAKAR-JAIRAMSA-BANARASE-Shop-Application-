package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.CustomerPaymentService;
import com.bajimandi.pjb.service.CustomerService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.ErrorMessageHelper;
import com.bajimandi.pjb.util.SearchableComboBoxSupport;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the internal Customer Payment entry dialog.
 * Enables recording payments received from customers with manual invoice allocation,
 * customer financial metrics display, advance tracking, and zero receipt printing.
 */
public class CustomerPaymentController {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentController.class.getName());

    // --- Header & Banner ---
    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;
    @FXML private Label lblPaymentNumber;
    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;

    // --- Customer Info Controls ---
    @FXML private ComboBox<Customer> cmbCustomer;
    @FXML private Label lblCustomerContactInfo;
    @FXML private Label lblCustomerTotalSales;
    @FXML private Label lblCustomerTotalPaid;
    @FXML private Label lblCustomerOutstanding;
    @FXML private Label lblCustomerAdvance;

    // --- Payment Details Controls ---
    @FXML private DatePicker dpPaymentDate;
    @FXML private TextField txtPaymentAmount;
    @FXML private ComboBox<String> cmbPaymentMode;
    @FXML private TextField txtReferenceNumber;
    @FXML private TextField txtNotes;

    // --- Invoice Allocation Controls ---
    @FXML private Button btnClearAllocations;
    @FXML private TableView<EligibleSaleInvoiceItem> tblEligibleInvoices;
    @FXML private TableColumn<EligibleSaleInvoiceItem, String> colInvoiceNo;
    @FXML private TableColumn<EligibleSaleInvoiceItem, String> colInvoiceDate;
    @FXML private TableColumn<EligibleSaleInvoiceItem, String> colNetTotal;
    @FXML private TableColumn<EligibleSaleInvoiceItem, String> colPreviouslyPaid;
    @FXML private TableColumn<EligibleSaleInvoiceItem, String> colPendingAmount;
    @FXML private TableColumn<EligibleSaleInvoiceItem, Void> colAmountToAllocate;
    @FXML private Label lblInvoicesTablePlaceholder;

    // --- Live Financial Summary ---
    @FXML private Label lblTotalPaymentAmount;
    @FXML private Label lblTotalAllocatedAmount;
    @FXML private Label lblAllocationsCount;
    @FXML private Label lblUnallocatedAdvance;

    // --- Footer Controls ---
    @FXML private Button btnCancel;
    @FXML private Button btnSavePayment;

    // --- Services ---
    private final CustomerPaymentService paymentService = new CustomerPaymentService();
    private final CustomerService customerService = new CustomerService();

    // --- State ---
    private final ObservableList<Customer> activeCustomers = FXCollections.observableArrayList();
    private final ObservableList<EligibleSaleInvoiceItem> eligibleInvoices = FXCollections.observableArrayList();
    private final java.util.concurrent.atomic.AtomicLong customerLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private Customer pendingPreselectedCustomer;
    private Consumer<CustomerPayment> onSaveSuccess;

    public void setOnSaveSuccess(Consumer<CustomerPayment> onSaveSuccess) {
        this.onSaveSuccess = onSaveSuccess;
    }

    public void preselectCustomer(Customer customer) {
        if (customer == null) return;
        this.pendingPreselectedCustomer = customer;
        Customer match = activeCustomers.stream()
                .filter(c -> c.getId() != null && c.getId().equals(customer.getId()))
                .findFirst().orElse(null);
        if (match == null) {
            activeCustomers.add(customer);
            match = customer;
        }
        cmbCustomer.setValue(match);
    }

    public void preselectCustomerById(Long customerId) {
        if (customerId == null) return;
        Customer existing = activeCustomers.stream()
                .filter(c -> customerId.equals(c.getId()))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            preselectCustomer(existing);
            return;
        }
        customerService.getCustomerById(customerId).ifPresent(this::preselectCustomer);
    }

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerPaymentController...");

        setupCustomerDropdown();
        setupPaymentDetailsControls();
        setupInvoicesTable();
        loadActiveCustomersAsync();
    }

    private void setupCustomerDropdown() {
        SearchableComboBoxSupport.install(
                cmbCustomer,
                activeCustomers,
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

        cmbCustomer.valueProperty().addListener((obs, oldC, newC) -> {
            hideError();
            if (newC != null) {
                String village = newC.getVillage() != null ? newC.getVillage() : "N/A";
                String mobile = (newC.getMobile() != null && !newC.getMobile().isBlank()) ? newC.getMobile() : "No Mobile";
                String firm = (newC.getBusinessName() != null && !newC.getBusinessName().isBlank()) ? " | Firm: " + newC.getBusinessName() : "";
                lblCustomerContactInfo.setText(String.format("Village: %s | Mobile: %s%s", village, mobile, firm));

                loadCustomerFinancialsAndInvoicesAsync(newC.getId());
            } else {
                lblCustomerContactInfo.setText("No customer selected");
                lblCustomerTotalSales.setText("₹ 0.00");
                lblCustomerTotalPaid.setText("₹ 0.00");
                lblCustomerOutstanding.setText("₹ 0.00");
                lblCustomerAdvance.setText("₹ 0.00");
                eligibleInvoices.clear();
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
        txtPaymentAmount.setOnAction(e -> cmbPaymentMode.requestFocus());
    }

    private void setupInvoicesTable() {
        colInvoiceNo.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getInvoiceNo()));

        colInvoiceDate.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedSaleDate()));

        colNetTotal.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedNetTotal()));

        colPreviouslyPaid.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedPreviouslyPaid()));

        colPendingAmount.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedPendingAmount()));

        // Custom Cell with editable TextField and "Full" shortcut button
        colAmountToAllocate.setCellFactory(col -> new TableCell<>() {
            private final TextField txtAlloc = new TextField();
            private final Button btnFull = new Button("Full");
            private final HBox cellBox = new HBox(6.0, txtAlloc, btnFull);
            private boolean isUpdatingCell = false;

            {
                cellBox.setAlignment(Pos.CENTER);
                txtAlloc.setPrefWidth(100.0);
                txtAlloc.setStyle("-fx-font-size: 12px; -fx-alignment: CENTER_RIGHT; -fx-pref-height: 28px;");

                btnFull.setStyle("-fx-font-size: 10px; -fx-padding: 3px 6px; -fx-background-color: #f1f5f9; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnFull.setTooltip(new Tooltip("Allocate full remaining invoice balance"));

                txtAlloc.textProperty().addListener((obs, oldVal, newVal) -> {
                    if (isUpdatingCell) return;
                    TableRow<EligibleSaleInvoiceItem> row = getTableRow();
                    EligibleSaleInvoiceItem item = (row != null) ? row.getItem() : null;
                    if (item != null) {
                        String clean = (newVal == null) ? "" : newVal.replace(",", "").trim();
                        if (clean.isBlank()) {
                            item.setAmountToAllocate(BigDecimal.ZERO);
                            txtAlloc.setStyle("-fx-font-size: 12px; -fx-alignment: CENTER_RIGHT; -fx-pref-height: 28px;");
                        } else {
                            try {
                                BigDecimal parsed = new BigDecimal(clean);
                                if (parsed.compareTo(BigDecimal.ZERO) < 0) {
                                    parsed = BigDecimal.ZERO;
                                }
                                item.setAmountToAllocate(parsed);
                                txtAlloc.setStyle("-fx-font-size: 12px; -fx-alignment: CENTER_RIGHT; -fx-pref-height: 28px;");
                            } catch (NumberFormatException ignored) {
                                item.setAmountToAllocate(BigDecimal.ZERO);
                                txtAlloc.setStyle("-fx-font-size: 12px; -fx-alignment: CENTER_RIGHT; -fx-pref-height: 28px; -fx-border-color: #ef4444;");
                            }
                        }
                        updateLiveSummary();
                    }
                });

                btnFull.setOnAction(evt -> {
                    TableRow<EligibleSaleInvoiceItem> row = getTableRow();
                    EligibleSaleInvoiceItem item = (row != null) ? row.getItem() : null;
                    if (item != null) {
                        BigDecimal pending = item.getPendingAmount();
                        txtAlloc.setText(pending.toPlainString());
                    }
                });
            }

            @Override
            protected void updateItem(Void unused, boolean empty) {
                super.updateItem(unused, empty);
                TableRow<EligibleSaleInvoiceItem> row = getTableRow();
                EligibleSaleInvoiceItem item = (row != null) ? row.getItem() : null;
                if (empty || item == null) {
                    setGraphic(null);
                } else {
                    isUpdatingCell = true;
                    try {
                        BigDecimal currentAlloc = item.getAmountToAllocate();
                        if (currentAlloc != null && currentAlloc.compareTo(BigDecimal.ZERO) > 0) {
                            txtAlloc.setText(currentAlloc.toPlainString());
                        } else {
                            txtAlloc.setText("");
                        }
                        txtAlloc.setStyle("-fx-font-size: 12px; -fx-alignment: CENTER_RIGHT; -fx-pref-height: 28px;");
                    } finally {
                        isUpdatingCell = false;
                    }
                    setGraphic(cellBox);
                }
            }
        });

        tblEligibleInvoices.setItems(eligibleInvoices);
    }

    private void loadActiveCustomersAsync() {
        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() {
                return customerService.getActiveCustomers();
            }
        };

        task.setOnSucceeded(evt -> {
            List<Customer> loaded = new ArrayList<>(task.getValue() != null ? task.getValue() : List.of());
            if (pendingPreselectedCustomer != null && pendingPreselectedCustomer.getId() != null) {
                boolean found = loaded.stream().anyMatch(c -> pendingPreselectedCustomer.getId().equals(c.getId()));
                if (!found) {
                    loaded.add(pendingPreselectedCustomer);
                }
            }
            activeCustomers.setAll(loaded);
            if (pendingPreselectedCustomer != null && pendingPreselectedCustomer.getId() != null) {
                activeCustomers.stream()
                        .filter(c -> pendingPreselectedCustomer.getId().equals(c.getId()))
                        .findFirst()
                        .ifPresent(cmbCustomer::setValue);
            }
            LOGGER.info("Loaded " + activeCustomers.size() + " active customers for payment entry.");
        });

        task.setOnFailed(evt -> {
            LOGGER.log(Level.SEVERE, "Failed loading active customers: ", task.getException());
            showError(ErrorMessageHelper.toFriendlyMessage(task.getException(), "loading customer list"));
        });

        Thread t = new Thread(task, "cust-payment-customers");
        t.setDaemon(true);
        t.start();
    }

    private void loadCustomerFinancialsAndInvoicesAsync(Long customerId) {
        if (customerId == null) return;
        final long seq = customerLoadSeq.incrementAndGet();

        Task<CustomerDataPackage> task = new Task<>() {
            @Override
            protected CustomerDataPackage call() {
                CustomerFinancialSummary summary = paymentService.getCustomerFinancialSummary(customerId);
                List<EligibleSaleInvoiceItem> invoices = paymentService.getEligibleInvoicesForCustomer(customerId);
                return new CustomerDataPackage(summary, invoices);
            }
        };

        task.setOnSucceeded(evt -> {
            Customer selected = cmbCustomer.getValue();
            if (customerLoadSeq.get() != seq || selected == null || !customerId.equals(selected.getId())) {
                return;
            }
            CustomerDataPackage pkg = task.getValue();
            if (pkg.summary != null) {
                lblCustomerTotalSales.setText(CurrencyFormatter.formatRupees(pkg.summary.getTotalSales()));
                lblCustomerTotalPaid.setText(CurrencyFormatter.formatRupees(pkg.summary.getTotalReceipts()));
                lblCustomerOutstanding.setText(CurrencyFormatter.formatRupees(pkg.summary.getOutstandingBalance()));
                lblCustomerAdvance.setText(CurrencyFormatter.formatRupees(pkg.summary.getAdvanceBalance()));
            }

            eligibleInvoices.setAll(pkg.invoices != null ? pkg.invoices : List.of());

            if (eligibleInvoices.isEmpty()) {
                lblInvoicesTablePlaceholder.setText("Customer has no unpaid finalized invoices. Any entered amount will be recorded as 100% Customer Advance.");
            } else {
                lblInvoicesTablePlaceholder.setText("Select invoices above to allocate this payment.");
            }

            updateLiveSummary();
        });

        task.setOnFailed(evt -> {
            if (customerLoadSeq.get() == seq) {
                LOGGER.log(Level.WARNING, "Error loading customer financials: ", task.getException());
                showError(ErrorMessageHelper.toFriendlyMessage(task.getException(), "loading customer invoices"));
            }
        });

        Thread t = new Thread(task, "cust-payment-invoices");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleClearAllocations() {
        for (EligibleSaleInvoiceItem item : eligibleInvoices) {
            item.setAmountToAllocate(BigDecimal.ZERO);
        }
        tblEligibleInvoices.refresh();
        updateLiveSummary();
    }

    private void updateLiveSummary() {
        BigDecimal paymentAmount = parseBigDecimalOrZero(txtPaymentAmount.getText());
        lblTotalPaymentAmount.setText(CurrencyFormatter.formatRupees(paymentAmount));

        BigDecimal totalAllocated = BigDecimal.ZERO;
        int count = 0;

        for (EligibleSaleInvoiceItem item : eligibleInvoices) {
            if (item.getAmountToAllocate() != null && item.getAmountToAllocate().compareTo(BigDecimal.ZERO) > 0) {
                totalAllocated = totalAllocated.add(item.getAmountToAllocate());
                count++;
            }
        }

        lblTotalAllocatedAmount.setText(CurrencyFormatter.formatRupees(totalAllocated));
        lblAllocationsCount.setText(count + (count == 1 ? " Invoice receiving payment" : " Invoices receiving payment"));

        BigDecimal advance = paymentAmount.subtract(totalAllocated);
        if (advance.compareTo(BigDecimal.ZERO) < 0) {
            lblUnallocatedAdvance.setText("- " + CurrencyFormatter.formatRupees(advance.abs()));
            lblUnallocatedAdvance.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
        } else {
            lblUnallocatedAdvance.setText(CurrencyFormatter.formatRupees(advance));
            lblUnallocatedAdvance.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #1d4ed8;");
        }
    }

    @FXML
    private void handleSavePayment() {
        hideError();

        Customer selectedCustomer = cmbCustomer.getValue();
        if (selectedCustomer == null) {
            showError("Please select a registered customer.");
            cmbCustomer.requestFocus();
            return;
        }

        BigDecimal paymentAmount = parseBigDecimalOrZero(txtPaymentAmount.getText());
        if (paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            showError("Payment amount must be greater than zero.");
            txtPaymentAmount.requestFocus();
            return;
        }

        LocalDate paymentDate = dpPaymentDate.getValue();
        if (paymentDate == null) {
            showError("Payment date is mandatory.");
            dpPaymentDate.requestFocus();
            return;
        }

        String mode = cmbPaymentMode.getValue();
        if (mode == null || mode.isBlank()) {
            showError("Please select payment mode (CASH, UPI, or BANK).");
            cmbPaymentMode.requestFocus();
            return;
        }

        // Build allocations list & validate limits
        List<CustomerPaymentAllocation> allocations = new ArrayList<>();
        BigDecimal totalAllocated = BigDecimal.ZERO;

        for (EligibleSaleInvoiceItem item : eligibleInvoices) {
            BigDecimal alloc = item.getAmountToAllocate();
            if (alloc != null && alloc.compareTo(BigDecimal.ZERO) > 0) {
                if (alloc.compareTo(item.getPendingAmount()) > 0) {
                    showError(String.format("Allocation of ₹ %.2f exceeds pending balance of ₹ %.2f for Invoice #%s.",
                            alloc.doubleValue(), item.getPendingAmount().doubleValue(), item.getInvoiceNo()));
                    return;
                }
                allocations.add(new CustomerPaymentAllocation(null, item.getSaleId(), alloc));
                totalAllocated = totalAllocated.add(alloc);
            }
        }

        if (totalAllocated.compareTo(paymentAmount) > 0) {
            showError(String.format("Total allocations (₹ %.2f) cannot exceed payment amount (₹ %.2f).",
                    totalAllocated.doubleValue(), paymentAmount.doubleValue()));
            return;
        }

        // Guard against accidentally saving unallocated advance when unpaid finalized invoices exist
        if (allocations.isEmpty() && !eligibleInvoices.isEmpty()) {
            Alert noAllocWarn = new Alert(Alert.AlertType.WARNING);
            noAllocWarn.setTitle("No Invoices Selected");
            noAllocWarn.setHeaderText("Payment is NOT Allocated to Any Invoice");
            noAllocWarn.setContentText(String.format(
                    "You entered %s, but did not allocate any amount to %s's %d pending invoice(s).\n\n" +
                    "If you continue without allocating, the entire %s will be saved as Customer Advance and the invoices will remain UNPAID.\n\n" +
                    "Go back to allocate manually to specific invoices, or proceed to save as Advance only?",
                    CurrencyFormatter.format(paymentAmount), selectedCustomer.getName(), eligibleInvoices.size(),
                    CurrencyFormatter.format(paymentAmount)));
            ButtonType btnGoBack = new ButtonType("Go Back & Allocate", ButtonBar.ButtonData.CANCEL_CLOSE);
            ButtonType btnSaveAdv = new ButtonType("Save as Advance Only", ButtonBar.ButtonData.OK_DONE);
            noAllocWarn.getButtonTypes().setAll(btnGoBack, btnSaveAdv);
            if (noAllocWarn.showAndWait().orElse(btnGoBack) != btnSaveAdv) {
                return;
            }
        }

        // Confirmation dialog before recording payment
        BigDecimal unallocated = paymentAmount.subtract(totalAllocated);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Customer Payment");
        confirm.setHeaderText("Record Customer Payment (Internal)");
        confirm.setContentText(String.format(
                "Record payment from %s?\n\n" +
                "• Amount Received: %s\n" +
                "• Payment Mode: %s\n" +
                "• Allocated to Invoices: %s (%d invoices)\n" +
                "• Retained as Customer Advance: %s",
                selectedCustomer.getName(),
                CurrencyFormatter.format(paymentAmount),
                mode,
                CurrencyFormatter.format(totalAllocated),
                allocations.size(),
                CurrencyFormatter.format(unallocated)));
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        // Prepare payment entity
        CustomerPayment payment = new CustomerPayment(selectedCustomer.getId(), paymentDate, paymentAmount, mode);
        payment.setReferenceNumber(txtReferenceNumber.getText() != null ? txtReferenceNumber.getText().trim() : null);
        payment.setNotes(txtNotes.getText() != null ? txtNotes.getText().trim() : null);
        payment.setAllocations(allocations);

        // UI check: prevent double clicks
        btnSavePayment.setDisable(true);
        btnCancel.setDisable(true);

        Task<CustomerPayment> saveTask = new Task<>() {
            @Override
            protected CustomerPayment call() {
                return paymentService.recordPayment(payment);
            }
        };

        saveTask.setOnSucceeded(evt -> {
            CustomerPayment saved = saveTask.getValue();
            LOGGER.info("Customer payment successfully recorded: #" + saved.getPaymentNumber());

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Payment Recorded");
            alert.setHeaderText("Payment #" + saved.getPaymentNumber() + " Recorded Successfully");
            String detailMsg = String.format("Customer: %s\nAmount Received: ₹ %.2f\nTotal Allocated: ₹ %.2f\nCustomer Advance: ₹ %.2f\nMode: %s",
                    saved.getCustomerName(), saved.getAmount().doubleValue(),
                    saved.getTotalAllocated().doubleValue(), saved.getUnallocatedAdvance().doubleValue(),
                    saved.getPaymentMode());
            alert.setContentText(detailMsg);
            alert.showAndWait();

            if (onSaveSuccess != null) {
                onSaveSuccess.accept(saved);
            }
            closeDialog();
        });

        saveTask.setOnFailed(evt -> {
            btnSavePayment.setDisable(false);
            btnCancel.setDisable(false);
            Throwable ex = saveTask.getException();
            LOGGER.log(Level.SEVERE, "Failed saving customer payment: ", ex);
            showError(ErrorMessageHelper.toFriendlyMessage(ex, "recording the customer payment"));
        });

        new Thread(saveTask).start();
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

    private BigDecimal parseBigDecimalOrZero(String str) {
        if (str == null || str.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(str.replace(",", "").trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    private static class CustomerDataPackage {
        final CustomerFinancialSummary summary;
        final List<EligibleSaleInvoiceItem> invoices;

        CustomerDataPackage(CustomerFinancialSummary summary, List<EligibleSaleInvoiceItem> invoices) {
            this.summary = summary;
            this.invoices = invoices;
        }
    }
}

