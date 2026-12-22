package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.*;
import com.bajimandi.pjb.service.pdf.PdfReportService;
import com.bajimandi.pjb.util.BilingualNameFormatter;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import com.bajimandi.pjb.util.ErrorMessageHelper;
import com.bajimandi.pjb.util.SearchableComboBoxSupport;
import com.bajimandi.pjb.validation.BillValidator;
import com.bajimandi.pjb.validation.ValidationResult;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Farmer Bill creation, draft editing, and view modal dialog.
 * Digitizes daily auction produce entries (Patti), lot weights, bidding rates,
 * deductions, live financial calculations, draft saving, and finalization.
 */
public class FarmerBillFormDialogController {

    private static final Logger LOGGER = Logger.getLogger(FarmerBillFormDialogController.class.getName());

    // --- Header & Status ---
    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;
    @FXML private Label lblStatusBadge;

    // --- Banners ---
    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;
    @FXML private VBox bannerWarning;
    @FXML private Label lblWarningMessage;

    // --- Bill Header Controls ---
    @FXML private TextField txtBillNo;
    @FXML private DatePicker dpBillDate;
    @FXML private ComboBox<Farmer> cmbFarmer;
    @FXML private Label lblFarmerInfo;
    @FXML private TextField txtNotes;

    // --- Produce Items Controls ---
    @FXML private VBox boxItemEntryBar;
    @FXML private ComboBox<Commodity> cmbItemCommodity;
    @FXML private ComboBox<CommodityCategory> cmbItemCategory;
    @FXML private ComboBox<RateUnit> cmbRateUnit;
    @FXML private Label lblItemBagsLabel;
    @FXML private Label lblItemWeightLabel;
    @FXML private Label lblItemRateLabel;
    @FXML private TextField txtItemBags;
    @FXML private TextField txtItemWeight;
    @FXML private TextField txtItemRate;
    @FXML private Label lblItemLineTotalPreview;
    @FXML private Label lblItemFormulaHint;
    @FXML private Button btnAddItem;

    @FXML private TableView<BillItem> tblItems;
    @FXML private TableColumn<BillItem, String> colItemCommodity;
    @FXML private TableColumn<BillItem, String> colItemCategory;
    @FXML private TableColumn<BillItem, Integer> colItemBags;
    @FXML private TableColumn<BillItem, String> colItemWeight;
    @FXML private TableColumn<BillItem, String> colItemRate;
    @FXML private TableColumn<BillItem, String> colItemLineTotal;
    @FXML private TableColumn<BillItem, Void> colItemAction;

    // --- Expense Deductions & Dalal Commission Controls ---
    @FXML private ComboBox<String> cmbCommissionPct;
    @FXML private TextField txtCustomCommissionPct;
    @FXML private Label lblCommissionAmount;
    @FXML private HBox boxExpenseEntryBar;
    @FXML private Button btnStandardDeductions;
    @FXML private ComboBox<ExpenseCategory> cmbExpenseCategory;
    @FXML private TextField txtExpenseAmount;
    @FXML private TextField txtExpenseDescription;
    @FXML private Button btnAddExpense;

    @FXML private TableView<BillExpense> tblExpenses;
    @FXML private TableColumn<BillExpense, String> colExpenseCategory;
    @FXML private TableColumn<BillExpense, String> colExpenseDescription;
    @FXML private TableColumn<BillExpense, String> colExpenseAmount;
    @FXML private TableColumn<BillExpense, Void> colExpenseAction;

    // --- Live Financial Summary ---
    @FXML private Label lblGrossTotal;
    @FXML private Label lblProduceDetailsSummary;
    @FXML private Label lblCommissionSummary;
    @FXML private Label lblCommissionPctSummary;
    @FXML private Label lblExpenseTotal;
    @FXML private Label lblExpensesCountSummary;
    @FXML private Label lblOtherExpensesSummary;
    @FXML private Label lblNetPayable;

    // --- Footer Controls ---
    @FXML private Label lblAuditInfo;
    @FXML private Button btnPrintBill;
    @FXML private Button btnDirectPrint;
    @FXML private Button btnCancel;
    @FXML private Button btnSaveDraft;
    @FXML private Button btnFinalize;

    // --- Services ---
    private final FarmerBillingService billingService = new FarmerBillingService();
    private final FarmerService farmerService = new FarmerService();
    private final CommodityService commodityService = new CommodityService();
    private final CommodityCategoryService categoryVarietyService = new CommodityCategoryService();
    private final ExpenseCategoryService expenseCategoryService = new ExpenseCategoryService();
    private final BillCalculationService calculationService = new BillCalculationService();
    private final CommissionConfigService commissionConfigService = new CommissionConfigService();

    // --- State ---
    private FarmerBill currentBill;
    private boolean isViewOnly = false;
    private boolean isPdfBusy = false;
    private final java.util.concurrent.atomic.AtomicLong categoryLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private final java.util.concurrent.atomic.AtomicLong billNoSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private Consumer<FarmerBill> onSaveSuccess;

    private final ObservableList<BillItem> itemsList = FXCollections.observableArrayList();
    private final ObservableList<BillExpense> expensesList = FXCollections.observableArrayList();

    private final ObservableList<Farmer> activeFarmersList = FXCollections.observableArrayList();
    private final ObservableList<Commodity> activeCommoditiesList = FXCollections.observableArrayList();
    private final ObservableList<ExpenseCategory> activeCategoriesList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        LOGGER.info("Initializing FarmerBillFormDialogController...");

        setupDatePicker();
        setupFarmerDropdown();
        setupCommodityDropdown();
        setupCategoryDropdown();
        setupRateUnitSelector();
        setupCommissionControls();
        setupExpenseCategoryDropdown();
        setupItemsTable();
        setupExpensesTable();
        setupItemEntryLiveCalculations();
        setupKeyboardEntryFlow();

        // Summary listener on list mutations
        itemsList.addListener((javafx.beans.Observable obs) -> updateSummaryCalculations());
        expensesList.addListener((javafx.beans.Observable obs) -> updateSummaryCalculations());

