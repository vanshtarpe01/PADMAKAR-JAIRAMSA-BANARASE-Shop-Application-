package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.*;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Sale creation and draft editing dialog.
 * Supports multi-item commodity entries, live rate calculations,
 * credit limit check warnings with explicit override authorization,
 * draft saving, and atomic finalization.
 */
public class CustomerSaleController {

    private static final Logger LOGGER = Logger.getLogger(CustomerSaleController.class.getName());

    // --- Header ---
    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;
    @FXML private Label lblStatusBadge;

    // --- Banners ---
    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;
    @FXML private VBox bannerWarning;
    @FXML private Label lblWarningMessage;

    // --- Invoice Header Controls ---
    @FXML private TextField txtInvoiceNo;
    @FXML private DatePicker dpSaleDate;
    @FXML private ComboBox<Customer> cmbCustomer;
    @FXML private DatePicker dpDueDate;
    @FXML private TextField txtNotes;

    // --- Customer Info Bar ---
    @FXML private HBox boxCustomerInfo;
    @FXML private Label lblCustomerName;
    @FXML private Label lblCustomerMobile;
    @FXML private Label lblCustomerCreditLimit;
    @FXML private Label lblCustomerOutstanding;
    @FXML private Label lblCustomerAdvance;

    // --- Produce Items Controls ---
    @FXML private HBox boxItemEntryBar;
    @FXML private ComboBox<Commodity> cmbItemCommodity;
    @FXML private TextField txtItemQuantity;
    @FXML private TextField txtItemRate;
    @FXML private Label lblItemLineTotalPreview;
    @FXML private Button btnAddItem;

    @FXML private TableView<CustomerSaleItem> tblItems;
    @FXML private TableColumn<CustomerSaleItem, String> colItemCommodity;
    @FXML private TableColumn<CustomerSaleItem, String> colItemQuantity;
    @FXML private TableColumn<CustomerSaleItem, String> colItemRate;
    @FXML private TableColumn<CustomerSaleItem, String> colItemLineTotal;
    @FXML private TableColumn<CustomerSaleItem, Void> colItemAction;

    // --- Financial Summary ---
    @FXML private Label lblGrossTotal;
    @FXML private TextField txtDiscount;
    @FXML private Label lblNetTotal;

    // --- Action Buttons ---
    @FXML private Button btnCancel;
    @FXML private Button btnSaveDraft;
    @FXML private Button btnFinalize;

    // --- Services & Data ---
    private final CustomerSalesService salesService = CustomerSalesService.getInstance();
    private final CustomerSaleCalculationService calcService = CustomerSaleCalculationService.getInstance();
    private final CustomerService customerService = CustomerService.getInstance();

    private final ObservableList<CustomerSaleItem> itemsList = FXCollections.observableArrayList();
    private CustomerSale existingSale;
    private Consumer<CustomerSale> onSaveSuccess;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerSaleController...");

        setupCustomerDropdown();
        setupCommodityDropdown();
        setupItemsTable();
        setupLiveCalculators();

