package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.*;
import com.bajimandi.pjb.util.BilingualNameFormatter;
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
import javafx.util.StringConverter;

import java.math.BigDecimal;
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
    @FXML private VBox boxItemEntryBar;
    @FXML private ComboBox<Commodity> cmbItemCommodity;
    @FXML private ComboBox<CommodityCategory> cmbItemCategory;
    @FXML private ComboBox<RateUnit> cmbRateUnit;
    @FXML private Label lblItemBagsLabel;
    @FXML private Label lblItemWeightLabel;
    @FXML private Label lblItemRateLabel;
    @FXML private TextField txtItemBags;
    @FXML private TextField txtItemQuantity;
    @FXML private TextField txtItemRate;
    @FXML private Label lblItemLineTotalPreview;
    @FXML private Label lblItemFormulaHint;
    @FXML private Button btnAddItem;

    @FXML private TableView<CustomerSaleItem> tblItems;
    @FXML private TableColumn<CustomerSaleItem, String> colItemCommodity;
    @FXML private TableColumn<CustomerSaleItem, String> colItemCategory;
    @FXML private TableColumn<CustomerSaleItem, Integer> colItemBags;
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
    private final CommodityCategoryService categoryVarietyService = new CommodityCategoryService();

    private final ObservableList<CustomerSaleItem> itemsList = FXCollections.observableArrayList();
    private final ObservableList<Customer> activeCustomersList = FXCollections.observableArrayList();
    private final ObservableList<Commodity> activeCommoditiesList = FXCollections.observableArrayList();
    private CustomerSale existingSale;
    private Consumer<CustomerSale> onSaveSuccess;
    private CustomerFinancialSummary cachedCustomerSummary;
    private final java.util.concurrent.atomic.AtomicLong customerSummarySeq = new java.util.concurrent.atomic.AtomicLong(0);
    private final java.util.concurrent.atomic.AtomicLong saleCategorySeq = new java.util.concurrent.atomic.AtomicLong(0);

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerSaleController...");

        setupCustomerDropdown();
        setupCommodityDropdown();
        setupCategoryDropdown();
        setupRateUnitSelector();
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
            lblDialogTitle.setText("Edit Customer Sale");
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
            for (Customer c : activeCustomersList) {
                if (c.getId().equals(sale.getCustomerId())) {
                    cmbCustomer.setValue(c);
                    break;
                }
            }

            recalculateTotals();
        }
    }

    private void setupCustomerDropdown() {
        SearchableComboBoxSupport.install(
                cmbCustomer,
                activeCustomersList,
                c -> {
                    String bus = (c.getBusinessName() != null && !c.getBusinessName().isBlank()) ? " (" + c.getBusinessName() + ")" : "";
                    return String.format("[%s] %s%s", c.getCustomerCode(), c.getName(), bus);
                },
                c -> String.join(" ",
                        c.getName() != null ? c.getName() : "",
                        c.getBusinessName() != null ? c.getBusinessName() : "",
                        c.getCustomerCode() != null ? c.getCustomerCode() : "",
                        c.getMobile() != null ? c.getMobile() : "")
        );

        // Load active customers (and include historical customer if draft references an inactive one)
        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() {
                List<Customer> loaded = new ArrayList<>(salesService.getAllActiveCustomers());
                if (existingSale != null && existingSale.getCustomerId() != null) {
                    boolean found = loaded.stream().anyMatch(c -> c.getId().equals(existingSale.getCustomerId()));
                    if (!found) {
                        customerService.getCustomerById(existingSale.getCustomerId()).ifPresent(loaded::add);
                    }
                }
                return loaded;
            }

            @Override
            protected void succeeded() {
                List<Customer> loaded = getValue() != null ? getValue() : List.of();
                activeCustomersList.setAll(loaded);
                if (existingSale != null && existingSale.getCustomerId() != null) {
                    for (Customer c : activeCustomersList) {
                        if (c.getId().equals(existingSale.getCustomerId())) {
                            cmbCustomer.setValue(c);
                            break;
                        }
                    }
                }
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.WARNING, "Failed loading active customers", getException());
                showError(ErrorMessageHelper.toFriendlyMessage(getException(), "loading customer list"));
            }
        };
        Thread t = new Thread(task, "load-active-customers");
        t.setDaemon(true);
        t.start();

        cmbCustomer.valueProperty().addListener((obs, oldC, selected) -> {
            updateCustomerInfoBanner(selected);
        });
    }

    private void updateCustomerInfoBanner(Customer customer) {
        final long seq = customerSummarySeq.incrementAndGet();
        cachedCustomerSummary = null;
        if (customer == null) {
            lblCustomerName.setText("-");
            lblCustomerMobile.setText("-");
            lblCustomerCreditLimit.setText("-");
            lblCustomerOutstanding.setText("₹ 0.00");
            lblCustomerAdvance.setText("₹ 0.00");
            checkCreditWarning();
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
                Customer current = cmbCustomer.getValue();
                if (customerSummarySeq.get() != seq || current == null || !customer.getId().equals(current.getId())) {
                    return;
                }
                CustomerFinancialSummary summary = getValue();
                cachedCustomerSummary = summary;
                lblCustomerCreditLimit.setText(summary.getFormattedCreditLimit());
                lblCustomerOutstanding.setText(summary.getFormattedOutstandingBalance());
                lblCustomerAdvance.setText(summary.getFormattedCustomerAdvance());
                checkCreditWarning();
            }

            @Override
            protected void failed() {
                if (customerSummarySeq.get() == seq) {
                    LOGGER.log(Level.WARNING, "Failed loading financial summary for customer " + customer.getId(), getException());
                }
            }
        };
        Thread t = new Thread(summaryTask, "customer-summary-load");
        t.setDaemon(true);
        t.start();
    }

    private void setupCommodityDropdown() {
        SearchableComboBoxSupport.install(
                cmbItemCommodity,
                activeCommoditiesList,
                c -> BilingualNameFormatter.format(c.getName(), c.getMarathiName()) + " [" + c.getUnit() + "]",
                c -> String.join(" ",
                        c.getName() != null ? c.getName() : "",
                        c.getMarathiName() != null ? c.getMarathiName() : "",
                        c.getUnit() != null ? c.getUnit() : "")
        );

        cmbItemCommodity.valueProperty().addListener((obs, oldC, newC) -> {
            if (SearchableComboBoxSupport.isInternalUpdate(cmbItemCommodity)) {
                return;
            }
            Long oldId = oldC != null ? oldC.getId() : null;
            Long newId = newC != null ? newC.getId() : null;
            if (java.util.Objects.equals(oldId, newId)) {
                return;
            }
            final long seq = saleCategorySeq.incrementAndGet();
            cmbItemCategory.getItems().clear();
            cmbItemCategory.setValue(null);
            cmbItemCategory.setPromptText("Select Category (Optional)");
            cmbItemCategory.setDisable(false);
            if (newC != null && newC.getId() != null) {
                if (cmbRateUnit != null) {
                    String u = newC.getUnit() != null ? newC.getUnit().trim().toUpperCase() : "";
                    if ("CRATE".equals(u) || "NAG".equals(u)) {
                        cmbRateUnit.setValue(RateUnit.PER_BAG);
                    } else {
                        cmbRateUnit.setValue(RateUnit.PER_10_KG);
                    }
                }
                final Long requestedId = newC.getId();
                Task<List<CommodityCategory>> task = new Task<>() {
                    @Override
                    protected List<CommodityCategory> call() {
                        return categoryVarietyService.getActiveCategoriesByCommodity(requestedId);
                    }

                    @Override
                    protected void succeeded() {
                        Commodity current = cmbItemCommodity.getValue();
                        if (saleCategorySeq.get() != seq || current == null || !requestedId.equals(current.getId())) {
                            return;
                        }
                        List<CommodityCategory> cats = getValue() != null ? getValue() : List.of();
                        cmbItemCategory.getItems().setAll(cats);
                        if (cats.isEmpty()) {
                            cmbItemCategory.setPromptText("No categories configured");
                            cmbItemCategory.setDisable(true);
                        } else {
                            cmbItemCategory.setPromptText("Select Category (Optional)");
                            cmbItemCategory.setDisable(false);
                        }
                    }

                    @Override
                    protected void failed() {
                        if (saleCategorySeq.get() == seq) {
                            LOGGER.log(Level.WARNING, "Failed loading categories for sale commodity " + requestedId, getException());
                        }
                    }
                };
                Thread t = new Thread(task, "load-sale-categories");
                t.setDaemon(true);
                t.start();
            }
        });

        Task<List<Commodity>> task = new Task<>() {
            @Override
            protected List<Commodity> call() {
                return salesService.getAllActiveCommodities();
            }

            @Override
            protected void succeeded() {
                activeCommoditiesList.setAll(getValue());
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.WARNING, "Failed loading active commodities", getException());
            }
        };
        Thread t = new Thread(task, "load-sale-commodities");
        t.setDaemon(true);
        t.start();
    }

    private void setupCategoryDropdown() {
        cmbItemCategory.setConverter(new StringConverter<>() {
            @Override
            public String toString(CommodityCategory cat) {
                return cat == null ? "" : cat.getDisplayName();
            }

            @Override
            public CommodityCategory fromString(String string) {
                return null;
            }
        });
    }

    private void setupItemsTable() {
        colItemCommodity.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getCommodityDisplayName()));

        colItemCategory.setCellValueFactory(cellData -> {
            String catDisplay = cellData.getValue().getCategoryDisplayName();
            return new javafx.beans.property.SimpleStringProperty(catDisplay.isBlank() ? "-" : catDisplay);
        });

        if (colItemBags != null) {
            colItemBags.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("bagCount"));
        }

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

    private void setupRateUnitSelector() {
        if (cmbRateUnit == null) {
            return;
        }
        cmbRateUnit.setItems(FXCollections.observableArrayList(RateUnit.PER_10_KG, RateUnit.PER_BAG, RateUnit.PER_KG));
        cmbRateUnit.setValue(RateUnit.PER_10_KG);
        cmbRateUnit.valueProperty().addListener((obs, oldU, newU) -> updateRateUnitFieldLabels());
        updateRateUnitFieldLabels();
    }

    private void updateRateUnitFieldLabels() {
        RateUnit unit = (cmbRateUnit != null && cmbRateUnit.getValue() != null)
                ? cmbRateUnit.getValue() : RateUnit.PER_10_KG;
        switch (unit) {
            case PER_BAG -> {
                if (lblItemBagsLabel != null) lblItemBagsLabel.setText("Bags / Crates: *");
                if (lblItemWeightLabel != null) lblItemWeightLabel.setText("Weight (KG) (Opt.):");
                if (lblItemRateLabel != null) lblItemRateLabel.setText("Rate / Bag (₹): *");
                if (txtItemQuantity != null) txtItemQuantity.setPromptText("Optional KG");
                if (txtItemRate != null) txtItemRate.setPromptText("₹ / Bag");
            }
            case PER_KG -> {
                if (lblItemBagsLabel != null) lblItemBagsLabel.setText("Bags / Crates:");
                if (lblItemWeightLabel != null) lblItemWeightLabel.setText("Total Weight (KG): *");
                if (lblItemRateLabel != null) lblItemRateLabel.setText("Rate / 1 KG (₹): *");
                if (txtItemQuantity != null) txtItemQuantity.setPromptText("Total KG");
                if (txtItemRate != null) txtItemRate.setPromptText("₹ / 1 KG");
            }
            default -> {
                if (lblItemBagsLabel != null) lblItemBagsLabel.setText("Bags / Crates:");
                if (lblItemWeightLabel != null) lblItemWeightLabel.setText("Total Weight (KG): *");
                if (lblItemRateLabel != null) lblItemRateLabel.setText("Rate / 10 KG (₹): *");
                if (txtItemQuantity != null) txtItemQuantity.setPromptText("Total KG");
                if (txtItemRate != null) txtItemRate.setPromptText("₹ / 10 KG");
            }
        }
    }

    private void setupLiveCalculators() {
        if (txtItemBags != null) {
            txtItemBags.textProperty().addListener((obs, oldV, newV) -> updateItemEntryPreview());
            txtItemBags.setOnAction(e -> txtItemQuantity.requestFocus());
        }
        txtItemQuantity.textProperty().addListener((obs, oldV, newV) -> updateItemEntryPreview());
        txtItemRate.textProperty().addListener((obs, oldV, newV) -> updateItemEntryPreview());
        if (cmbRateUnit != null) {
            cmbRateUnit.valueProperty().addListener((obs, oldV, newV) -> updateItemEntryPreview());
        }

        // Discount recalculator
        txtDiscount.textProperty().addListener((obs, oldV, newV) -> recalculateTotals());

        // Keyboard Enter flow
        txtItemQuantity.setOnAction(e -> txtItemRate.requestFocus());
        txtItemRate.setOnAction(e -> handleAddItem());
    }

    private void updateItemEntryPreview() {
        RateUnit unit = (cmbRateUnit != null && cmbRateUnit.getValue() != null)
                ? cmbRateUnit.getValue() : RateUnit.PER_10_KG;
        try {
            String bagsStr = (txtItemBags != null && txtItemBags.getText() != null)
                    ? txtItemBags.getText().replace(",", "").trim() : "";
            String qtyStr = txtItemQuantity.getText() != null ? txtItemQuantity.getText().replace(",", "").trim() : "";
            String rateStr = txtItemRate.getText() != null ? txtItemRate.getText().replace(",", "").trim() : "";

            int bags = bagsStr.isEmpty() ? 0 : Integer.parseInt(bagsStr);
            BigDecimal qty = qtyStr.isEmpty() ? BigDecimal.ZERO : new BigDecimal(qtyStr);

            if (!rateStr.isEmpty()) {
                BigDecimal rate = new BigDecimal(rateStr);
                if (unit == RateUnit.PER_BAG && bags > 0 && rate.compareTo(BigDecimal.ZERO) >= 0) {
                    BigDecimal line = calcService.calculateLineTotal(bags, qty, rate, RateUnit.PER_BAG);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(line));
                    if (lblItemFormulaHint != null) {
                        lblItemFormulaHint.setText(String.format("%d bags × ₹%s",
                                bags, rate.stripTrailingZeros().toPlainString()));
                    }
                    return;
                } else if (unit == RateUnit.PER_KG && qty.compareTo(BigDecimal.ZERO) > 0 && rate.compareTo(BigDecimal.ZERO) >= 0) {
                    BigDecimal line = calcService.calculateLineTotal(bags, qty, rate, RateUnit.PER_KG);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(line));
                    if (lblItemFormulaHint != null) {
                        lblItemFormulaHint.setText(String.format("%s KG × ₹%s",
                                qty.stripTrailingZeros().toPlainString(),
                                rate.stripTrailingZeros().toPlainString()));
                    }
                    return;
                } else if (unit == RateUnit.PER_10_KG && qty.compareTo(BigDecimal.ZERO) > 0 && rate.compareTo(BigDecimal.ZERO) >= 0) {
                    BigDecimal line = calcService.calculateLineTotal(bags, qty, rate, RateUnit.PER_10_KG);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(line));
                    if (lblItemFormulaHint != null) {
                        lblItemFormulaHint.setText(String.format("(%s ÷ 10) × ₹%s",
                                qty.stripTrailingZeros().toPlainString(),
                                rate.stripTrailingZeros().toPlainString()));
                    }
                    return;
                }
            }
        } catch (Exception ignored) {
        }
        lblItemLineTotalPreview.setText("₹ 0.00");
        if (lblItemFormulaHint != null) {
            lblItemFormulaHint.setText(switch (unit) {
                case PER_BAG -> "Bags × Rate per Bag";
                case PER_KG -> "Total KG × Rate per KG";
                default -> "(Total KG ÷ 10) × Rate";
            });
        }
    }

    @FXML
    private void handleAddItem() {
        hideBanners();

        Commodity commodity = cmbItemCommodity.getValue();
        String typedCrop = (cmbItemCommodity.getEditor() != null && cmbItemCommodity.getEditor().getText() != null)
                ? cmbItemCommodity.getEditor().getText().trim() : "";
        if (commodity == null || typedCrop.isBlank()) {
            showError("Please select a commodity first.");
            cmbItemCommodity.requestFocus();
            return;
        }

        RateUnit rateUnit = (cmbRateUnit != null && cmbRateUnit.getValue() != null)
                ? cmbRateUnit.getValue() : RateUnit.PER_10_KG;

        String bagsText = (txtItemBags != null && txtItemBags.getText() != null)
                ? txtItemBags.getText().replace(",", "").trim() : "";
        int bags = 0;
        if (!bagsText.isEmpty()) {
            try {
                bags = Integer.parseInt(bagsText);
                if (bags < 0) {
                    showError("Bags count cannot be negative.");
                    return;
                }
            } catch (NumberFormatException e) {
                showError("Invalid bags count. Please enter a whole number.");
                return;
            }
        }
        if (rateUnit == RateUnit.PER_BAG && bags <= 0) {
            showError("Please enter number of Bags / Crates (must be greater than zero for Per Bag/Crate rate).");
            if (txtItemBags != null) txtItemBags.requestFocus();
            return;
        }

        String qtyText = txtItemQuantity.getText() != null ? txtItemQuantity.getText().replace(",", "").trim() : "";
        String rateText = txtItemRate.getText() != null ? txtItemRate.getText().replace(",", "").trim() : "";

        BigDecimal qty = BigDecimal.ZERO;
        if (!qtyText.isEmpty()) {
            try {
                qty = new BigDecimal(qtyText);
                if (qty.compareTo(BigDecimal.ZERO) < 0) {
                    showError("Quantity in KG cannot be negative.");
                    return;
                }
            } catch (NumberFormatException e) {
                showError("Invalid quantity in KG. Please enter a valid number (e.g. 520.500).");
                return;
            }
        }
        if (rateUnit != RateUnit.PER_BAG && qty.compareTo(BigDecimal.ZERO) <= 0) {
            showError("Total weight in KG must be greater than zero.");
            txtItemQuantity.requestFocus();
            return;
        }

        if (rateText.isEmpty()) {
            showError("Please enter a rate.");
            return;
        }

        BigDecimal rate;
        try {
            rate = new BigDecimal(rateText);
            if (rate.compareTo(BigDecimal.ZERO) < 0) {
                showError("Rate cannot be negative.");
                return;
            }
        } catch (NumberFormatException e) {
            showError("Invalid rate. Please enter a valid number (e.g. 150.00).");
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

        CommodityCategory selectedCat = cmbItemCategory.getValue();
        CustomerSaleItem item = new CustomerSaleItem();
        item.setCommodityId(commodity.getId());
        item.setCommodityName(commodity.getName());
        item.setCommodityLocalName(commodity.getMarathiName());
        item.setBagCount(bags);
        item.setRateUnit(rateUnit);
        item.setQuantityKg(qty);
        item.setRatePer10Kg(rate);
        if (selectedCat != null) {
            item.setCategoryId(selectedCat.getId());
            item.setCategoryName(selectedCat.getCategoryName());
            item.setCategoryMarathiName(selectedCat.getMarathiName());
        }

        itemsList.add(item);

        // Reset input fields cleanly
        if (txtItemBags != null) txtItemBags.clear();
        txtItemQuantity.clear();
        txtItemRate.clear();
        cmbItemCategory.setValue(null);
        cmbItemCommodity.setValue(null);
        if (cmbItemCommodity.getEditor() != null) {
            cmbItemCommodity.getEditor().clear();
        }
        if (cmbRateUnit != null) {
            cmbRateUnit.setValue(RateUnit.PER_10_KG);
        }
        updateItemEntryPreview();
        cmbItemCommodity.requestFocus();

        recalculateTotals();
    }

    private void recalculateTotals() {
        BigDecimal gross = calcService.calculateGrossTotal(itemsList);
        lblGrossTotal.setText(CurrencyFormatter.format(gross));

        BigDecimal discount = BigDecimal.ZERO;
        try {
            String discText = txtDiscount.getText() != null ? txtDiscount.getText().replace(",", "").trim() : "0.00";
            if (!discText.isEmpty()) {
                discount = new BigDecimal(discText);
            }
        } catch (NumberFormatException ignored) {
        }

        if (discount.compareTo(BigDecimal.ZERO) < 0) {
            showError("Discount cannot be negative.");
            discount = BigDecimal.ZERO;
        } else if (discount.compareTo(gross) > 0 && gross.compareTo(BigDecimal.ZERO) > 0) {
            showError("Discount exceeds gross total (₹ " + gross + ").");
        } else if (bannerError.isVisible() && lblErrorMessage.getText() != null
                && lblErrorMessage.getText().startsWith("Discount")) {
            bannerError.setVisible(false);
            bannerError.setManaged(false);
        }

        BigDecimal net = calcService.calculateNetTotal(gross, discount);
        lblNetTotal.setText(CurrencyFormatter.format(net));

        checkCreditWarning();
    }

    private void checkCreditWarning() {
        Customer customer = cmbCustomer.getValue();
        CustomerFinancialSummary summary = cachedCustomerSummary;
        if (customer == null || itemsList.isEmpty() || summary == null) {
            bannerWarning.setVisible(false);
            bannerWarning.setManaged(false);
            return;
        }

        BigDecimal creditLimit = summary.getCreditLimit();
        if (creditLimit == null) {
            bannerWarning.setVisible(false);
            bannerWarning.setManaged(false);
            return;
        }

        BigDecimal currentOut = summary.getOutstandingBalance() != null ? summary.getOutstandingBalance() : BigDecimal.ZERO;
        BigDecimal netTotal = getParsedNetTotal();
        BigDecimal projected = currentOut.add(netTotal);

        if (projected.compareTo(creditLimit) > 0) {
            BigDecimal excess = projected.subtract(creditLimit);
            bannerWarning.setVisible(true);
            bannerWarning.setManaged(true);
            lblWarningMessage.setText(String.format(
                    "Credit Limit Warning: Projected outstanding %s exceeds buyer limit of %s by %s. Owner override required to finalize.",
                    CurrencyFormatter.formatRupees(projected),
                    CurrencyFormatter.formatRupees(creditLimit),
                    CurrencyFormatter.formatRupees(excess)));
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
        setSaveButtonsDisabled(true);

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
                setSaveButtonsDisabled(false);
                CustomerSale saved = getValue();
                if (onSaveSuccess != null) onSaveSuccess.accept(saved);
                closeDialog();
            }

            @Override
            protected void failed() {
                setSaveButtonsDisabled(false);
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed saving draft sale", ex);
                showError(ErrorMessageHelper.toFriendlyMessage(ex, "saving the draft sale"));
            }
        };

        Thread t = new Thread(task, "save-draft-sale");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleFinalize() {
        hideBanners();

        CustomerSale sale = buildSaleFromForm();
        if (sale == null) return;

        Customer customer = cmbCustomer.getValue();
        setSaveButtonsDisabled(true);

        Task<CreditCheckResult> checkTask = new Task<>() {
            @Override
            protected CreditCheckResult call() {
                return salesService.checkCreditLimit(customer.getId(), sale.getNetTotal());
            }
        };

        checkTask.setOnSucceeded(ev -> {
            setSaveButtonsDisabled(false);
            proceedWithFinalization(sale, customer, checkTask.getValue());
        });

        checkTask.setOnFailed(ev -> {
            setSaveButtonsDisabled(false);
            LOGGER.log(Level.WARNING, "Failed checking credit limit", checkTask.getException());
            showError(ErrorMessageHelper.toFriendlyMessage(checkTask.getException(), "checking customer credit limit"));
        });

        Thread checkThread = new Thread(checkTask, "check-credit-limit");
        checkThread.setDaemon(true);
        checkThread.start();
    }

    private void proceedWithFinalization(CustomerSale sale, Customer customer, CreditCheckResult creditCheck) {
        boolean overrideLimit = false;
        String overrideReason = null;

        if (creditCheck.isExceeded()) {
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
                showError("Finalization cancelled: Credit limit exceeded and no override reason was provided.");
                return;
            }

            overrideLimit = true;
            overrideReason = reasonResult.get().trim();
        } else {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Confirm Sale Finalization");
            confirm.setHeaderText("Finalize Customer Sale Invoice");
            confirm.setContentText(String.format(
                    "Finalize invoice for %s?\n\n" +
                    "• Gross Amount: %s\n" +
                    "• Discount: %s\n" +
                    "• Net Receivable: %s\n\n" +
                    "Once finalized, this invoice cannot be edited and will add %s to the customer's Udhari balance.",
                    customer.getName(),
                    CurrencyFormatter.format(sale.getGrossTotal()),
                    CurrencyFormatter.format(sale.getDiscountAmount()),
                    CurrencyFormatter.format(sale.getNetTotal()),
                    CurrencyFormatter.format(sale.getNetTotal())));
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                return;
            }
        }

        final boolean finalOverrideLimit = overrideLimit;
        final String finalOverrideReason = overrideReason;
        setSaveButtonsDisabled(true);

        Task<CustomerSale> task = new Task<>() {
            @Override
            protected CustomerSale call() {
                if (existingSale != null && existingSale.getSaleId() != null) {
                    sale.setSaleId(existingSale.getSaleId());
                    sale.setInvoiceNo(existingSale.getInvoiceNo());
                    return salesService.updateAndFinalizeDraft(sale, finalOverrideLimit, finalOverrideReason);
                } else {
                    return salesService.createAndFinalize(sale, finalOverrideLimit, finalOverrideReason);
                }
            }

            @Override
            protected void succeeded() {
                setSaveButtonsDisabled(false);
                CustomerSale finalized = getValue();
                if (onSaveSuccess != null) onSaveSuccess.accept(finalized);
                closeDialog();
            }

            @Override
            protected void failed() {
                setSaveButtonsDisabled(false);
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed finalizing sale", ex);
                showError(ErrorMessageHelper.toFriendlyMessage(ex, "finalizing the customer sale"));
            }
        };

        Thread t = new Thread(task, "finalize-sale");
        t.setDaemon(true);
        t.start();
    }

    private void setSaveButtonsDisabled(boolean disabled) {
        if (btnSaveDraft != null) btnSaveDraft.setDisable(disabled);
        if (btnFinalize != null) btnFinalize.setDisable(disabled);
        if (btnCancel != null) btnCancel.setDisable(disabled);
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
        LocalDate dueDate = dpDueDate.getValue();
        if (dueDate != null && dueDate.isBefore(saleDate)) {
            showError("Due date cannot be earlier than the sale date.");
            dpDueDate.requestFocus();
            return null;
        }

        if (itemsList.isEmpty()) {
            showError("At least one commodity sale item is required.");
            return null;
        }

        BigDecimal gross = calcService.calculateGrossTotal(itemsList);
        BigDecimal discount = BigDecimal.ZERO;
        String discText = txtDiscount.getText() != null ? txtDiscount.getText().replace(",", "").trim() : "0.00";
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
        sale.setDueDate(dueDate);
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
            String disc = txtDiscount.getText() != null ? txtDiscount.getText().replace(",", "").trim() : "0.00";
            if (!disc.isEmpty()) discount = new BigDecimal(disc);
        } catch (Exception ignored) {
        }
        if (discount.compareTo(BigDecimal.ZERO) < 0) discount = BigDecimal.ZERO;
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

