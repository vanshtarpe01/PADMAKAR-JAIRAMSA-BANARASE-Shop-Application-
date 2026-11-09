package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.*;
import com.bajimandi.pjb.service.pdf.PdfReportService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import com.bajimandi.pjb.validation.BillValidator;
import com.bajimandi.pjb.validation.ValidationResult;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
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
import java.time.format.DateTimeFormatter;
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
    @FXML private HBox boxItemEntryBar;
    @FXML private ComboBox<Commodity> cmbItemCommodity;
    @FXML private TextField txtItemBags;
    @FXML private TextField txtItemWeight;
    @FXML private TextField txtItemRate;
    @FXML private Label lblItemLineTotalPreview;
    @FXML private Button btnAddItem;

    @FXML private TableView<BillItem> tblItems;
    @FXML private TableColumn<BillItem, String> colItemCommodity;
    @FXML private TableColumn<BillItem, Integer> colItemBags;
    @FXML private TableColumn<BillItem, String> colItemWeight;
    @FXML private TableColumn<BillItem, String> colItemRate;
    @FXML private TableColumn<BillItem, String> colItemLineTotal;
    @FXML private TableColumn<BillItem, Void> colItemAction;

    // --- Expense Deductions Controls ---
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
    @FXML private Label lblExpenseTotal;
    @FXML private Label lblExpensesCountSummary;
    @FXML private Label lblNetPayable;

    // --- Footer Controls ---
    @FXML private Label lblAuditInfo;
    @FXML private Button btnPrintBill;
    @FXML private Button btnCancel;
    @FXML private Button btnSaveDraft;
    @FXML private Button btnFinalize;

    // --- Services ---
    private final FarmerBillingService billingService = new FarmerBillingService();
    private final FarmerService farmerService = new FarmerService();
    private final CommodityService commodityService = new CommodityService();
    private final ExpenseCategoryService expenseCategoryService = new ExpenseCategoryService();
    private final BillCalculationService calculationService = new BillCalculationService();

    // --- State ---
    private FarmerBill currentBill;
    private boolean isViewOnly = false;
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
        setupExpenseCategoryDropdown();
        setupItemsTable();
        setupExpensesTable();
        setupItemEntryLiveCalculations();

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
                // If creating new bill and date changes, preview bill number for that month
                if (newVal != null) {
                    txtBillNo.setText(billingService.generateNextBillNumber(newVal));
                }
            }
        });
    }

    private void setupFarmerDropdown() {
        cmbFarmer.setItems(activeFarmersList);
        cmbFarmer.setConverter(new StringConverter<>() {
            @Override
            public String toString(Farmer f) {
                if (f == null) return "";
                String village = (f.getVillage() != null && !f.getVillage().isBlank()) ? " (" + f.getVillage() + ")" : "";
                return f.getName() + village + " [" + f.getFormattedCode() + "]";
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
                String balance = newF.getFormattedOutstandingBalance();
                lblFarmerInfo.setText(String.format("Village: %s | Mobile: %s | Current Outstanding: %s", village, mobile, balance));
            } else {
                lblFarmerInfo.setText("No farmer selected");
            }
        });
    }

    private void setupCommodityDropdown() {
        cmbItemCommodity.setItems(activeCommoditiesList);
        cmbItemCommodity.setConverter(new StringConverter<>() {
            @Override
            public String toString(Commodity c) {
                if (c == null) return "";
                String marathi = (c.getMarathiName() != null && !c.getMarathiName().isBlank()) ? " (" + c.getMarathiName() + ")" : "";
                return c.getName() + marathi + " [" + c.getUnit() + "]";
            }

            @Override
            public Commodity fromString(String string) {
                return null;
            }
        });
    }

    private void setupExpenseCategoryDropdown() {
        cmbExpenseCategory.setItems(activeCategoriesList);
        cmbExpenseCategory.setConverter(new StringConverter<>() {
            @Override
            public String toString(ExpenseCategory ec) {
                if (ec == null) return "";
                String marathi = (ec.getCategoryMarathiName() != null && !ec.getCategoryMarathiName().isBlank()) ? " (" + ec.getCategoryMarathiName() + ")" : "";
                return ec.getCategoryName() + marathi;
            }

            @Override
            public ExpenseCategory fromString(String string) {
                return null;
            }
        });
    }

    private void setupItemsTable() {
        colItemCommodity.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getCommodityName() != null ? data.getValue().getCommodityName() : ""));

        colItemBags.setCellValueFactory(new PropertyValueFactory<>("bagCount"));

        colItemWeight.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(String.format("%.3f KG", data.getValue().getNetWeightKg().doubleValue())));

        colItemRate.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(CurrencyFormatter.format(data.getValue().getRatePer10kg())));

        colItemLineTotal.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getFormattedLineTotal()));

        colItemAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnRemove = new Button("✕");
            {
                btnRemove.setStyle("-fx-background-color: transparent; -fx-text-fill: #ef4444; -fx-cursor: hand; -fx-font-weight: bold; -fx-font-size: 13px;");
                btnRemove.setTooltip(new Tooltip("Remove this commodity item"));
                btnRemove.setOnAction(e -> {
                    if (!isViewOnly) {
                        BillItem item = getTableView().getItems().get(getIndex());
                        itemsList.remove(item);
                    }
                });
            }

            @Override
            protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || isViewOnly) {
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

        colExpenseAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnRemove = new Button("✕");
            {
                btnRemove.setStyle("-fx-background-color: transparent; -fx-text-fill: #ef4444; -fx-cursor: hand; -fx-font-weight: bold; -fx-font-size: 13px;");
                btnRemove.setTooltip(new Tooltip("Remove this deduction"));
                btnRemove.setOnAction(e -> {
                    if (!isViewOnly) {
                        BillExpense expense = getTableView().getItems().get(getIndex());
                        expensesList.remove(expense);
                    }
                });
            }

            @Override
            protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || isViewOnly) {
                    setGraphic(null);
                } else {
                    setGraphic(btnRemove);
                }
            }
        });

        tblExpenses.setItems(expensesList);
    }

    private void setupItemEntryLiveCalculations() {
        javafx.beans.value.ChangeListener<String> listener = (obs, oldVal, newVal) -> {
            hideError();
            recalculateItemEntryPreview();
        };

        txtItemWeight.textProperty().addListener(listener);
        txtItemRate.textProperty().addListener(listener);
    }

    private void recalculateItemEntryPreview() {
        try {
            String wtStr = txtItemWeight.getText() != null ? txtItemWeight.getText().trim() : "";
            String rateStr = txtItemRate.getText() != null ? txtItemRate.getText().trim() : "";

            if (!wtStr.isBlank() && !rateStr.isBlank()) {
                BigDecimal weight = new BigDecimal(wtStr);
                BigDecimal rate = new BigDecimal(rateStr);
                if (weight.compareTo(BigDecimal.ZERO) > 0 && rate.compareTo(BigDecimal.ZERO) >= 0) {
                    BigDecimal lineTotal = calculationService.calculateLineTotal(weight, rate);
                    lblItemLineTotalPreview.setText(CurrencyFormatter.format(lineTotal));
                    return;
                }
            }
        } catch (NumberFormatException ignored) {
            // Ignore format exception during live typing
        }
        lblItemLineTotalPreview.setText("₹ 0.00");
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
                activeCategoriesList.setAll(categories);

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
            lblDialogTitle.setText("New Farmer Bill (Patti) / नवीन शेतकरी पट्टी");
            lblDialogSubtitle.setText("Create daily auction bill with commodity entries and deductions");
            lblStatusBadge.setText("NEW / DRAFT");
            lblStatusBadge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 5px 14px; -fx-background-radius: 12px; -fx-border-color: #fde68a; -fx-border-radius: 12px;");

            dpBillDate.setValue(LocalDate.now());
            txtBillNo.setText(billingService.generateNextBillNumber(LocalDate.now()));
            itemsList.clear();
            expensesList.clear();

            btnPrintBill.setVisible(false);
            btnPrintBill.setManaged(false);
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
                lblDialogTitle.setText("Finalized Farmer Bill (पक्की पट्टी) #" + bill.getBillNo());
                lblDialogSubtitle.setText("Finalized mandi bill — Account credited and permanently locked");
                lblStatusBadge.setText("FINALIZED ✓");
                lblStatusBadge.setStyle("-fx-background-color: #d1fae5; -fx-text-fill: #065f46; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 5px 14px; -fx-background-radius: 12px; -fx-border-color: #a7f3d0; -fx-border-radius: 12px;");

                applyViewOnlyMode();
                btnPrintBill.setVisible(true);
                btnPrintBill.setManaged(true);

                if (bill.getFinalizedAt() != null) {
                    lblAuditInfo.setText("Finalized on: " + DateTimeUtil.format(bill.getFinalizedAt()));
                }

            } else if (bill.isCancelled()) {
                lblDialogTitle.setText("Cancelled Farmer Bill (रद्द पावती) #" + bill.getBillNo());
                lblDialogSubtitle.setText("Cancelled bill — Excluded from financial balances and farmer ledger");
                lblStatusBadge.setText("CANCELLED ✕");
                lblStatusBadge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #991b1b; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 5px 14px; -fx-background-radius: 12px; -fx-border-color: #fca5a5; -fx-border-radius: 12px;");

                applyViewOnlyMode();
                btnPrintBill.setVisible(false);
                btnPrintBill.setManaged(false);

            } else {
                // Draft Mode
                lblDialogTitle.setText("Edit Draft Bill (कच्ची पट्टी) #" + bill.getBillNo());
                lblDialogSubtitle.setText("Modify auction produce items, expenses, or finalize into permanent record");
                lblStatusBadge.setText("DRAFT");
                lblStatusBadge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-font-size: 12px; -fx-padding: 5px 14px; -fx-background-radius: 12px; -fx-border-color: #fde68a; -fx-border-radius: 12px;");

                btnPrintBill.setVisible(false);
                btnPrintBill.setManaged(false);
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
        if (selectedCrop == null) {
            showError("Please select a commodity for this auction lot.");
            cmbItemCommodity.requestFocus();
            return;
        }

        String bagsStr = txtItemBags.getText() != null ? txtItemBags.getText().trim() : "";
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

        String wtStr = txtItemWeight.getText() != null ? txtItemWeight.getText().trim() : "";
        BigDecimal weight;
        try {
            weight = new BigDecimal(wtStr);
            if (weight.compareTo(BigDecimal.ZERO) <= 0) {
                showError("Net weight in KG must be greater than zero.");
                txtItemWeight.requestFocus();
                return;
            }
        } catch (Exception e) {
            showError("Invalid net weight. Please enter a positive decimal number (e.g. 520.500).");
            txtItemWeight.requestFocus();
            return;
        }

        String rateStr = txtItemRate.getText() != null ? txtItemRate.getText().trim() : "";
        BigDecimal rate;
        try {
            rate = new BigDecimal(rateStr);
            if (rate.compareTo(BigDecimal.ZERO) < 0) {
                showError("Auction rate per 10 KG cannot be negative.");
                txtItemRate.requestFocus();
                return;
            }
        } catch (Exception e) {
            showError("Invalid auction rate. Please enter a decimal rate (e.g. 450.00).");
            txtItemRate.requestFocus();
            return;
        }

        BillItem item = new BillItem(selectedCrop.getId(), bags, weight, rate);
        item.setCommodityName(selectedCrop.getName());
        item.setCommodityLocalName(selectedCrop.getMarathiName());
        item.setCommodityUnit(selectedCrop.getUnit());

        itemsList.add(item);

        // Clear entry inputs
        txtItemBags.clear();
        txtItemWeight.clear();
        txtItemRate.clear();
        lblItemLineTotalPreview.setText("₹ 0.00");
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

        // Standard mandi categories to prepopulate if present
        List<String> targetNames = List.of("Hamali", "Mapai", "Vehicle Slip", "Adhat Charges", "Commission");

        int addedCount = 0;
        for (ExpenseCategory cat : activeCategoriesList) {
            String name = cat.getCategoryName();
            boolean match = targetNames.stream().anyMatch(t -> name.toLowerCase().contains(t.toLowerCase()));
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

        BigDecimal expenses = BigDecimal.ZERO;
        for (BillExpense exp : expensesList) {
            if (exp.getAmount() != null) {
                expenses = expenses.add(exp.getAmount());
            }
        }

        BigDecimal netPayable = gross.subtract(expenses).setScale(2, RoundingMode.HALF_UP);

        lblGrossTotal.setText(CurrencyFormatter.format(gross));
        lblProduceDetailsSummary.setText(String.format("%d Lots | %d Bags | %.3f KG", itemsList.size(), totalBags, totalWeight.doubleValue()));

        lblExpenseTotal.setText("- " + CurrencyFormatter.format(expenses));
        lblExpensesCountSummary.setText(expensesList.size() + " Deductions applied");

        lblNetPayable.setText(CurrencyFormatter.format(netPayable));

        if (netPayable.compareTo(BigDecimal.ZERO) < 0) {
            lblNetPayable.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #dc2626;");
            showWarning("Total deductions (₹ " + expenses + ") exceed gross produce value (₹ " + gross + ")!");
        } else {
            lblNetPayable.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #047857;");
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

        FarmerBill bill = buildBillFromInputs(farmer, date, "DRAFT");

        btnSaveDraft.setDisable(true);
        btnFinalize.setDisable(true);

        Task<FarmerBill> saveTask = new Task<>() {
            @Override
            protected FarmerBill call() {
                return billingService.saveDraft(bill);
            }

            @Override
            protected void succeeded() {
                btnSaveDraft.setDisable(false);
                btnFinalize.setDisable(false);
                FarmerBill saved = getValue();
                LOGGER.info("Draft bill saved: " + saved.getBillNo());

                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle("Draft Saved");
                alert.setHeaderText("Draft Bill Saved (कच्ची पट्टी सेव्ह झाली)");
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
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed saving draft bill: " + ex.getMessage(), ex);
                showError("Unable to save draft: " + ex.getMessage());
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
        confirmAlert.setHeaderText("Finalize Farmer Mandi Bill (पक्की पट्टी)");
        confirmAlert.setContentText(confirmMsg);

        Optional<ButtonType> result = confirmAlert.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) {
            return;
        }

        btnSaveDraft.setDisable(true);
        btnFinalize.setDisable(true);

        Task<FarmerBill> finalizeTask = new Task<>() {
            @Override
            protected FarmerBill call() {
                return billingService.finalizeBill(bill);
            }

            @Override
            protected void succeeded() {
                btnSaveDraft.setDisable(false);
                btnFinalize.setDisable(false);
                FarmerBill finalized = getValue();
                LOGGER.info("Bill finalized successfully: " + finalized.getBillNo());

                Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
                successAlert.setTitle("Bill Finalized");
                successAlert.setHeaderText("Bill Finalized Successfully (पक्की पट्टी तयार झाली)");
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
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed finalizing bill: " + ex.getMessage(), ex);
                showError("Unable to finalize bill: " + ex.getMessage());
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

        calculationService.recalculateBill(bill);
        return bill;
    }

    @FXML
    private void handlePrintBill() {
        if (currentBill == null) return;
        try {
            FarmerBill fullBill = currentBill;
            if (currentBill.getId() != null) {
                fullBill = billingService.getBillById(currentBill.getId()).orElse(currentBill);
            }
            if (fullBill.getItems() == null || fullBill.getItems().isEmpty()) {
                fullBill.setItems(new ArrayList<>(itemsList));
            }
            if (fullBill.getExpenses() == null || fullBill.getExpenses().isEmpty()) {
                fullBill.setExpenses(new ArrayList<>(expensesList));
            }

            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Save Farmer Mandi Bill PDF");
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Documents (*.pdf)", "*.pdf"));
            String safeBillNo = fullBill.getBillNo() != null ? fullBill.getBillNo().replaceAll("[^a-zA-Z0-9_-]", "_") : "Bill";
            fileChooser.setInitialFileName("MandiBill_" + safeBillNo + ".pdf");

            Window window = (btnCancel != null && btnCancel.getScene() != null) ? btnCancel.getScene().getWindow() : null;
            File file = fileChooser.showSaveDialog(window);
            if (file != null) {
                PdfReportService.getInstance().exportFarmerBillPdf(fullBill, file);
                showAlert(Alert.AlertType.INFORMATION, "PDF Generated",
                        "Farmer mandi bill PDF saved successfully to:\n" + file.getAbsolutePath());
                PdfReportService.getInstance().openPdf(file);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed printing farmer bill: " + e.getMessage(), e);
            showAlert(Alert.AlertType.ERROR, "Print Error", "Failed generating farmer bill PDF: " + e.getMessage());
        }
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