        dpSaleDate.setValue(LocalDate.now());
        recalculateTotals();
    }

    public void setOnSaveSuccess(Consumer<CustomerSale> callback) {
        this.onSaveSuccess = callback;
    }

    public void setSaleToEdit(CustomerSale sale) {
        this.existingSale = sale;
        if (sale != null) {
            lblDialogTitle.setText("Edit Customer Sale / विक्री पावती बदला");
            lblDialogSubtitle.setText("Invoice: " + sale.getInvoiceNo() + " (Draft Mode)");
            lblStatusBadge.setText(sale.getStatus());

            txtInvoiceNo.setText(sale.getInvoiceNo());
            dpSaleDate.setValue(sale.getSaleDate());
            dpDueDate.setValue(sale.getDueDate());
            txtNotes.setText(sale.getNotes());
            txtDiscount.setText(sale.getDiscountAmount() != null ? sale.getDiscountAmount().toPlainString() : "0.00");

            if (sale.getItems() != null) {
                itemsList.setAll(sale.getItems());
            }

            // Select customer
            for (Customer c : cmbCustomer.getItems()) {
                if (c.getId().equals(sale.getCustomerId())) {
                    cmbCustomer.setValue(c);
                    break;
                }
            }

            recalculateTotals();
        }
    }

    private void setupCustomerDropdown() {
        cmbCustomer.setConverter(new StringConverter<>() {
            @Override
            public String toString(Customer c) {
                if (c == null) return "";
                String bus = (c.getBusinessName() != null && !c.getBusinessName().isBlank()) ? " (" + c.getBusinessName() + ")" : "";
                return String.format("[%s] %s%s", c.getCustomerCode(), c.getName(), bus);
            }

            @Override
            public Customer fromString(String string) {
                return null;
            }
        });

        // Load active customers
        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() {
                return salesService.getAllActiveCustomers();
            }

            @Override
            protected void succeeded() {
                cmbCustomer.setItems(FXCollections.observableArrayList(getValue()));
                if (existingSale != null && existingSale.getCustomerId() != null) {
                    for (Customer c : cmbCustomer.getItems()) {
                        if (c.getId().equals(existingSale.getCustomerId())) {
                            cmbCustomer.setValue(c);
                            break;
                        }
                    }
                }
            }
        };
        new Thread(task).start();

        cmbCustomer.setOnAction(e -> {
            Customer selected = cmbCustomer.getValue();
            updateCustomerInfoBanner(selected);
            checkCreditWarning();
        });
    }

    private void updateCustomerInfoBanner(Customer customer) {
        if (customer == null) {
            lblCustomerName.setText("-");
            lblCustomerMobile.setText("-");
            lblCustomerCreditLimit.setText("-");
            lblCustomerOutstanding.setText("₹ 0.00");
            lblCustomerAdvance.setText("₹ 0.00");
            return;
        }

        lblCustomerName.setText(customer.getName());
        lblCustomerMobile.setText(customer.getFormattedMobile());

        // Fetch live financial summary
        Task<CustomerFinancialSummary> summaryTask = new Task<>() {
            @Override
            protected CustomerFinancialSummary call() {
                return customerService.getFinancialSummary(customer.getId());
            }

            @Override
            protected void succeeded() {
                CustomerFinancialSummary summary = getValue();
                lblCustomerCreditLimit.setText(summary.getFormattedCreditLimit());
                lblCustomerOutstanding.setText(summary.getFormattedOutstandingBalance());
                lblCustomerAdvance.setText(summary.getFormattedCustomerAdvance());
                checkCreditWarning();
            }
        };
        new Thread(summaryTask).start();
    }

    private void setupCommodityDropdown() {
        cmbItemCommodity.setConverter(new StringConverter<>() {
            @Override
            public String toString(Commodity c) {
                if (c == null) return "";
                String marathi = (c.getLocalName() != null && !c.getLocalName().isBlank()) ? " (" + c.getLocalName() + ")" : "";
                return c.getName() + marathi;
            }

            @Override
            public Commodity fromString(String string) {
                return null;
            }
        });

        Task<List<Commodity>> task = new Task<>() {
            @Override
            protected List<Commodity> call() {
                return salesService.getAllActiveCommodities();
            }

            @Override
            protected void succeeded() {
                cmbItemCommodity.setItems(FXCollections.observableArrayList(getValue()));
            }
        };
        new Thread(task).start();
    }

    private void setupItemsTable() {
        colItemCommodity.setCellValueFactory(new PropertyValueFactory<>("commodityName"));

        colItemQuantity.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getFormattedQuantity()));

        colItemRate.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getFormattedRate()));

        colItemLineTotal.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getFormattedLineTotal()));

        colItemAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnRemove = new Button("✕");

            {
                btnRemove.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-border-color: #fca5a5; -fx-border-radius: 4px; -fx-cursor: hand;");
                btnRemove.setOnAction(e -> {
                    CustomerSaleItem item = getTableRow().getItem();
                    if (item != null) {
                        itemsList.remove(item);
                        recalculateTotals();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    HBox box = new HBox(btnRemove);
                    box.setAlignment(Pos.CENTER);
                    setGraphic(box);
                }
            }
        });

        tblItems.setItems(itemsList);
    }

    private void setupLiveCalculators() {
        // Preview line total as user types quantity or rate
        Runnable updateItemPreview = () -> {
            try {
                String qtyStr = txtItemQuantity.getText().trim();
                String rateStr = txtItemRate.getText().trim();
                if (!qtyStr.isEmpty() && !rateStr.isEmpty()) {
                    BigDecimal qty = new BigDecimal(qtyStr);
                    BigDecimal rate = new BigDecimal(rateStr);
                    BigDecimal line = calcService.calculateLineTotal(qty, rate);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(line));
                    return;
                }
            } catch (Exception ignored) {
            }
            lblItemLineTotalPreview.setText("₹ 0.00");
        };

        txtItemQuantity.textProperty().addListener((obs, oldV, newV) -> updateItemPreview.run());
        txtItemRate.textProperty().addListener((obs, oldV, newV) -> updateItemPreview.run());

        // Discount recalculator
        txtDiscount.textProperty().addListener((obs, oldV, newV) -> recalculateTotals());
    }

    @FXML
    private void handleAddItem() {
        hideBanners();

        Commodity commodity = cmbItemCommodity.getValue();
        if (commodity == null) {
            showError("Please select a commodity first.");
            return;
        }

        String qtyText = txtItemQuantity.getText() != null ? txtItemQuantity.getText().trim() : "";
        String rateText = txtItemRate.getText() != null ? txtItemRate.getText().trim() : "";

        if (qtyText.isEmpty()) {
            showError("Please enter weight in KG.");
            return;
        }
        if (rateText.isEmpty()) {
            showError("Please enter auction rate per 10 KG.");
            return;
        }

        BigDecimal qty;
        BigDecimal rate;
        try {
            qty = new BigDecimal(qtyText);
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                showError("Quantity in KG must be greater than zero.");
                return;
            }
        } catch (NumberFormatException e) {
            showError("Invalid quantity in KG. Please enter a valid number (e.g. 520.500).");
            return;
        }

        try {
            rate = new BigDecimal(rateText);
            if (rate.compareTo(BigDecimal.ZERO) < 0) {
                showError("Rate per 10 KG cannot be negative.");
                return;
            }
        } catch (NumberFormatException e) {
            showError("Invalid rate. Please enter a valid number (e.g. 480.00).");
            return;
        }

        // Zero rate confirmation
        if (rate.compareTo(BigDecimal.ZERO) == 0) {
            Alert confirmZero = new Alert(Alert.AlertType.CONFIRMATION);
            confirmZero.setTitle("Zero Rate Confirmation");
            confirmZero.setHeaderText("Auction Rate is ₹ 0.00");
            confirmZero.setContentText("You are adding produce with a rate of ₹ 0.00. Are you sure this lot has no monetary charge?");
            Optional<ButtonType> result = confirmZero.showAndWait();
            if (result.isEmpty() || result.get() != ButtonType.OK) {
                return;
            }
        }

        CustomerSaleItem item = new CustomerSaleItem(
                commodity.getId(),
                commodity.getName(),
                qty,
                rate
        );

        itemsList.add(item);

        // Reset input fields
        txtItemQuantity.clear();
        txtItemRate.clear();
        lblItemLineTotalPreview.setText("₹ 0.00");
        cmbItemCommodity.requestFocus();

        recalculateTotals();
    }

    private void recalculateTotals() {
        BigDecimal gross = calcService.calculateGrossTotal(itemsList);
        lblGrossTotal.setText(CurrencyFormatter.format(gross));

        BigDecimal discount = BigDecimal.ZERO;
        try {
            String discText = txtDiscount.getText() != null ? txtDiscount.getText().trim() : "0.00";
            if (!discText.isEmpty()) {
                discount = new BigDecimal(discText);
            }
        } catch (NumberFormatException ignored) {
        }

        BigDecimal net = calcService.calculateNetTotal(gross, discount);
        lblNetTotal.setText(CurrencyFormatter.format(net));

        checkCreditWarning();
    }

    private void checkCreditWarning() {
        Customer customer = cmbCustomer.getValue();
        if (customer == null || itemsList.isEmpty()) {
            bannerWarning.setVisible(false);
            bannerWarning.setManaged(false);
            return;
        }

        BigDecimal netTotal = getParsedNetTotal();
        CreditCheckResult result = salesService.checkCreditLimit(customer.getId(), netTotal);

        if (result.isExceeded()) {
            bannerWarning.setVisible(true);
            bannerWarning.setManaged(true);
            lblWarningMessage.setText(String.format(
                    "Credit Limit Warning: Projected outstanding ₹ %s exceeds buyer limit of ₹ %s by ₹ %s. Owner override required to finalize.",
                    result.getFormattedProjectedOutstanding(),
                    result.getFormattedCreditLimit(),
                    result.getFormattedExcessAmount()));
        } else {
            bannerWarning.setVisible(false);
            bannerWarning.setManaged(false);
        }
    }

    @FXML
    private void handleSaveDraft() {
        hideBanners();

        CustomerSale sale = buildSaleFromForm();
        if (sale == null) return;

        sale.setStatus("DRAFT");

        Task<CustomerSale> task = new Task<>() {
            @Override
            protected CustomerSale call() {
                if (existingSale != null && existingSale.getSaleId() != null) {
                    sale.setSaleId(existingSale.getSaleId());
                    sale.setInvoiceNo(existingSale.getInvoiceNo());
                    return salesService.updateDraft(sale);
                } else {
                    return salesService.createDraft(sale);
                }
            }

            @Override
            protected void succeeded() {
                CustomerSale saved = getValue();
                if (onSaveSuccess != null) onSaveSuccess.accept(saved);
                closeDialog();
            }

            @Override
            protected void failed() {
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed saving draft sale", ex);
                showError("Save Draft Error: " + ex.getMessage());
            }
        };

        new Thread(task).start();
    }

    @FXML
    private void handleFinalize() {
        hideBanners();

        CustomerSale sale = buildSaleFromForm();
        if (sale == null) return;

        Customer customer = cmbCustomer.getValue();
        CreditCheckResult creditCheck = salesService.checkCreditLimit(customer.getId(), sale.getNetTotal());

        boolean overrideLimit = false;
        String overrideReason = null;

        if (creditCheck.isExceeded()) {
            // Explicit Credit Limit Override Dialog
            TextInputDialog overrideDialog = new TextInputDialog();
            overrideDialog.setTitle("Credit Limit Exceeded - Owner Authorization");
            overrideDialog.setHeaderText(String.format(
                    "Customer '%s' has exceeded their approved credit limit!\nLimit: ₹ %s | Projected Outstanding: ₹ %s\nExcess: ₹ %s",
                    customer.getName(),
                    creditCheck.getFormattedCreditLimit(),
                    creditCheck.getFormattedProjectedOutstanding(),
                    creditCheck.getFormattedExcessAmount()));
            overrideDialog.setContentText("Enter authorized override reason (required):");

            Optional<String> reasonResult = overrideDialog.showAndWait();
            if (reasonResult.isEmpty() || reasonResult.get().trim().isBlank()) {
                showError("Finalization cancelled: Credit limit exceeded and no valid override reason provided.");
                return;
            }

            overrideLimit = true;
            overrideReason = reasonResult.get().trim();
        }

        final boolean finalOverrideLimit = overrideLimit;
        final String finalOverrideReason = overrideReason;

        Task<CustomerSale> task = new Task<>() {
            @Override
            protected CustomerSale call() {
                if (existingSale != null && existingSale.getSaleId() != null) {
                    sale.setSaleId(existingSale.getSaleId());
                    sale.setInvoiceNo(existingSale.getInvoiceNo());
                    return salesService.finalizeSale(existingSale.getSaleId(), finalOverrideLimit, finalOverrideReason);
                } else {
                    return salesService.createAndFinalize(sale, finalOverrideLimit, finalOverrideReason);
                }
            }

            @Override
            protected void succeeded() {
                CustomerSale finalized = getValue();
                if (onSaveSuccess != null) onSaveSuccess.accept(finalized);
                closeDialog();
            }

            @Override
            protected void failed() {
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed finalizing sale", ex);
                showError("Finalize Sale Error: " + ex.getMessage());
            }
        };

        new Thread(task).start();
    }

    @FXML
    private void handleCancel() {
        closeDialog();
    }

    private CustomerSale buildSaleFromForm() {
        Customer customer = cmbCustomer.getValue();
        if (customer == null) {
            showError("Customer / Buyer selection is mandatory.");
            return null;
        }

        LocalDate saleDate = dpSaleDate.getValue();
        if (saleDate == null) {
            showError("Sale date is mandatory.");
            return null;
        }

        if (itemsList.isEmpty()) {
            showError("At least one commodity sale item is required.");
            return null;
        }

        BigDecimal gross = calcService.calculateGrossTotal(itemsList);
        BigDecimal discount = BigDecimal.ZERO;
        String discText = txtDiscount.getText() != null ? txtDiscount.getText().trim() : "0.00";
        if (!discText.isEmpty()) {
            try {
                discount = new BigDecimal(discText);
                if (discount.compareTo(BigDecimal.ZERO) < 0) {
                    showError("Discount cannot be negative.");
                    return null;
                }
                if (discount.compareTo(gross) > 0) {
                    showError("Discount amount (₹ " + discount + ") cannot exceed gross total (₹ " + gross + ").");
                    return null;
                }
            } catch (NumberFormatException e) {
                showError("Invalid discount amount. Please enter a valid number (e.g. 0.00).");
                return null;
            }
        }

        BigDecimal net = calcService.calculateNetTotal(gross, discount);

        CustomerSale sale = new CustomerSale();
        sale.setCustomerId(customer.getId());
        sale.setCustomerName(customer.getName());
        sale.setSaleDate(saleDate);
        sale.setDueDate(dpDueDate.getValue());
        sale.setGrossTotal(gross);
        sale.setDiscountAmount(discount);
        sale.setNetTotal(net);
        sale.setNotes(txtNotes.getText() != null ? txtNotes.getText().trim() : null);
        sale.setItems(new ArrayList<>(itemsList));

        return sale;
    }

    private BigDecimal getParsedNetTotal() {
        BigDecimal gross = calcService.calculateGrossTotal(itemsList);
        BigDecimal discount = BigDecimal.ZERO;
        try {
            String disc = txtDiscount.getText() != null ? txtDiscount.getText().trim() : "0.00";
            if (!disc.isEmpty()) discount = new BigDecimal(disc);
        } catch (Exception ignored) {
        }
        return calcService.calculateNetTotal(gross, discount);
    }

    private void showError(String message) {
        bannerError.setVisible(true);
        bannerError.setManaged(true);
        lblErrorMessage.setText(message);
    }

    private void hideBanners() {
        bannerError.setVisible(false);
        bannerError.setManaged(false);
    }

    private void closeDialog() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }
}