        loadMasterDataAsync();
    }

    private void setupDatePicker() {
        dpBillDate.setValue(LocalDate.now());
        dpBillDate.valueProperty().addListener((obs, oldVal, newVal) -> {
            hideError();
            if (currentBill == null || currentBill.getId() == null) {
                if (newVal != null) {
                    loadPreviewBillNumberAsync(newVal);
                }
            }
        });
    }

    private void loadPreviewBillNumberAsync(LocalDate billDate) {
        final long seq = billNoSeq.incrementAndGet();
        Task<String> task = new Task<>() {
            @Override
            protected String call() {
                return billingService.generateNextBillNumber(billDate);
            }
        };
        task.setOnSucceeded(e -> {
            if (billNoSeq.get() == seq && (currentBill == null || currentBill.getId() == null)) {
                txtBillNo.setText(task.getValue());
            }
        });
        Thread t = new Thread(task, "bill-no-preview");
        t.setDaemon(true);
        t.start();
    }

    private void setupFarmerDropdown() {
        SearchableComboBoxSupport.install(
                cmbFarmer,
                activeFarmersList,
                f -> {
                    String village = (f.getVillage() != null && !f.getVillage().isBlank()) ? " (" + f.getVillage() + ")" : "";
                    return f.getName() + village + " [" + f.getFormattedCode() + "]";
                },
                f -> String.join(" ",
                        f.getName() != null ? f.getName() : "",
                        f.getVillage() != null ? f.getVillage() : "",
                        f.getMobile() != null ? f.getMobile() : "",
                        f.getFormattedCode() != null ? f.getFormattedCode() : "")
        );

        cmbFarmer.valueProperty().addListener((obs, oldF, newF) -> {
            hideError();
            if (newF != null) {
                String village = newF.getVillage() != null ? newF.getVillage() : "N/A";
                String mobile = (newF.getMobile() != null && !newF.getMobile().isBlank()) ? newF.getMobile() : "No Mobile";
                String balance = newF.getFormattedOutstandingBalance();
                lblFarmerInfo.setText(String.format("Village: %s | Mobile: %s | Current Outstanding: %s", village, mobile, balance));
            } else {
                lblFarmerInfo.setText("No farmer selected");
            }
        });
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
            if (Objects.equals(oldId, newId)) {
                return;
            }
            final long seq = categoryLoadSeq.incrementAndGet();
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
                final Long requestedCommodityId = newC.getId();
                Task<List<CommodityCategory>> catTask = new Task<>() {
                    @Override
                    protected List<CommodityCategory> call() {
                        return categoryVarietyService.getActiveCategoriesByCommodity(requestedCommodityId);
                    }

                    @Override
                    protected void succeeded() {
                        Commodity current = cmbItemCommodity.getValue();
                        if (categoryLoadSeq.get() != seq || current == null || !Objects.equals(current.getId(), requestedCommodityId)) {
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
                        if (categoryLoadSeq.get() == seq) {
                            LOGGER.log(Level.WARNING, "Failed loading categories for commodity ID " + requestedCommodityId, getException());
                        }
                    }
                };
                Thread t = new Thread(catTask, "load-varieties");
                t.setDaemon(true);
                t.start();
            }
        });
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

    private void setupCommissionControls() {
        cmbCommissionPct.setItems(FXCollections.observableArrayList("1%", "1.5%", "2%", "2.5%", "3%", "4%", "5%", "Custom %"));
        cmbCommissionPct.setValue("2%");

        cmbCommissionPct.valueProperty().addListener((obs, oldVal, newVal) -> {
            if ("Custom %".equalsIgnoreCase(newVal)) {
                txtCustomCommissionPct.setVisible(true);
                txtCustomCommissionPct.setManaged(true);
            } else {
                txtCustomCommissionPct.setVisible(false);
                txtCustomCommissionPct.setManaged(false);
            }
            updateSummaryCalculations();
        });

        txtCustomCommissionPct.textProperty().addListener((obs, oldVal, newVal) -> updateSummaryCalculations());

        Task<Void> commConfigTask = new Task<>() {
            private List<BigDecimal> pcts;
            private BigDecimal defPct;

            @Override
            protected Void call() {
                pcts = commissionConfigService.getAvailablePercentages();
                defPct = commissionConfigService.getDefaultPercentage();
                return null;
            }

            @Override
            protected void succeeded() {
                ObservableList<String> items = FXCollections.observableArrayList();
                for (BigDecimal p : pcts) {
                    items.add(p.stripTrailingZeros().toPlainString() + "%");
                }
                items.add("Custom %");
                cmbCommissionPct.setItems(items);

                if (currentBill != null && currentBill.getCommissionPercentage() != null) {
                    String pctStr = currentBill.getCommissionPercentage().stripTrailingZeros().toPlainString() + "%";
                    if (items.contains(pctStr)) {
                        cmbCommissionPct.setValue(pctStr);
                    } else {
                        cmbCommissionPct.setValue("Custom %");
                        txtCustomCommissionPct.setText(currentBill.getCommissionPercentage().toPlainString());
                        txtCustomCommissionPct.setVisible(true);
                        txtCustomCommissionPct.setManaged(true);
                    }
                } else {
                    String defaultStr = (defPct != null ? defPct : new BigDecimal("2")).stripTrailingZeros().toPlainString() + "%";
                    cmbCommissionPct.setValue(items.contains(defaultStr) ? defaultStr : items.get(0));
                }
                updateSummaryCalculations();
            }
        };
        Thread t = new Thread(commConfigTask, "load-commission-config");
        t.setDaemon(true);
        t.start();
    }

    private BigDecimal parseValidatedCommissionPercentage() {
        if (cmbCommissionPct == null || cmbCommissionPct.getValue() == null || cmbCommissionPct.getValue().isBlank()) {
            return new BigDecimal("2.00");
        }
        String val = cmbCommissionPct.getValue();
        if ("Custom %".equalsIgnoreCase(val)) {
            String custom = txtCustomCommissionPct.getText() != null ? txtCustomCommissionPct.getText().replace(",", "").trim() : "";
            if (custom.isBlank()) {
                throw new IllegalArgumentException("Please enter a custom commission percentage (0 to 100).");
            }
            BigDecimal bd;
            try {
                bd = new BigDecimal(custom);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid custom commission percentage '" + custom + "'. Enter a numeric value like 2.5.");
            }
            if (bd.compareTo(BigDecimal.ZERO) < 0 || bd.compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Custom commission percentage must be between 0% and 100%.");
            }
            return bd.setScale(2, RoundingMode.HALF_UP);
        }
        try {
            String clean = val.replace("%", "").trim();
            return new BigDecimal(clean).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid commission percentage selected: " + val);
        }
    }

    private BigDecimal getSelectedCommissionPercentage() {
        try {
            return parseValidatedCommissionPercentage();
        } catch (IllegalArgumentException e) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
    }

    private void setupExpenseCategoryDropdown() {
        cmbExpenseCategory.setItems(activeCategoriesList);
        cmbExpenseCategory.setConverter(new StringConverter<>() {
            @Override
            public String toString(ExpenseCategory ec) {
                return ec == null ? "" : (ec.getCategoryName() != null ? ec.getCategoryName() : "");
            }

            @Override
            public ExpenseCategory fromString(String string) {
                return null;
            }
        });
    }

    private boolean isCommissionExpenseCategory(ExpenseCategory ec) {
        if (ec == null || ec.getCategoryName() == null) return false;
        String lower = ec.getCategoryName().trim().toLowerCase();
        return lower.contains("adhat") || lower.contains("commission");
    }

    private void setupItemsTable() {
        colItemCommodity.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getDisplayName()));

        colItemCategory.setCellValueFactory(data -> {
            String catDisplay = data.getValue().getCategoryDisplayName();
            return new javafx.beans.property.SimpleStringProperty(catDisplay.isBlank() ? "-" : catDisplay);
        });

        colItemBags.setCellValueFactory(new PropertyValueFactory<>("bagCount"));

        colItemWeight.setCellValueFactory(data -> {
            BillItem bi = data.getValue();
            if (bi.getRateUnitEnum() == RateUnit.PER_BAG && bi.getNetWeightKg().compareTo(BigDecimal.ZERO) <= 0) {
                return new javafx.beans.property.SimpleStringProperty("-");
            }
            return new javafx.beans.property.SimpleStringProperty(String.format("%.3f KG", bi.getNetWeightKg().doubleValue()));
        });

        colItemRate.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedRate()));

        colItemLineTotal.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedLineTotal()));

        colItemAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnRemove = new Button("✕");
            {
                btnRemove.setStyle("-fx-background-color: transparent; -fx-text-fill: #ef4444; -fx-cursor: hand; -fx-font-weight: bold; -fx-font-size: 13px;");
                btnRemove.setTooltip(new Tooltip("Remove this commodity item"));
                btnRemove.setOnAction(e -> {
                    TableRow<BillItem> row = getTableRow();
                    BillItem item = (row != null) ? row.getItem() : null;
                    if (!isViewOnly && item != null) {
                        itemsList.remove(item);
                    }
                });
            }

            @Override
            protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || isViewOnly || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    setGraphic(btnRemove);
                }
            }
        });

        tblItems.setItems(itemsList);
    }

    private void setupExpensesTable() {
        colExpenseCategory.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getCategoryName()));

        colExpenseDescription.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getDescription() != null ? data.getValue().getDescription() : "-"));

        colExpenseAmount.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedAmount()));
        colExpenseAmount.setCellFactory(col -> new TableCell<>() {
            private final TextField txtInlineAmt = new TextField();
            private boolean updatingCell = false;

            {
                txtInlineAmt.setAlignment(Pos.CENTER_RIGHT);
                txtInlineAmt.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 3px 6px;");
                txtInlineAmt.focusedProperty().addListener((obs, wasF, isF) -> {
                    if (!isF && !updatingCell) {
                        commitInlineExpenseAmount();
                    }
                });
                txtInlineAmt.setOnAction(e -> commitInlineExpenseAmount());
            }

            private void commitInlineExpenseAmount() {
                TableRow<BillExpense> row = getTableRow();
                BillExpense exp = (row != null) ? row.getItem() : null;
                if (exp == null || isViewOnly) return;
                String raw = txtInlineAmt.getText() != null ? txtInlineAmt.getText().replace("₹", "").replace(",", "").trim() : "";
                if (raw.isBlank()) raw = "0.00";
                try {
                    BigDecimal val = new BigDecimal(raw);
                    if (val.compareTo(BigDecimal.ZERO) < 0) {
                        showError("Deduction amount cannot be negative.");
                        updatingCell = true;
                        txtInlineAmt.setText(exp.getAmount().toPlainString());
                        updatingCell = false;
                        return;
                    }
                    exp.setAmount(val.setScale(2, RoundingMode.HALF_UP));
                    hideError();
                    updateSummaryCalculations();
                    updatingCell = true;
                    txtInlineAmt.setText(exp.getAmount().toPlainString());
                    updatingCell = false;
                } catch (NumberFormatException ex) {
                    showError("Invalid deduction amount '" + raw + "'. Please enter a valid number.");
                    updatingCell = true;
                    txtInlineAmt.setText(exp.getAmount().toPlainString());
                    updatingCell = false;
                }
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<BillExpense> row = getTableRow();
                BillExpense exp = (row != null) ? row.getItem() : null;
                if (empty || exp == null) {
                    setText(null);
                    setGraphic(null);
                } else if (isViewOnly) {
                    setGraphic(null);
                    setText(exp.getFormattedAmount());
                } else {
                    setText(null);
                    updatingCell = true;
                    txtInlineAmt.setText(exp.getAmount() != null ? exp.getAmount().toPlainString() : "0.00");
                    updatingCell = false;
                    setGraphic(txtInlineAmt);
                }
            }
        });

        colExpenseAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnRemove = new Button("✕");
            {
                btnRemove.setStyle("-fx-background-color: transparent; -fx-text-fill: #ef4444; -fx-cursor: hand; -fx-font-weight: bold; -fx-font-size: 13px;");
                btnRemove.setTooltip(new Tooltip("Remove this deduction"));
                btnRemove.setOnAction(e -> {
                    TableRow<BillExpense> row = getTableRow();
                    BillExpense expense = (row != null) ? row.getItem() : null;
                    if (!isViewOnly && expense != null) {
                        expensesList.remove(expense);
                    }
                });
            }

            @Override
            protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || isViewOnly || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                } else {
                    setGraphic(btnRemove);
                }
            }
        });

        tblExpenses.setItems(expensesList);
    }

    private void setupRateUnitSelector() {
        if (cmbRateUnit == null) {
            return;
        }
        cmbRateUnit.setItems(FXCollections.observableArrayList(RateUnit.PER_10_KG, RateUnit.PER_BAG, RateUnit.PER_KG));
        cmbRateUnit.setValue(RateUnit.PER_10_KG);
        cmbRateUnit.valueProperty().addListener((obs, oldU, newU) -> {
            updateRateUnitFieldLabels();
            recalculateItemEntryPreview();
        });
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
                if (txtItemWeight != null) txtItemWeight.setPromptText("Optional KG");
                if (txtItemRate != null) txtItemRate.setPromptText("₹ / Bag");
            }
            case PER_KG -> {
                if (lblItemBagsLabel != null) lblItemBagsLabel.setText("Bags / Crates:");
                if (lblItemWeightLabel != null) lblItemWeightLabel.setText("Total Net Weight (KG): *");
                if (lblItemRateLabel != null) lblItemRateLabel.setText("Rate / 1 KG (₹): *");
                if (txtItemWeight != null) txtItemWeight.setPromptText("Total KG");
                if (txtItemRate != null) txtItemRate.setPromptText("₹ / 1 KG");
            }
            default -> {
                if (lblItemBagsLabel != null) lblItemBagsLabel.setText("Bags / Crates:");
                if (lblItemWeightLabel != null) lblItemWeightLabel.setText("Total Net Weight (KG): *");
                if (lblItemRateLabel != null) lblItemRateLabel.setText("Rate / 10 KG (₹): *");
                if (txtItemWeight != null) txtItemWeight.setPromptText("Total KG");
                if (txtItemRate != null) txtItemRate.setPromptText("₹ / 10 KG");
            }
        }
    }

    private void setupItemEntryLiveCalculations() {
        javafx.beans.value.ChangeListener<String> listener = (obs, oldVal, newVal) -> {
            hideError();
            recalculateItemEntryPreview();
        };

        if (txtItemBags != null) {
            txtItemBags.textProperty().addListener(listener);
        }
        txtItemWeight.textProperty().addListener(listener);
        txtItemRate.textProperty().addListener(listener);
    }

    private void setupKeyboardEntryFlow() {
        if (txtItemBags != null) {
            txtItemBags.setOnAction(e -> {
                if (txtItemWeight != null) txtItemWeight.requestFocus();
            });
        }
        if (txtItemWeight != null) {
            txtItemWeight.setOnAction(e -> {
                if (txtItemRate != null) txtItemRate.requestFocus();
            });
        }
        if (txtItemRate != null) {
            txtItemRate.setOnAction(e -> handleAddItem());
        }
        if (txtExpenseAmount != null) {
            txtExpenseAmount.setOnAction(e -> {
                if (txtExpenseDescription != null) txtExpenseDescription.requestFocus();
            });
        }
        if (txtExpenseDescription != null) {
            txtExpenseDescription.setOnAction(e -> handleAddExpense());
        }
    }

    private void recalculateItemEntryPreview() {
        RateUnit unit = (cmbRateUnit != null && cmbRateUnit.getValue() != null)
                ? cmbRateUnit.getValue() : RateUnit.PER_10_KG;
        try {
            String bagsStr = (txtItemBags != null && txtItemBags.getText() != null) ? txtItemBags.getText().replace(",", "").trim() : "";
            String wtStr = txtItemWeight.getText() != null ? txtItemWeight.getText().replace(",", "").trim() : "";
            String rateStr = txtItemRate.getText() != null ? txtItemRate.getText().replace(",", "").trim() : "";

            int bags = 0;
            if (!bagsStr.isBlank()) {
                bags = Integer.parseInt(bagsStr);
            }
            BigDecimal weight = wtStr.isBlank() ? BigDecimal.ZERO : new BigDecimal(wtStr);

            if (!rateStr.isBlank()) {
                BigDecimal rate = new BigDecimal(rateStr);
                if (unit == RateUnit.PER_BAG && bags > 0 && rate.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal lineTotal = calculationService.calculateLineTotal(bags, weight, rate, RateUnit.PER_BAG);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(lineTotal));
                    if (lblItemFormulaHint != null) {
                        lblItemFormulaHint.setText(String.format("%d bags × ₹%s",
                                bags, rate.stripTrailingZeros().toPlainString()));
                    }
                    return;
                } else if (unit == RateUnit.PER_KG && weight.compareTo(BigDecimal.ZERO) > 0 && rate.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal lineTotal = calculationService.calculateLineTotal(bags, weight, rate, RateUnit.PER_KG);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(lineTotal));
                    if (lblItemFormulaHint != null) {
                        lblItemFormulaHint.setText(String.format("%s KG × ₹%s",
                                weight.stripTrailingZeros().toPlainString(),
                                rate.stripTrailingZeros().toPlainString()));
                    }
                    return;
                } else if (unit == RateUnit.PER_10_KG && weight.compareTo(BigDecimal.ZERO) > 0 && rate.compareTo(BigDecimal.ZERO) >= 0) {
                    BigDecimal lineTotal = calculationService.calculateLineTotal(bags, weight, rate, RateUnit.PER_10_KG);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(lineTotal));
                    if (lblItemFormulaHint != null) {
                        lblItemFormulaHint.setText(String.format("(%s ÷ 10) × ₹%s",
                                weight.stripTrailingZeros().toPlainString(),
                                rate.stripTrailingZeros().toPlainString()));
                    }
                    return;
                }
            }
        } catch (NumberFormatException ignored) {
            // Ignore format exception during live typing
        }
        lblItemLineTotalPreview.setText("₹ 0.00");
        if (lblItemFormulaHint != null) {
            String defaultHint = switch (unit) {
                case PER_BAG -> "Bags × Rate per Bag";
                case PER_KG -> "Total KG × Rate per KG";
                default -> "(Total KG ÷ 10) × Rate";
            };
            lblItemFormulaHint.setText(defaultHint);
        }
    }

    private void loadMasterDataAsync() {
        Task<Void> task = new Task<>() {
            private List<Farmer> farmers;
            private List<Commodity> commodities;
            private List<ExpenseCategory> categories;

            @Override
            protected Void call() {
                farmers = farmerService.getAllActiveFarmers();
                commodities = commodityService.getAllActiveCommodities();
                categories = expenseCategoryService.getAllActiveCategories();
                return null;
            }

            @Override
            protected void succeeded() {
                activeFarmersList.setAll(farmers);
                activeCommoditiesList.setAll(commodities);
                // Filter out Commission/Adhat from manual expense dropdown so commission is only deducted once via the percentage selector
                List<ExpenseCategory> filteredCategories = categories.stream()
                        .filter(c -> !isCommissionExpenseCategory(c))
                        .toList();
                activeCategoriesList.setAll(filteredCategories);

                // Re-bind current bill farmer if already loaded
                if (currentBill != null && currentBill.getFarmerId() != null) {
                    for (Farmer f : farmers) {
                        if (f.getId().equals(currentBill.getFarmerId())) {
                            cmbFarmer.setValue(f);
                            break;
                        }
                    }
                }
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed loading master data for billing dialog: " + getException().getMessage(), getException());
            }
        };

        Thread t = new Thread(task, "billing-dialog-masterdata");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Initializes the dialog for creating a new bill or editing/viewing an existing bill.
     *
     * @param bill The bill to edit or view, or null to create a new bill.
     */
    public void setBill(FarmerBill bill) {
        this.currentBill = bill;

        if (bill == null) {
            // New Bill Mode
            this.isViewOnly = false;
            lblDialogTitle.setText("New Farmer Mandi Bill");
            lblDialogSubtitle.setText("Create daily auction bill with commodity entries, commission percentage, and deductions");
            lblStatusBadge.setText("NEW / DRAFT");
            lblStatusBadge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 5px 14px; -fx-background-radius: 12px; -fx-border-color: #fde68a; -fx-border-radius: 12px;");

            dpBillDate.setValue(LocalDate.now());
            loadPreviewBillNumberAsync(LocalDate.now());
            itemsList.clear();
            expensesList.clear();

            if (cmbCommissionPct != null && cmbCommissionPct.getItems() != null && !cmbCommissionPct.getItems().isEmpty()) {
                BigDecimal defaultPct = commissionConfigService.getDefaultPercentage();
                String defaultStr = defaultPct.stripTrailingZeros().toPlainString() + "%";
                if (cmbCommissionPct.getItems().contains(defaultStr)) {
                    cmbCommissionPct.setValue(defaultStr);
                }
            }

            btnPrintBill.setVisible(false);
            btnPrintBill.setManaged(false);
            if (btnDirectPrint != null) { btnDirectPrint.setVisible(false); btnDirectPrint.setManaged(false); }
            btnSaveDraft.setVisible(true);
            btnSaveDraft.setManaged(true);
            btnFinalize.setVisible(true);
            btnFinalize.setManaged(true);

        } else {
            // Existing Bill (Draft, Finalized, or Cancelled)
            this.isViewOnly = !bill.isDraft();

            txtBillNo.setText(bill.getBillNo());
            dpBillDate.setValue(bill.getBillDate() != null ? bill.getBillDate() : LocalDate.now());
            txtNotes.setText(bill.getNotes() != null ? bill.getNotes() : "");

            itemsList.setAll(bill.getItems() != null ? bill.getItems() : List.of());
            expensesList.setAll(bill.getExpenses() != null ? bill.getExpenses() : List.of());

            if (bill.getCommissionPercentage() != null) {
                String pctStr = bill.getCommissionPercentage().stripTrailingZeros().toPlainString() + "%";
                if (cmbCommissionPct.getItems().contains(pctStr)) {
                    cmbCommissionPct.setValue(pctStr);
                } else {
                    cmbCommissionPct.setValue("Custom %");
                    txtCustomCommissionPct.setText(bill.getCommissionPercentage().toPlainString());
                    txtCustomCommissionPct.setVisible(true);
                    txtCustomCommissionPct.setManaged(true);
                }
            }

            // Select Farmer
            if (bill.getFarmerId() != null) {
                for (Farmer f : activeFarmersList) {
                    if (f.getId().equals(bill.getFarmerId())) {
                        cmbFarmer.setValue(f);
                        break;
                    }
                }
                if (cmbFarmer.getValue() == null && bill.getFarmerName() != null) {
                    // Farmer might be inactive or not in active list
                    lblFarmerInfo.setText("Farmer: " + bill.getFarmerName() + " (" + (bill.getFarmerVillage() != null ? bill.getFarmerVillage() : "") + ")");
                }
            }

            // Configure visual state based on status
            if (bill.isFinalized()) {
                lblDialogTitle.setText("Finalized Farmer Bill #" + bill.getBillNo());
                lblDialogSubtitle.setText("Finalized mandi bill — Account credited and permanently locked");
                lblStatusBadge.setText("FINALIZED");
                lblStatusBadge.setStyle("-fx-background-color: #d1fae5; -fx-text-fill: #065f46; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 6px 16px; -fx-background-radius: 12px; -fx-border-color: #a7f3d0; -fx-border-radius: 12px;");

                applyViewOnlyMode();
                btnPrintBill.setVisible(true);
                btnPrintBill.setManaged(true);
                if (btnDirectPrint != null) { btnDirectPrint.setVisible(true); btnDirectPrint.setManaged(true); }

                if (bill.getFinalizedAt() != null) {
                    lblAuditInfo.setText("Finalized on: " + DateTimeUtil.format(bill.getFinalizedAt()));
                }

            } else if (bill.isCancelled()) {
                lblDialogTitle.setText("Cancelled Farmer Bill #" + bill.getBillNo());
                lblDialogSubtitle.setText("Cancelled bill — Excluded from financial balances and farmer ledger");
                lblStatusBadge.setText("CANCELLED");
                lblStatusBadge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #991b1b; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 6px 16px; -fx-background-radius: 12px; -fx-border-color: #fca5a5; -fx-border-radius: 12px;");

                applyViewOnlyMode();
                btnPrintBill.setVisible(false);
                btnPrintBill.setManaged(false);
                if (btnDirectPrint != null) { btnDirectPrint.setVisible(false); btnDirectPrint.setManaged(false); }

            } else {
                // Draft Mode
                lblDialogTitle.setText("Edit Draft Bill #" + bill.getBillNo());
                lblDialogSubtitle.setText("Modify auction produce items, commission, expenses, or finalize into permanent record");
                lblStatusBadge.setText("DRAFT");
                lblStatusBadge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 6px 16px; -fx-background-radius: 12px; -fx-border-color: #fde68a; -fx-border-radius: 12px;");

                btnPrintBill.setVisible(false);
                btnPrintBill.setManaged(false);
                if (btnDirectPrint != null) { btnDirectPrint.setVisible(false); btnDirectPrint.setManaged(false); }
                btnSaveDraft.setVisible(true);
                btnSaveDraft.setManaged(true);
                btnFinalize.setVisible(true);
                btnFinalize.setManaged(true);
            }
        }

        updateSummaryCalculations();
    }

    private void applyViewOnlyMode() {
        dpBillDate.setDisable(true);
        cmbFarmer.setDisable(true);
        txtNotes.setEditable(false);

        if (cmbCommissionPct != null) cmbCommissionPct.setDisable(true);
        if (txtCustomCommissionPct != null) txtCustomCommissionPct.setEditable(false);
        if (cmbItemCategory != null) cmbItemCategory.setDisable(true);

        boxItemEntryBar.setVisible(false);
        boxItemEntryBar.setManaged(false);

        boxExpenseEntryBar.setVisible(false);
        boxExpenseEntryBar.setManaged(false);
        btnStandardDeductions.setVisible(false);
        btnStandardDeductions.setManaged(false);

        btnSaveDraft.setVisible(false);
        btnSaveDraft.setManaged(false);
        btnFinalize.setVisible(false);
        btnFinalize.setManaged(false);

        tblItems.refresh();
        tblExpenses.refresh();
    }

    public void setOnSaveSuccess(Consumer<FarmerBill> callback) {
        this.onSaveSuccess = callback;
    }

    // --- Produce Items Actions ---

    @FXML
    private void handleAddItem() {
        hideError();

        Commodity selectedCrop = cmbItemCommodity.getValue();
        String typedCropText = (cmbItemCommodity.getEditor() != null && cmbItemCommodity.getEditor().getText() != null)
                ? cmbItemCommodity.getEditor().getText().trim() : "";
        if (selectedCrop == null || typedCropText.isBlank()) {
            showError("Please select a commodity for this auction lot.");
            cmbItemCommodity.requestFocus();
            return;
        }

        RateUnit rateUnit = (cmbRateUnit != null && cmbRateUnit.getValue() != null)
                ? cmbRateUnit.getValue() : RateUnit.PER_10_KG;

        String bagsStr = txtItemBags.getText() != null ? txtItemBags.getText().replace(",", "").trim() : "";
        int bags = 0;
        if (!bagsStr.isBlank()) {
            try {
                bags = Integer.parseInt(bagsStr);
                if (bags < 0) {
                    showError("Bags count cannot be negative.");
                    txtItemBags.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                showError("Invalid bags count format. Please enter a whole number.");
                txtItemBags.requestFocus();
                return;
            }
        }
        if (rateUnit == RateUnit.PER_BAG && bags <= 0) {
            showError("Please enter number of Bags / Crates (must be greater than 0 for Per Bag/Crate rate).");
            txtItemBags.requestFocus();
            return;
        }

        String wtStr = txtItemWeight.getText() != null ? txtItemWeight.getText().replace(",", "").trim() : "";
        BigDecimal weight = BigDecimal.ZERO;
        if (!wtStr.isBlank()) {
            try {
                weight = new BigDecimal(wtStr);
                if (weight.compareTo(BigDecimal.ZERO) < 0) {
                    showError("Net weight cannot be negative.");
                    txtItemWeight.requestFocus();
                    return;
                }
            } catch (Exception e) {
                showError("Invalid net weight. Please enter a positive decimal number (e.g. 520.500).");
                txtItemWeight.requestFocus();
                return;
            }
        }
        if (rateUnit != RateUnit.PER_BAG && weight.compareTo(BigDecimal.ZERO) <= 0) {
            showError("Total net weight in KG must be greater than zero.");
            txtItemWeight.requestFocus();
            return;
        }

        String rateStr = txtItemRate.getText() != null ? txtItemRate.getText().replace(",", "").trim() : "";
        BigDecimal rate;
        try {
            rate = new BigDecimal(rateStr);
            if (rate.compareTo(BigDecimal.ZERO) <= 0) {
                showError("Auction rate must be greater than zero.");
                txtItemRate.requestFocus();
                return;
            }
        } catch (Exception e) {
            showError("Invalid auction rate. Please enter a decimal rate (e.g. 150.00).");
            txtItemRate.requestFocus();
            return;
        }

        BillItem item = new BillItem();
        item.setCommodityId(selectedCrop.getId());
        item.setBagCount(bags);
        item.setRateUnit(rateUnit);
        item.setNetWeightKg(weight);
        item.setRatePer10kg(rate);
        item.setCommodityName(selectedCrop.getName());
        item.setCommodityLocalName(selectedCrop.getMarathiName());
        item.setCommodityUnit(selectedCrop.getUnit());

        CommodityCategory selectedCat = cmbItemCategory.getValue();
        if (selectedCat != null) {
            item.setCategoryId(selectedCat.getId());
            item.setCategoryName(selectedCat.getCategoryName());
            item.setCategoryMarathiName(selectedCat.getMarathiName());
        }

        itemsList.add(item);

        // Clear entry inputs cleanly
        txtItemBags.clear();
        txtItemWeight.clear();
        txtItemRate.clear();
        cmbItemCategory.setValue(null);
        cmbItemCommodity.setValue(null);
        if (cmbItemCommodity.getEditor() != null) {
            cmbItemCommodity.getEditor().clear();
        }
        if (cmbRateUnit != null) {
            cmbRateUnit.setValue(RateUnit.PER_10_KG);
        }
        recalculateItemEntryPreview();
        cmbItemCommodity.requestFocus();

        LOGGER.info("Added produce line item: " + item.getCommodityName() + " (" + item.getFormattedLineTotal() + ")");
    }

    // --- Expense Deductions Actions ---

    @FXML
    private void handleAddExpense() {
        hideError();

        ExpenseCategory selectedCat = cmbExpenseCategory.getValue();
        if (selectedCat == null) {
            showError("Please select an expense category for this deduction.");
            cmbExpenseCategory.requestFocus();
            return;
        }
        if (isCommissionExpenseCategory(selectedCat)) {
            showError("Dalal commission is already calculated from the Commission Percentage selector above. Do not add it again as an expense.");
            cmbExpenseCategory.requestFocus();
            return;
        }

        String amtStr = txtExpenseAmount.getText() != null ? txtExpenseAmount.getText().trim() : "";
        BigDecimal amount;
        try {
            amount = new BigDecimal(amtStr);
            if (amount.compareTo(BigDecimal.ZERO) < 0) {
                showError("Deduction amount cannot be negative.");
                txtExpenseAmount.requestFocus();
                return;
            }
        } catch (Exception e) {
            showError("Invalid deduction amount. Please enter a valid decimal number (e.g. 150.00).");
            txtExpenseAmount.requestFocus();
            return;
        }

        String desc = txtExpenseDescription.getText() != null ? txtExpenseDescription.getText().trim() : "";

        BillExpense expense = new BillExpense(selectedCat.getId(), amount, desc);
        expense.setCategoryName(selectedCat.getCategoryName());
        expense.setCategoryMarathiName(selectedCat.getCategoryMarathiName());

        expensesList.add(expense);

        // Clear inputs
        txtExpenseAmount.clear();
        txtExpenseDescription.clear();
        cmbExpenseCategory.requestFocus();

        LOGGER.info("Added expense deduction: " + expense.getCategoryName() + " (" + expense.getFormattedAmount() + ")");
    }

    @FXML
    private void handlePopulateStandardDeductions() {
        hideError();

        // Standard mandi deductions (excluding Adhat/Commission to avoid double deduction)
        List<String> targetNames = List.of("Hamali", "Mapai", "Vehicle Rent", "Vehicle Slip");

        int addedCount = 0;
        for (ExpenseCategory cat : activeCategoriesList) {
            String name = cat != null && cat.getCategoryName() != null ? cat.getCategoryName() : "";
            boolean match = !name.isBlank() && targetNames.stream().anyMatch(t -> name.toLowerCase().contains(t.toLowerCase()));
            if (match) {
                boolean alreadyAdded = expensesList.stream()
                        .anyMatch(e -> Objects.equals(e.getExpenseCategoryId(), cat.getId()));
                if (!alreadyAdded) {
                    BillExpense exp = new BillExpense(cat.getId(), BigDecimal.ZERO, "");
                    exp.setCategoryName(cat.getCategoryName());
                    exp.setCategoryMarathiName(cat.getCategoryMarathiName());
                    expensesList.add(exp);
                    addedCount++;
                }
            }
        }

        if (addedCount == 0) {
            showWarning("Standard deduction categories are already added or not configured.");
        }
    }

    // --- Financial Summary Calculations ---

    private void updateSummaryCalculations() {
        BigDecimal gross = BigDecimal.ZERO;
        int totalBags = 0;
        BigDecimal totalWeight = BigDecimal.ZERO;

        for (BillItem item : itemsList) {
            item.calculateLineTotal();
            gross = gross.add(item.getLineTotal());
            totalBags += item.getBagCount();
            totalWeight = totalWeight.add(item.getNetWeightKg());
        }

        BigDecimal commissionPct = getSelectedCommissionPercentage();
        BigDecimal commissionAmt = calculationService.calculateCommission(gross, commissionPct);

        BigDecimal otherExpenses = BigDecimal.ZERO;
        for (BillExpense exp : expensesList) {
            if (exp.getAmount() != null) {
                otherExpenses = otherExpenses.add(exp.getAmount());
            }
        }

        BigDecimal totalExpenses = otherExpenses.add(commissionAmt);
        BigDecimal netPayable = gross.subtract(totalExpenses).setScale(2, RoundingMode.HALF_UP);

        lblGrossTotal.setText(CurrencyFormatter.format(gross));
        lblProduceDetailsSummary.setText(String.format("%d Lots | %d Bags | %.3f KG", itemsList.size(), totalBags, totalWeight.doubleValue()));

        if (lblCommissionAmount != null) {
            lblCommissionAmount.setText(CurrencyFormatter.format(commissionAmt));
        }
        if (lblCommissionSummary != null) {
            lblCommissionSummary.setText(CurrencyFormatter.format(commissionAmt));
        }
        if (lblCommissionPctSummary != null) {
            lblCommissionPctSummary.setText(commissionPct.stripTrailingZeros().toPlainString() + "% of Gross Sale ONLY");
        }

        lblExpenseTotal.setText("- " + CurrencyFormatter.format(totalExpenses));
        if (lblOtherExpensesSummary != null) {
            lblOtherExpensesSummary.setText(String.format("Expenses: %s (%d items) + Comm: %s",
                    CurrencyFormatter.format(otherExpenses), expensesList.size(), CurrencyFormatter.format(commissionAmt)));
        } else if (lblExpensesCountSummary != null) {
            lblExpensesCountSummary.setText(expensesList.size() + " Deductions applied");
        }

        lblNetPayable.setText(CurrencyFormatter.format(netPayable));

        if (netPayable.compareTo(BigDecimal.ZERO) < 0) {
            lblNetPayable.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
            showWarning("Total deductions (₹ " + totalExpenses + ") exceed gross produce value (₹ " + gross + ")!");
        } else {
            lblNetPayable.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #047857;");
            hideWarning();
        }
    }

    // --- Save as Draft Action ---

    @FXML
    private void handleSaveDraft() {
        hideError();

        Farmer farmer = cmbFarmer.getValue();
        if (farmer == null) {
            showError("Please select a farmer before saving a draft.");
            cmbFarmer.requestFocus();
            return;
        }

        LocalDate date = dpBillDate.getValue();
        if (date == null) {
            showError("Please enter a valid bill date.");
            dpBillDate.requestFocus();
            return;
        }

        try {
            parseValidatedCommissionPercentage();
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
            txtCustomCommissionPct.requestFocus();
            return;
        }

        FarmerBill bill = buildBillFromInputs(farmer, date, "DRAFT");
        ValidationResult draftValidation = BillValidator.validateDraft(bill);
        if (!draftValidation.isValid()) {
            showError(draftValidation.getAllErrorsJoined());
            return;
        }

        btnSaveDraft.setDisable(true);
        btnFinalize.setDisable(true);
        btnCancel.setDisable(true);

        Task<FarmerBill> saveTask = new Task<>() {
            @Override
            protected FarmerBill call() {
                return billingService.saveDraft(bill);
            }

            @Override
            protected void succeeded() {
                btnSaveDraft.setDisable(false);
                btnFinalize.setDisable(false);
                btnCancel.setDisable(false);
                FarmerBill saved = getValue();
                LOGGER.info("Draft bill saved: " + saved.getBillNo());

                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle("Draft Saved");
                alert.setHeaderText("Draft Bill Saved");
                alert.setContentText("Bill #" + saved.getBillNo() + " has been saved as DRAFT.\n" +
                        "Note: Draft bills do not affect farmer account balances until finalized.");
                alert.showAndWait();

                if (onSaveSuccess != null) {
                    onSaveSuccess.accept(saved);
                }
                closeDialog();
            }

            @Override
            protected void failed() {
                btnSaveDraft.setDisable(false);
                btnFinalize.setDisable(false);
                btnCancel.setDisable(false);
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed saving draft bill: " + ex.getMessage(), ex);
                showError(ErrorMessageHelper.toFriendlyMessage(ex, "saving draft bill"));
            }
        };

        Thread t = new Thread(saveTask, "save-draft-bill");
        t.setDaemon(true);
        t.start();
    }

    // --- Finalize Bill Action ---

    @FXML
    private void handleFinalize() {
        hideError();

        Farmer farmer = cmbFarmer.getValue();
        if (farmer == null) {
            showError("Please select an active farmer.");
            cmbFarmer.requestFocus();
            return;
        }

        LocalDate date = dpBillDate.getValue();
        if (date == null) {
            showError("Please select a bill date.");
            dpBillDate.requestFocus();
            return;
        }

        if (itemsList.isEmpty()) {
            showError("At least one commodity auction item is required to finalize the bill.");
            txtItemWeight.requestFocus();
            return;
        }

        try {
            parseValidatedCommissionPercentage();
        } catch (IllegalArgumentException ex) {
            showError(ex.getMessage());
            txtCustomCommissionPct.requestFocus();
            return;
        }

        FarmerBill bill = buildBillFromInputs(farmer, date, "FINALIZED");

        // Validate strictly
        ValidationResult validation = BillValidator.validateForFinalization(bill);
        if (!validation.isValid()) {
            showError(validation.getAllErrorsJoined());
            return;
        }

        // Confirmation Alert
        String confirmMsg = String.format(
                "Are you sure you want to finalize Bill #%s for farmer %s?\n\n" +
                "• Gross Produce Total: %s\n" +
                "• Total Deductions: %s\n" +
                "• Net Payable Amount: %s\n\n" +
                "⚠️ IMPORTANT: Once finalized, this bill becomes permanently locked and will immediately credit the farmer's account balance by %s.",
                bill.getBillNo(), farmer.getName(),
                CurrencyFormatter.format(bill.getGrossTotal()),
                CurrencyFormatter.format(bill.getExpenseTotal()),
                CurrencyFormatter.format(bill.getNetPayable()),
                CurrencyFormatter.format(bill.getNetPayable())
        );

        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Confirm Bill Finalization");
        confirmAlert.setHeaderText("Finalize Farmer Mandi Bill");
        confirmAlert.setContentText(confirmMsg);

        Optional<ButtonType> result = confirmAlert.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) {
            return;
        }

        btnSaveDraft.setDisable(true);
        btnFinalize.setDisable(true);
        btnCancel.setDisable(true);

        Task<FarmerBill> finalizeTask = new Task<>() {
            @Override
            protected FarmerBill call() {
                return billingService.finalizeBill(bill);
            }

            @Override
            protected void succeeded() {
                btnSaveDraft.setDisable(false);
                btnFinalize.setDisable(false);
                btnCancel.setDisable(false);
                FarmerBill finalized = getValue();
                LOGGER.info("Bill finalized successfully: " + finalized.getBillNo());

                Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
                successAlert.setTitle("Bill Finalized");
                successAlert.setHeaderText("Bill Finalized Successfully");
                successAlert.setContentText("Bill #" + finalized.getBillNo() + " for ₹ " +
                        finalized.getFormattedNetPayable() + " has been finalized and recorded.\n" +
                        "The farmer's payable balance and account ledger have been updated.");
                successAlert.showAndWait();

                if (onSaveSuccess != null) {
                    onSaveSuccess.accept(finalized);
                }
                closeDialog();
            }

            @Override
            protected void failed() {
                btnSaveDraft.setDisable(false);
                btnFinalize.setDisable(false);
                btnCancel.setDisable(false);
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed finalizing bill: " + ex.getMessage(), ex);
                showError(ErrorMessageHelper.toFriendlyMessage(ex, "finalizing farmer bill"));
            }
        };

        Thread t = new Thread(finalizeTask, "finalize-bill");
        t.setDaemon(true);
        t.start();
    }

    private FarmerBill buildBillFromInputs(Farmer farmer, LocalDate date, String status) {
        FarmerBill bill = new FarmerBill();
        if (currentBill != null && currentBill.getId() != null) {
            bill.setId(currentBill.getId());
            bill.setBillNo(currentBill.getBillNo());
        } else {
            String bNo = txtBillNo.getText() != null ? txtBillNo.getText().trim() : "";
            bill.setBillNo(bNo);
        }

        bill.setFarmerId(farmer.getId());
        bill.setFarmerName(farmer.getName());
        bill.setFarmerMobile(farmer.getMobile());
        bill.setFarmerVillage(farmer.getVillage());
        bill.setBillDate(date);
        bill.setStatus(status);
        bill.setNotes(txtNotes.getText() != null ? txtNotes.getText().trim() : "");

        bill.setItems(new ArrayList<>(itemsList));
        bill.setExpenses(new ArrayList<>(expensesList));

        BigDecimal gross = BigDecimal.ZERO;
        for (BillItem item : itemsList) {
            item.calculateLineTotal();
            gross = gross.add(item.getLineTotal());
        }
        BigDecimal commissionPct = getSelectedCommissionPercentage();
        BigDecimal commissionAmt = calculationService.calculateCommission(gross, commissionPct);

        bill.setGrossTotal(gross);
        bill.setCommissionPercentage(commissionPct);
        bill.setCommissionAmount(commissionAmt);

        calculationService.recalculateBill(bill);
        return bill;
    }

    @FXML
    private void handlePrintBill() {
        if (currentBill == null || isPdfBusy) return;

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Farmer Mandi Bill PDF");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Documents (*.pdf)", "*.pdf"));
        String safeBillNo = currentBill.getBillNo() != null ? currentBill.getBillNo().replaceAll("[^a-zA-Z0-9_-]", "_") : "Bill";
        fileChooser.setInitialFileName("MandiBill_" + safeBillNo + ".pdf");

        Window window = (btnCancel != null && btnCancel.getScene() != null) ? btnCancel.getScene().getWindow() : null;
        File destinationFile = fileChooser.showSaveDialog(window);
        if (destinationFile == null) {
            return;
        }

        setPdfButtonsBusy(true);
        final FarmerBill snapshotBill = currentBill;
        final List<BillItem> fallbackItems = new ArrayList<>(itemsList);
        final List<BillExpense> fallbackExpenses = new ArrayList<>(expensesList);

        Task<File> pdfTask = new Task<>() {
            @Override
            protected File call() {
                FarmerBill fullBill = snapshotBill;
                if (snapshotBill.getId() != null) {
                    fullBill = billingService.getBillById(snapshotBill.getId()).orElse(snapshotBill);
                }
                if (fullBill.getItems() == null || fullBill.getItems().isEmpty()) {
                    fullBill.setItems(fallbackItems);
                }
                if (fullBill.getExpenses() == null || fullBill.getExpenses().isEmpty()) {
                    fullBill.setExpenses(fallbackExpenses);
                }
                PdfReportService.getInstance().exportFarmerBillPdf(fullBill, destinationFile);
                return destinationFile;
            }
        };

        pdfTask.setOnSucceeded(e -> {
            setPdfButtonsBusy(false);
            File out = pdfTask.getValue();
            showAlert(Alert.AlertType.INFORMATION, "PDF Generated",
                    "Farmer mandi bill PDF saved successfully to:\n" + out.getAbsolutePath());
            PdfReportService.getInstance().openPdf(out);
        });

        pdfTask.setOnFailed(e -> {
            setPdfButtonsBusy(false);
            Throwable ex = pdfTask.getException();
            LOGGER.log(Level.SEVERE, "Failed saving farmer bill PDF", ex);
            showAlert(Alert.AlertType.ERROR, "PDF Error", ErrorMessageHelper.toFriendlyMessage(ex, "generating the bill PDF"));
        });

        Thread t = new Thread(pdfTask, "export-bill-pdf");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleDirectPrint() {
        if (currentBill == null || isPdfBusy) return;

        setPdfButtonsBusy(true);
        final FarmerBill snapshotBill = currentBill;
        final List<BillItem> fallbackItems = new ArrayList<>(itemsList);
        final List<BillExpense> fallbackExpenses = new ArrayList<>(expensesList);

        Task<File> printTask = new Task<>() {
            @Override
            protected File call() throws Exception {
                FarmerBill fullBill = snapshotBill;
                if (snapshotBill.getId() != null) {
                    fullBill = billingService.getBillById(snapshotBill.getId()).orElse(snapshotBill);
                }
                if (fullBill.getItems() == null || fullBill.getItems().isEmpty()) {
                    fullBill.setItems(fallbackItems);
                }
                if (fullBill.getExpenses() == null || fullBill.getExpenses().isEmpty()) {
                    fullBill.setExpenses(fallbackExpenses);
                }
                String safeBillNo = fullBill.getBillNo() != null ? fullBill.getBillNo().replaceAll("[^a-zA-Z0-9_-]", "_") : "Bill";
                File tempFile = java.nio.file.Files.createTempFile("MandiBill_" + safeBillNo + "_", ".pdf").toFile();
                tempFile.deleteOnExit();
                PdfReportService.getInstance().exportFarmerBillPdf(fullBill, tempFile);
                PdfReportService.getInstance().printPdf(tempFile);
                return tempFile;
            }
        };

        printTask.setOnSucceeded(e -> setPdfButtonsBusy(false));
        printTask.setOnFailed(e -> {
            setPdfButtonsBusy(false);
            Throwable ex = printTask.getException();
            LOGGER.log(Level.SEVERE, "Failed printing farmer bill", ex);
            showAlert(Alert.AlertType.ERROR, "Print Error", ErrorMessageHelper.toFriendlyMessage(ex, "printing the farmer bill"));
        });

        Thread t = new Thread(printTask, "print-bill-pdf");
        t.setDaemon(true);
        t.start();
    }

    private void setPdfButtonsBusy(boolean busy) {
        this.isPdfBusy = busy;
        if (btnPrintBill != null) btnPrintBill.setDisable(busy);
        if (btnDirectPrint != null) btnDirectPrint.setDisable(busy);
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

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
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

    private void showWarning(String msg) {
        lblWarningMessage.setText(msg);
        bannerWarning.setVisible(true);
        bannerWarning.setManaged(true);
    }

    private void hideWarning() {
        bannerWarning.setVisible(false);
        bannerWarning.setManaged(false);
    }
}

