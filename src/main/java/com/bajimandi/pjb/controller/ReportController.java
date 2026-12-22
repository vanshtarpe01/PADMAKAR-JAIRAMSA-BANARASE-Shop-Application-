package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.model.report.*;
import com.bajimandi.pjb.service.ReportService;
import com.bajimandi.pjb.service.pdf.PdfReportService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import com.bajimandi.pjb.util.SearchableComboBoxSupport;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Reports and Business Intelligence screen.
 * Handles unified reporting across Farmer accounts, Customer Udhari ledgers,
 * Business Summaries, and Mandi Commodity trades with asynchronous loading,
 * interactive table columns, KPI summaries, and PDF export.
 */
public class ReportController {

    private static final Logger LOGGER = Logger.getLogger(ReportController.class.getName());

    public enum ReportKind {
        // Farmer Reports
        FARMER_OUTSTANDING("Farmer Outstanding Report", "FARMER"),
        FARMER_STATEMENT("Farmer Account Statement", "FARMER"),
        FARMER_SALES("Farmer Sales Register (Bills)", "FARMER"),
        FARMER_PAYMENTS("Farmer Payments Register", "FARMER"),

        // Customer Udhari Reports
        CUSTOMER_OUTSTANDING("Customer Outstanding (Udhari)", "CUSTOMER"),
        CUSTOMER_STATEMENT("Customer Statement (Internal)", "CUSTOMER"),
        INVOICE_OUTSTANDING("Invoice-wise Outstanding", "CUSTOMER"),
        CUSTOMER_COLLECTIONS("Customer Collections Register", "CUSTOMER"),

        // Business Summary
        DAILY_SUMMARY("Daily Business Summary", "BUSINESS"),
        MONTHLY_SUMMARY("Monthly Business Summary", "BUSINESS"),

        // Commodity Reports
        COMMODITY_SUMMARY("Commodity Trade & Arrival", "COMMODITY");

        private final String title;
        private final String category;

        ReportKind(String title, String category) {
            this.title = title;
            this.category = category;
        }

        public String getTitle() {
            return title;
        }

        public String getCategory() {
            return category;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    // --- FXML Category Toggle Buttons ---
    @FXML private ToggleButton tglFarmerReports;
    @FXML private ToggleButton tglCustomerReports;
    @FXML private ToggleButton tglBusinessSummary;
    @FXML private ToggleButton tglCommodityReports;
    private final ToggleGroup categoryGroup = new ToggleGroup();

    // --- FXML Filter Controls ---
    @FXML private ComboBox<ReportKind> cmbReportType;
    @FXML private ComboBox<String> cmbDatePreset;
    @FXML private DatePicker dpFromDate;
    @FXML private DatePicker dpToDate;
    @FXML private Label lblEntity;
    @FXML private ComboBox<Object> cmbEntity;
    @FXML private Label lblStatusFilter;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;

    // --- FXML Action Buttons ---
    @FXML private Button btnGenerateReport;
    @FXML private Button btnExportPdf;
    @FXML private Button btnPrint;
    @FXML private Button btnResetFilters;

    // --- FXML KPI Summary Cards ---
    @FXML private Label lblKpiIcon1;
    @FXML private Label lblKpiTitle1;
    @FXML private Label lblKpiValue1;
    @FXML private Label lblKpiSub1;

    @FXML private Label lblKpiIcon2;
    @FXML private Label lblKpiTitle2;
    @FXML private Label lblKpiValue2;
    @FXML private Label lblKpiSub2;

    @FXML private Label lblKpiIcon3;
    @FXML private Label lblKpiTitle3;
    @FXML private Label lblKpiValue3;
    @FXML private Label lblKpiSub3;

    @FXML private Label lblKpiIcon4;
    @FXML private Label lblKpiTitle4;
    @FXML private Label lblKpiValue4;
    @FXML private Label lblKpiSub4;

    // --- FXML Table & State Containers ---
    @FXML private TableView<Object> tblReport;
    @FXML private VBox boxLoading;
    @FXML private Label lblStatus;

    // --- Services & State ---
    private final ReportService reportService = ReportService.getInstance();
    private final PdfReportService pdfReportService = PdfReportService.getInstance();

    private List<Farmer> activeFarmers = new ArrayList<>();
    private List<Customer> activeCustomers = new ArrayList<>();
    private List<Commodity> activeCommodities = new ArrayList<>();

    private final ObservableList<Object> rawReportData = FXCollections.observableArrayList();
    private FilteredList<Object> filteredReportData;

    // Cached current report results for export
    private Object currentReportContainer;
    private ReportKind currentActiveReportKind = ReportKind.FARMER_OUTSTANDING;
    private LocalDate generatedFromDate;
    private LocalDate generatedToDate;
    private String generatedFilterDescription = "All Records";
    private BusinessSummaryReport generatedBusinessSummary;
    private boolean isExportBusy = false;
    private final java.util.concurrent.atomic.AtomicLong reportGenSeq = new java.util.concurrent.atomic.AtomicLong(0);

    @FXML
    public void initialize() {
        initCategoryToggles();
        initReportTypeListener();
        initDatePresets();
        initStatusFilter();
        initEntityComboBox();
        initSearch();
        loadMasterDataAsync();

        // Initial category: Farmer
        selectCategory("FARMER");
        applyDatePreset("This Month");

        btnExportPdf.setDisable(true);
        btnPrint.setDisable(true);
    }

    public void refreshOnShow() {
        loadMasterDataAsync();
    }

    private void initReportTypeListener() {
        cmbReportType.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                onReportTypeChanged(newVal);
            }
        });
    }

    private void initCategoryToggles() {
        tglFarmerReports.setToggleGroup(categoryGroup);
        tglCustomerReports.setToggleGroup(categoryGroup);
        tglBusinessSummary.setToggleGroup(categoryGroup);
        tglCommodityReports.setToggleGroup(categoryGroup);

        categoryGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) {
                if (oldVal != null) oldVal.setSelected(true);
                return;
            }
            if (newVal == tglFarmerReports) {
                selectCategory("FARMER");
            } else if (newVal == tglCustomerReports) {
                selectCategory("CUSTOMER");
            } else if (newVal == tglBusinessSummary) {
                selectCategory("BUSINESS");
            } else if (newVal == tglCommodityReports) {
                selectCategory("COMMODITY");
            }
        });
    }

    private void selectCategory(String category) {
        List<ReportKind> kinds = new ArrayList<>();
        for (ReportKind rk : ReportKind.values()) {
            if (rk.getCategory().equalsIgnoreCase(category)) {
                kinds.add(rk);
            }
        }
        cmbReportType.setItems(FXCollections.observableArrayList(kinds));
        if (!kinds.isEmpty()) {
            cmbReportType.getSelectionModel().selectFirst();
            onReportTypeChanged(kinds.get(0));
        }
    }

    private void onReportTypeChanged(ReportKind kind) {
        currentActiveReportKind = kind;
        updateFilterVisibility(kind);
        clearResults();
    }

    private void updateFilterVisibility(ReportKind kind) {
        boolean isFarmer = "FARMER".equals(kind.getCategory());
        boolean isCustomer = "CUSTOMER".equals(kind.getCategory());
        boolean isBusiness = "BUSINESS".equals(kind.getCategory());
        boolean isCommodity = "COMMODITY".equals(kind.getCategory());

        // Status filter only for INVOICE_OUTSTANDING
        boolean showStatus = (kind == ReportKind.INVOICE_OUTSTANDING);
        lblStatusFilter.setVisible(showStatus);
        lblStatusFilter.setManaged(showStatus);
        cmbStatusFilter.setVisible(showStatus);
        cmbStatusFilter.setManaged(showStatus);

        // Entity filter
        if (kind == ReportKind.FARMER_STATEMENT) {
            lblEntity.setVisible(true);
            lblEntity.setManaged(true);
            cmbEntity.setVisible(true);
            cmbEntity.setManaged(true);
            lblEntity.setText("Farmer (Required):");
            cmbEntity.setPromptText("Select Farmer");
            populateEntityDropdown(activeFarmers, "All Farmers");
        } else if (kind == ReportKind.FARMER_SALES || kind == ReportKind.FARMER_PAYMENTS) {
            lblEntity.setVisible(true);
            lblEntity.setManaged(true);
            cmbEntity.setVisible(true);
            cmbEntity.setManaged(true);
            lblEntity.setText("Farmer:");
            cmbEntity.setPromptText("All Farmers");
            populateEntityDropdown(activeFarmers, "All Farmers");
        } else if (kind == ReportKind.CUSTOMER_STATEMENT) {
            lblEntity.setVisible(true);
            lblEntity.setManaged(true);
            cmbEntity.setVisible(true);
            cmbEntity.setManaged(true);
            lblEntity.setText("Customer (Required):");
            cmbEntity.setPromptText("Select Customer");
            populateEntityDropdown(activeCustomers, "All Customers");
        } else if (kind == ReportKind.INVOICE_OUTSTANDING || kind == ReportKind.CUSTOMER_COLLECTIONS) {
            lblEntity.setVisible(true);
            lblEntity.setManaged(true);
            cmbEntity.setVisible(true);
            cmbEntity.setManaged(true);
            lblEntity.setText("Customer:");
            cmbEntity.setPromptText("All Customers");
            populateEntityDropdown(activeCustomers, "All Customers");
        } else if (kind == ReportKind.COMMODITY_SUMMARY) {
            lblEntity.setVisible(true);
            lblEntity.setManaged(true);
            cmbEntity.setVisible(true);
            cmbEntity.setManaged(true);
            lblEntity.setText("Commodity:");
            cmbEntity.setPromptText("All Commodities");
            populateEntityDropdown(activeCommodities, "All Commodities");
        } else {
            // Outstanding point-in-time reports or business summaries
            lblEntity.setVisible(false);
            lblEntity.setManaged(false);
            cmbEntity.setVisible(false);
            cmbEntity.setManaged(false);
        }

        // Date pickers not needed for point-in-time outstanding reports
        boolean isPointInTime = (kind == ReportKind.FARMER_OUTSTANDING || kind == ReportKind.CUSTOMER_OUTSTANDING);
        cmbDatePreset.setDisable(isPointInTime);
        dpFromDate.setDisable(isPointInTime);
        dpToDate.setDisable(isPointInTime);
    }

    private String getFinancialYearLabel() {
        LocalDate today = LocalDate.now();
        int fyStart = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        return String.format("Financial Year (%d-%02d)", fyStart, (fyStart + 1) % 100);
    }

    private void initDatePresets() {
        String fyLabel = getFinancialYearLabel();
        cmbDatePreset.setItems(FXCollections.observableArrayList(
                "This Month",
                "Last Month",
                fyLabel,
                "Last 30 Days",
                "Today",
                "Custom Range"
        ));
        cmbDatePreset.setValue("This Month");
        cmbDatePreset.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !"Custom Range".equals(newVal)) {
                applyDatePreset(newVal);
            }
        });
    }

    private void applyDatePreset(String preset) {
        LocalDate today = LocalDate.now();
        if ("This Month".equals(preset)) {
            dpFromDate.setValue(today.withDayOfMonth(1));
            dpToDate.setValue(today);
        } else if ("Last Month".equals(preset)) {
            LocalDate prevMonth = today.minusMonths(1);
            dpFromDate.setValue(prevMonth.withDayOfMonth(1));
            dpToDate.setValue(prevMonth.withDayOfMonth(prevMonth.lengthOfMonth()));
        } else if (preset != null && preset.startsWith("Financial Year")) {
            int startYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
            dpFromDate.setValue(LocalDate.of(startYear, 4, 1));
            dpToDate.setValue(today);
        } else if ("Last 30 Days".equals(preset)) {
            dpFromDate.setValue(today.minusDays(30));
            dpToDate.setValue(today);
        } else if ("Today".equals(preset)) {
            dpFromDate.setValue(today);
            dpToDate.setValue(today);
        }
    }

    private void initStatusFilter() {
        cmbStatusFilter.setItems(FXCollections.observableArrayList(
                "ALL",
                "UNPAID",
                "PARTIALLY_PAID",
                "PAID"
        ));
        cmbStatusFilter.getSelectionModel().selectFirst();
    }

    private final ObservableList<Object> entityItems = FXCollections.observableArrayList();

    private void initEntityComboBox() {
        SearchableComboBoxSupport.install(
                cmbEntity,
                entityItems,
                object -> {
                    if (object instanceof String) return (String) object;
                    if (object instanceof Farmer) {
                        Farmer f = (Farmer) object;
                        return String.format("%s (%s)", f.getFarmerName(), f.getVillage() != null ? f.getVillage() : "Mandi");
                    }
                    if (object instanceof Customer) {
                        Customer c = (Customer) object;
                        return String.format("%s (%s)", c.getCustomerName(), c.getBusinessName() != null ? c.getBusinessName() : "Retail");
                    }
                    if (object instanceof Commodity) {
                        Commodity cm = (Commodity) object;
                        return cm.getDisplayName();
                    }
                    return object.toString();
                },
                object -> {
                    if (object instanceof String) return (String) object;
                    if (object instanceof Farmer) {
                        Farmer f = (Farmer) object;
                        return (f.getFarmerName() != null ? f.getFarmerName() : "") + " " + (f.getVillage() != null ? f.getVillage() : "");
                    }
                    if (object instanceof Customer) {
                        Customer c = (Customer) object;
                        return (c.getCustomerName() != null ? c.getCustomerName() : "") + " " + (c.getBusinessName() != null ? c.getBusinessName() : "");
                    }
                    if (object instanceof Commodity) {
                        Commodity cm = (Commodity) object;
                        return (cm.getName() != null ? cm.getName() : "") + " " + (cm.getMarathiName() != null ? cm.getMarathiName() : "");
                    }
                    return object != null ? object.toString() : "";
                }
        );
    }

    private void populateEntityDropdown(List<?> items, String allLabel) {
        List<Object> next = new ArrayList<>();
        next.add(allLabel);
        if (items != null) {
            next.addAll(items);
        }
        entityItems.setAll(next);
        cmbEntity.setValue(allLabel);
    }

    private void initSearch() {
        filteredReportData = new FilteredList<>(rawReportData, p -> true);
        txtSearch.textProperty().addListener((obs, oldVal, newVal) -> {
            applySearchFilter(newVal);
        });
    }

    @FXML
    private void handleClearSearch() {
        txtSearch.clear();
    }

    @FXML
    private void handleResetFilters() {
        txtSearch.clear();
        cmbDatePreset.setValue("This Month");
        applyDatePreset("This Month");
        if (cmbEntity.getItems() != null && !cmbEntity.getItems().isEmpty()) {
            cmbEntity.getSelectionModel().selectFirst();
        }
        cmbStatusFilter.getSelectionModel().selectFirst();
        clearResults();
    }

    private void loadMasterDataAsync() {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                activeFarmers = reportService.getActiveFarmers();
                activeCustomers = reportService.getActiveCustomers();
                activeCommodities = reportService.getActiveCommodities();
                return null;
            }

            @Override
            protected void succeeded() {
                updateFilterVisibility(currentActiveReportKind);
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed loading master data: " + getException().getMessage(), getException());
            }
        };
        Thread t = new Thread(task, "reports-master-data");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    public void handleGenerateReport() {
        ReportKind kind = cmbReportType.getValue();
        if (kind == null) return;

        LocalDate from = dpFromDate.getValue();
        LocalDate to = dpToDate.getValue();

        // Validation for date range
        if (kind != ReportKind.FARMER_OUTSTANDING && kind != ReportKind.CUSTOMER_OUTSTANDING) {
            if (from == null || to == null) {
                showAlert(Alert.AlertType.WARNING, "Date Required", "Please select both From and To dates.");
                return;
            }
            if (from.isAfter(to)) {
                showAlert(Alert.AlertType.WARNING, "Invalid Dates", "From Date cannot be after To Date.");
                return;
            }
        }

        // Entity validations
        Object selectedEntity = cmbEntity.getValue();
        Long entityId = extractEntityId(selectedEntity);

        if (kind == ReportKind.FARMER_STATEMENT && entityId == null) {
            showAlert(Alert.AlertType.WARNING, "Farmer Required", "Please select a specific farmer to view account statement.");
            return;
        }

        if (kind == ReportKind.CUSTOMER_STATEMENT && entityId == null) {
            showAlert(Alert.AlertType.WARNING, "Customer Required", "Please select a specific customer to view account statement.");
            return;
        }

        final long seq = reportGenSeq.incrementAndGet();
        final String snapshotFilterDesc = getFilterDescription();
        setLoading(true);
        currentActiveReportKind = kind;

        Task<Object> task = new Task<>() {
            private BusinessSummaryReport snapshotBsr;

            @Override
            protected Object call() throws Exception {
                switch (kind) {
                    case FARMER_OUTSTANDING:
                        return reportService.getFarmerOutstandingReport(null);
                    case FARMER_STATEMENT:
                        return reportService.getFarmerStatement(entityId, from, to);
                    case FARMER_SALES:
                        return reportService.getFarmerSalesReport(entityId, null, from, to);
                    case FARMER_PAYMENTS:
                        return reportService.getFarmerPaymentReport(entityId, null, from, to);
                    case CUSTOMER_OUTSTANDING:
                        return reportService.getCustomerOutstandingReport(null);
                    case CUSTOMER_STATEMENT:
                        return reportService.getCustomerStatement(entityId, from, to);
                    case INVOICE_OUTSTANDING:
                        String statusStr = cmbStatusFilter.getValue();
                        String statusParam = (statusStr != null && !"ALL".equalsIgnoreCase(statusStr)) ? statusStr : null;
                        return reportService.getInvoiceOutstandingReport(entityId, statusParam, from, to);
                    case CUSTOMER_COLLECTIONS:
                        return reportService.getCustomerPaymentCollectionReport(entityId, null, from, to);
                    case DAILY_SUMMARY:
                        snapshotBsr = reportService.getBusinessSummaryReport(from, to);
                        return reportService.getDailyBusinessSummaries(from, to);
                    case MONTHLY_SUMMARY:
                        snapshotBsr = reportService.getBusinessSummaryReport(from, to);
                        return reportService.getMonthlyBusinessSummaries(from, to);
                    case COMMODITY_SUMMARY:
                        return reportService.getCommoditySummaryReport(entityId, from, to);
                    default:
                        return Collections.emptyList();
                }
            }

            @Override
            protected void succeeded() {
                if (reportGenSeq.get() != seq) return;
                setLoading(false);
                Object result = getValue();
                currentReportContainer = result;
                generatedFromDate = from;
                generatedToDate = to;
                generatedFilterDescription = snapshotFilterDesc;
                generatedBusinessSummary = snapshotBsr;
                renderReportResults(kind, result);
            }

            @Override
            protected void failed() {
                if (reportGenSeq.get() != seq) return;
                setLoading(false);
                LOGGER.log(Level.SEVERE, "Report compilation error: " + getException().getMessage(), getException());
                showAlert(Alert.AlertType.ERROR, "Report Error",
                        com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(getException(), "generating the report"));
            }
        };

        Thread t = new Thread(task, "generate-report");
        t.setDaemon(true);
        t.start();
    }

    private Long extractEntityId(Object selected) {
        if (selected == null || selected instanceof String) return null;
        if (selected instanceof Farmer) return ((Farmer) selected).getId();
        if (selected instanceof Customer) return ((Customer) selected).getId();
        if (selected instanceof Commodity) return ((Commodity) selected).getId();
        return null;
    }

    private void renderReportResults(ReportKind kind, Object data) {
        tblReport.getColumns().clear();
        rawReportData.clear();

        if (data == null) {
            btnExportPdf.setDisable(true);
            btnPrint.setDisable(true);
            lblStatus.setText("No data compiled.");
            return;
        }

        switch (kind) {
            case FARMER_OUTSTANDING:
                renderFarmerOutstanding(castRows(data, FarmerOutstandingRow.class));
                break;
            case FARMER_STATEMENT:
                renderFarmerStatement((FarmerLedgerStatement) data);
                break;
            case FARMER_SALES:
                renderFarmerSales(castRows(data, FarmerSalesRow.class));
                break;
            case FARMER_PAYMENTS:
                renderFarmerPayments(castRows(data, FarmerPaymentRow.class));
                break;
            case CUSTOMER_OUTSTANDING:
                renderCustomerOutstanding(castRows(data, CustomerOutstandingRow.class));
                break;
            case CUSTOMER_STATEMENT:
                renderCustomerStatement((CustomerLedgerStatement) data);
                break;
            case INVOICE_OUTSTANDING:
                renderInvoiceOutstanding(castRows(data, InvoiceOutstandingRow.class));
                break;
            case CUSTOMER_COLLECTIONS:
                renderCustomerCollections(castRows(data, CustomerCollectionRow.class));
                break;
            case DAILY_SUMMARY:
                renderDailySummary(castRows(data, DailyBusinessSummaryRow.class));
                break;
            case MONTHLY_SUMMARY:
                renderMonthlySummary(castRows(data, MonthlyBusinessSummaryRow.class));
                break;
            case COMMODITY_SUMMARY:
                renderCommoditySummary(castRows(data, CommoditySummaryRow.class));
                break;
        }

        SortedList<Object> sortedReportData = new SortedList<>(filteredReportData);
        sortedReportData.comparatorProperty().bind(tblReport.comparatorProperty());
        tblReport.setItems(sortedReportData);
        applySearchFilter(txtSearch != null ? txtSearch.getText() : "");
        btnExportPdf.setDisable(rawReportData.isEmpty());
        btnPrint.setDisable(rawReportData.isEmpty());
        lblStatus.setText(String.format("Report: %s | Compiled %d row(s) | Generated at %s",
                kind.getTitle(), rawReportData.size(), DateTimeUtil.formatDateTime(java.time.LocalDateTime.now())));
    }

    // --- Specific Renderers ---

    private void renderFarmerOutstanding(List<FarmerOutstandingRow> rows) {
        TableColumn<Object, String> colId = new TableColumn<>("Farmer ID");
        colId.setCellValueFactory(r -> new SimpleStringProperty(String.valueOf(((FarmerOutstandingRow) r.getValue()).getFarmerId())));
        colId.setPrefWidth(90);

        TableColumn<Object, String> colName = new TableColumn<>("Farmer Name");
        colName.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getFarmerName()));
        colName.setPrefWidth(180);

        TableColumn<Object, String> colMobile = new TableColumn<>("Mobile");
        colMobile.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getMobile()));
        colMobile.setPrefWidth(110);

        TableColumn<Object, String> colVillage = new TableColumn<>("Village");
        colVillage.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getVillage()));
        colVillage.setPrefWidth(120);

        TableColumn<Object, String> colBills = new TableColumn<>("Finalized Bills");
        colBills.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getFormattedBillsTotal()));
        colBills.setStyle("-fx-alignment: CENTER-RIGHT;");
        colBills.setPrefWidth(120);

        TableColumn<Object, String> colPaid = new TableColumn<>("Allocated Payments");
        colPaid.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getFormattedAllocatedPayments()));
        colPaid.setStyle("-fx-alignment: CENTER-RIGHT;");
        colPaid.setPrefWidth(130);

        TableColumn<Object, String> colOut = new TableColumn<>("Outstanding Payable");
        colOut.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getFormattedOutstandingPayable()));
        colOut.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        colOut.setPrefWidth(140);

        TableColumn<Object, String> colAdv = new TableColumn<>("Advance Balance");
        colAdv.setCellValueFactory(r -> new SimpleStringProperty(((FarmerOutstandingRow) r.getValue()).getFormattedAdvanceBalance()));
        colAdv.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #0284c7;");
        colAdv.setPrefWidth(130);

        tblReport.getColumns().addAll(colId, colName, colMobile, colVillage, colBills, colPaid, colOut, colAdv);
        rawReportData.addAll(rows);

        // Update KPIs
        BigDecimal totBills = sumDecimals(rows, FarmerOutstandingRow::getTotalFinalizedBills);
        BigDecimal totPaid = sumDecimals(rows, FarmerOutstandingRow::getTotalAllocatedPayments);
        BigDecimal totOut = sumDecimals(rows, FarmerOutstandingRow::getOutstandingPayable);

        setKpis("👨‍🌾", "TOTAL FARMERS", String.valueOf(rows.size()), "Active accounts",
                "💰", "TOTAL BILLS (NET)", CurrencyFormatter.format(totBills), "Produce dues",
                "💳", "TOTAL DISBURSED", CurrencyFormatter.format(totPaid), "Allocated payments",
                "⚖️", "TOTAL OUTSTANDING", CurrencyFormatter.format(totOut), "Net payable to farmers");
    }

    private void renderFarmerStatement(FarmerLedgerStatement stmt) {
        TableColumn<Object, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getFormattedDate()));
        colDate.setPrefWidth(100);

        TableColumn<Object, String> colType = new TableColumn<>("Type");
        colType.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getTransactionType()));
        colType.setPrefWidth(100);

        TableColumn<Object, String> colRef = new TableColumn<>("Ref No");
        colRef.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getReferenceNumber()));
        colRef.setPrefWidth(110);

        TableColumn<Object, String> colDesc = new TableColumn<>("Description");
        colDesc.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getDescription()));
        colDesc.setPrefWidth(220);

        TableColumn<Object, String> colDebit = new TableColumn<>("Paid (Debit)");
        colDebit.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getFormattedDebit()));
        colDebit.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #e11d48;");
        colDebit.setPrefWidth(120);

        TableColumn<Object, String> colCredit = new TableColumn<>("Bill (Credit)");
        colCredit.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getFormattedCredit()));
        colCredit.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #0284c7;");
        colCredit.setPrefWidth(120);

        TableColumn<Object, String> colBal = new TableColumn<>("Running Payable");
        colBal.setCellValueFactory(r -> new SimpleStringProperty(((FarmerLedgerEntry) r.getValue()).getFormattedRunningBalance()));
        colBal.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        colBal.setPrefWidth(140);

        tblReport.getColumns().addAll(colDate, colType, colRef, colDesc, colDebit, colCredit, colBal);
        if (stmt != null && stmt.getEntries() != null) {
            rawReportData.addAll(stmt.getEntries());
        }

        setKpis("📂", "OPENING PAYABLE", CurrencyFormatter.format(stmt != null ? stmt.getOpeningBalance() : BigDecimal.ZERO), "Initial balance",
                "📈", "TOTAL BILLS", CurrencyFormatter.format(stmt != null ? stmt.getPeriodBillsTotal() : BigDecimal.ZERO), "Auction produce",
                "📉", "TOTAL PAYMENTS", CurrencyFormatter.format(stmt != null ? stmt.getPeriodAllocatedTotal() : BigDecimal.ZERO), "Disbursements",
                "⚖️", "CLOSING PAYABLE", CurrencyFormatter.format(stmt != null ? stmt.getClosingOutstandingPayable() : BigDecimal.ZERO), "Current outstanding");
    }

    private void renderFarmerSales(List<FarmerSalesRow> rows) {
        TableColumn<Object, String> colBillNo = new TableColumn<>("Bill No");
        colBillNo.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getBillNo()));
        colBillNo.setPrefWidth(110);

        TableColumn<Object, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getFormattedBillDate()));
        colDate.setPrefWidth(100);

        TableColumn<Object, String> colFarmer = new TableColumn<>("Farmer Name");
        colFarmer.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getFarmerName()));
        colFarmer.setPrefWidth(160);

        TableColumn<Object, String> colBags = new TableColumn<>("Bags");
        colBags.setCellValueFactory(r -> new SimpleStringProperty(String.valueOf(((FarmerSalesRow) r.getValue()).getBagCount())));
        colBags.setStyle("-fx-alignment: CENTER;");
        colBags.setPrefWidth(80);

        TableColumn<Object, String> colWeight = new TableColumn<>("Weight (KG)");
        colWeight.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getFormattedWeight()));
        colWeight.setStyle("-fx-alignment: CENTER-RIGHT;");
        colWeight.setPrefWidth(110);

        TableColumn<Object, String> colGross = new TableColumn<>("Gross Produce Total");
        colGross.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getFormattedGrossTotal()));
        colGross.setStyle("-fx-alignment: CENTER-RIGHT;");
        colGross.setPrefWidth(130);

        TableColumn<Object, String> colExp = new TableColumn<>("Deductions");
        colExp.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getFormattedExpenses()));
        colExp.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #e11d48;");
        colExp.setPrefWidth(110);

        TableColumn<Object, String> colNet = new TableColumn<>("Net Payable");
        colNet.setCellValueFactory(r -> new SimpleStringProperty(((FarmerSalesRow) r.getValue()).getFormattedNetPayable()));
        colNet.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        colNet.setPrefWidth(130);

        tblReport.getColumns().addAll(colBillNo, colDate, colFarmer, colBags, colWeight, colGross, colExp, colNet);
        rawReportData.addAll(rows);

        int totalBags = rows.stream().mapToInt(FarmerSalesRow::getBagCount).sum();
        BigDecimal gross = sumDecimals(rows, FarmerSalesRow::getGrossTotal);
        BigDecimal net = sumDecimals(rows, FarmerSalesRow::getNetPayable);

        setKpis("🧾", "TOTAL BILLS", String.valueOf(rows.size()), "Finalized auction patti",
                "📦", "TOTAL BAGS", String.valueOf(totalBags), "Produce inward",
                "💰", "GROSS AUCTION", CurrencyFormatter.format(gross), "Produce valuation",
                "💵", "NET PAYABLE", CurrencyFormatter.format(net), "Farmer payout after kharch");
    }

    private void renderFarmerPayments(List<FarmerPaymentRow> rows) {
        TableColumn<Object, String> colPayNo = new TableColumn<>("Payment No");
        colPayNo.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getPaymentNumber()));
        colPayNo.setPrefWidth(110);

        TableColumn<Object, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getFormattedPaymentDate()));
        colDate.setPrefWidth(100);

        TableColumn<Object, String> colFarmer = new TableColumn<>("Farmer Name");
        colFarmer.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getFarmerName()));
        colFarmer.setPrefWidth(180);

        TableColumn<Object, String> colMode = new TableColumn<>("Mode");
        colMode.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getPaymentMode()));
        colMode.setStyle("-fx-alignment: CENTER;");
        colMode.setPrefWidth(90);

        TableColumn<Object, String> colAmt = new TableColumn<>("Total Paid");
        colAmt.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getFormattedAmount()));
        colAmt.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold;");
        colAmt.setPrefWidth(120);

        TableColumn<Object, String> colAlloc = new TableColumn<>("Allocated");
        colAlloc.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getFormattedAllocatedAmount()));
        colAlloc.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #16a34a;");
        colAlloc.setPrefWidth(120);

        TableColumn<Object, String> colAdv = new TableColumn<>("Unallocated Advance");
        colAdv.setCellValueFactory(r -> new SimpleStringProperty(((FarmerPaymentRow) r.getValue()).getFormattedUnallocatedAdvance()));
        colAdv.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #0284c7;");
        colAdv.setPrefWidth(130);

        tblReport.getColumns().addAll(colPayNo, colDate, colFarmer, colMode, colAmt, colAlloc, colAdv);
        rawReportData.addAll(rows);

        BigDecimal totPaid = sumDecimals(rows, FarmerPaymentRow::getAmount);
        BigDecimal totAlloc = sumDecimals(rows, FarmerPaymentRow::getAllocatedAmount);
        BigDecimal totAdv = sumDecimals(rows, FarmerPaymentRow::getUnallocatedAdvance);

        setKpis("💳", "PAYMENTS COUNT", String.valueOf(rows.size()), "Disbursement vouchers",
                "💰", "TOTAL PAID", CurrencyFormatter.format(totPaid), "Total cash/bank paid",
                "🧾", "ALLOCATED TO BILLS", CurrencyFormatter.format(totAlloc), "Clearance against bills",
                "⚖️", "REMAINING ADVANCE", CurrencyFormatter.format(totAdv), "Future adjustment credit");
    }

    private void renderCustomerOutstanding(List<CustomerOutstandingRow> rows) {
        TableColumn<Object, String> colId = new TableColumn<>("Customer ID");
        colId.setCellValueFactory(r -> new SimpleStringProperty(String.valueOf(((CustomerOutstandingRow) r.getValue()).getCustomerId())));
        colId.setPrefWidth(100);

        TableColumn<Object, String> colName = new TableColumn<>("Customer Name");
        colName.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getCustomerName()));
        colName.setPrefWidth(170);

        TableColumn<Object, String> colMobile = new TableColumn<>("Mobile");
        colMobile.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getMobile()));
        colMobile.setPrefWidth(110);

        TableColumn<Object, String> colFirm = new TableColumn<>("Business / Firm");
        colFirm.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getBusinessName()));
        colFirm.setPrefWidth(150);

        TableColumn<Object, String> colSales = new TableColumn<>("Finalized Sales");
        colSales.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getFormattedSalesTotal()));
        colSales.setStyle("-fx-alignment: CENTER-RIGHT;");
        colSales.setPrefWidth(120);

        TableColumn<Object, String> colPaid = new TableColumn<>("Internal Payments");
        colPaid.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getFormattedAllocatedPayments()));
        colPaid.setStyle("-fx-alignment: CENTER-RIGHT;");
        colPaid.setPrefWidth(120);

        TableColumn<Object, String> colDue = new TableColumn<>("Pending Udhari");
        colDue.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getFormattedPendingUdhari()));
        colDue.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #e11d48;");
        colDue.setPrefWidth(140);

        TableColumn<Object, String> colAdv = new TableColumn<>("Advance Balance");
        colAdv.setCellValueFactory(r -> new SimpleStringProperty(((CustomerOutstandingRow) r.getValue()).getFormattedCustomerAdvance()));
        colAdv.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #0284c7;");
        colAdv.setPrefWidth(120);

        tblReport.getColumns().addAll(colId, colName, colMobile, colFirm, colSales, colPaid, colDue, colAdv);
        rawReportData.addAll(rows);

        BigDecimal totSales = sumDecimals(rows, CustomerOutstandingRow::getTotalFinalizedSales);
        BigDecimal totPaid = sumDecimals(rows, CustomerOutstandingRow::getTotalAllocatedPayments);
        BigDecimal totDue = sumDecimals(rows, CustomerOutstandingRow::getPendingUdhari);

        setKpis("👥", "TOTAL CUSTOMERS", String.valueOf(rows.size()), "Buyer accounts",
                "📈", "TOTAL SALES", CurrencyFormatter.format(totSales), "Finalized invoice turnover",
                "💰", "COLLECTED PAYMENTS", CurrencyFormatter.format(totPaid), "Internal receipts allocated",
                "⚠️", "TOTAL PENDING UDHARI", CurrencyFormatter.format(totDue), "Strict internal dalal receivables");
    }

    private void renderCustomerStatement(CustomerLedgerStatement stmt) {
        TableColumn<Object, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getFormattedDate()));
        colDate.setPrefWidth(100);

        TableColumn<Object, String> colType = new TableColumn<>("Type");
        colType.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getTransactionType()));
        colType.setPrefWidth(100);

        TableColumn<Object, String> colRef = new TableColumn<>("Ref No");
        colRef.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getReferenceNumber()));
        colRef.setPrefWidth(110);

        TableColumn<Object, String> colDesc = new TableColumn<>("Description");
        colDesc.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getDescription()));
        colDesc.setPrefWidth(220);

        TableColumn<Object, String> colCredit = new TableColumn<>("Paid (Credit)");
        colCredit.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getFormattedCredit()));
        colCredit.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #16a34a;");
        colCredit.setPrefWidth(120);

        TableColumn<Object, String> colDebit = new TableColumn<>("Sale (Debit)");
        colDebit.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getFormattedDebit()));
        colDebit.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #e11d48;");
        colDebit.setPrefWidth(120);

        TableColumn<Object, String> colBal = new TableColumn<>("Running Udhari Due");
        colBal.setCellValueFactory(r -> new SimpleStringProperty(((CustomerLedgerEntry) r.getValue()).getFormattedRunningBalance()));
        colBal.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #0f172a;");
        colBal.setPrefWidth(140);

        tblReport.getColumns().addAll(colDate, colType, colRef, colDesc, colCredit, colDebit, colBal);
        if (stmt != null && stmt.getEntries() != null) {
            rawReportData.addAll(stmt.getEntries());
        }

        setKpis("📂", "OPENING UDHARI", CurrencyFormatter.format(stmt != null ? stmt.getOpeningOutstanding() : BigDecimal.ZERO), "Initial balance",
                "📈", "INVOICE SALES", CurrencyFormatter.format(stmt != null ? stmt.getPeriodSalesTotal() : BigDecimal.ZERO), "Produce purchased",
                "💰", "COLLECTIONS (REC)", CurrencyFormatter.format(stmt != null ? stmt.getPeriodAllocatedTotal() : BigDecimal.ZERO), "Internal payments",
                "⚠️", "CLOSING PENDING", CurrencyFormatter.format(stmt != null ? stmt.getClosingOutstandingUdhari() : BigDecimal.ZERO), "Net internal udhari");
    }

    private void renderInvoiceOutstanding(List<InvoiceOutstandingRow> rows) {
        TableColumn<Object, String> colInvNo = new TableColumn<>("Invoice No");
        colInvNo.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getInvoiceNo()));
        colInvNo.setPrefWidth(110);

        TableColumn<Object, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getFormattedSaleDate()));
        colDate.setPrefWidth(100);

        TableColumn<Object, String> colCust = new TableColumn<>("Customer Name");
        colCust.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getCustomerName()));
        colCust.setPrefWidth(160);

        TableColumn<Object, String> colFirm = new TableColumn<>("Business");
        colFirm.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getCustomerBusiness()));
        colFirm.setPrefWidth(130);

        TableColumn<Object, String> colTot = new TableColumn<>("Invoice Total");
        colTot.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getFormattedInvoiceTotal()));
        colTot.setStyle("-fx-alignment: CENTER-RIGHT;");
        colTot.setPrefWidth(110);

        TableColumn<Object, String> colPaid = new TableColumn<>("Amount Paid");
        colPaid.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getFormattedAmountPaid()));
        colPaid.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #16a34a;");
        colPaid.setPrefWidth(110);

        TableColumn<Object, String> colPending = new TableColumn<>("Pending Due");
        colPending.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getFormattedPendingAmount()));
        colPending.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #e11d48;");
        colPending.setPrefWidth(120);

        TableColumn<Object, String> colStatus = new TableColumn<>("Status");
        colStatus.setCellValueFactory(r -> new SimpleStringProperty(((InvoiceOutstandingRow) r.getValue()).getPaymentStatus()));
        colStatus.setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");
        colStatus.setPrefWidth(110);

        tblReport.getColumns().addAll(colInvNo, colDate, colCust, colFirm, colTot, colPaid, colPending, colStatus);
        rawReportData.addAll(rows);

        BigDecimal totInv = sumDecimals(rows, InvoiceOutstandingRow::getInvoiceTotal);
        BigDecimal totPaid = sumDecimals(rows, InvoiceOutstandingRow::getAmountPaid);
        BigDecimal totPending = sumDecimals(rows, InvoiceOutstandingRow::getPendingAmount);

        setKpis("🧾", "TOTAL INVOICES", String.valueOf(rows.size()), "Credit sales bills",
                "💰", "INVOICED AMOUNT", CurrencyFormatter.format(totInv), "Billed produce total",
                "💳", "COLLECTED AMOUNT", CurrencyFormatter.format(totPaid), "Allocated receipts",
                "⚠️", "PENDING BALANCE", CurrencyFormatter.format(totPending), "Outstanding customer due");
    }

    private void renderCustomerCollections(List<CustomerCollectionRow> rows) {
        TableColumn<Object, String> colPayNo = new TableColumn<>("Payment No");
        colPayNo.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getPaymentNumber()));
        colPayNo.setPrefWidth(110);

        TableColumn<Object, String> colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getFormattedPaymentDate()));
        colDate.setPrefWidth(100);

        TableColumn<Object, String> colCust = new TableColumn<>("Customer");
        colCust.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getCustomerName()));
        colCust.setPrefWidth(170);

        TableColumn<Object, String> colMode = new TableColumn<>("Mode");
        colMode.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getPaymentMode()));
        colMode.setStyle("-fx-alignment: CENTER;");
        colMode.setPrefWidth(90);

        TableColumn<Object, String> colAmt = new TableColumn<>("Amount Received");
        colAmt.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getFormattedAmountReceived()));
        colAmt.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold;");
        colAmt.setPrefWidth(130);

        TableColumn<Object, String> colAlloc = new TableColumn<>("Allocated to Invoices");
        colAlloc.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getFormattedAllocatedAmount()));
        colAlloc.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #16a34a;");
        colAlloc.setPrefWidth(130);

        TableColumn<Object, String> colAdv = new TableColumn<>("Unallocated Advance");
        colAdv.setCellValueFactory(r -> new SimpleStringProperty(((CustomerCollectionRow) r.getValue()).getFormattedUnallocatedAdvance()));
        colAdv.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #0284c7;");
        colAdv.setPrefWidth(130);

        tblReport.getColumns().addAll(colPayNo, colDate, colCust, colMode, colAmt, colAlloc, colAdv);
        rawReportData.addAll(rows);

        BigDecimal totRec = sumDecimals(rows, CustomerCollectionRow::getAmountReceived);
        BigDecimal totAlloc = sumDecimals(rows, CustomerCollectionRow::getAllocatedAmount);
        BigDecimal totAdv = sumDecimals(rows, CustomerCollectionRow::getUnallocatedAdvance);

        setKpis("📥", "COLLECTIONS COUNT", String.valueOf(rows.size()), "Internal records",
                "💰", "TOTAL RECEIVED", CurrencyFormatter.format(totRec), "Customer collections",
                "🧾", "ALLOCATED TO INVOICES", CurrencyFormatter.format(totAlloc), "Dues settlement",
                "⚖️", "CUSTOMER ADVANCE", CurrencyFormatter.format(totAdv), "Unallocated credit");
    }

    private void renderDailySummary(List<DailyBusinessSummaryRow> rows) {
        TableColumn<Object, String> colDate = new TableColumn<>("Trade Date");
        colDate.setCellValueFactory(r -> new SimpleStringProperty(((DailyBusinessSummaryRow) r.getValue()).getFormattedDate()));
        colDate.setPrefWidth(110);

        TableColumn<Object, String> colFarmerBills = new TableColumn<>("Farmer Bills (Patti)");
        colFarmerBills.setCellValueFactory(r -> new SimpleStringProperty(((DailyBusinessSummaryRow) r.getValue()).getFormattedFarmerSales()));
        colFarmerBills.setStyle("-fx-alignment: CENTER-RIGHT;");
        colFarmerBills.setPrefWidth(140);

        TableColumn<Object, String> colCustSales = new TableColumn<>("Customer Sales (Invoices)");
        colCustSales.setCellValueFactory(r -> new SimpleStringProperty(((DailyBusinessSummaryRow) r.getValue()).getFormattedCustomerSales()));
        colCustSales.setStyle("-fx-alignment: CENTER-RIGHT;");
        colCustSales.setPrefWidth(160);

        TableColumn<Object, String> colFarmerPay = new TableColumn<>("Farmer Disbursements");
        colFarmerPay.setCellValueFactory(r -> new SimpleStringProperty(((DailyBusinessSummaryRow) r.getValue()).getFormattedFarmerPayments()));
        colFarmerPay.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #e11d48;");
        colFarmerPay.setPrefWidth(150);

        TableColumn<Object, String> colCustRec = new TableColumn<>("Customer Collections");
        colCustRec.setCellValueFactory(r -> new SimpleStringProperty(((DailyBusinessSummaryRow) r.getValue()).getFormattedCustomerCollections()));
        colCustRec.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #16a34a;");
        colCustRec.setPrefWidth(150);

        tblReport.getColumns().addAll(colDate, colFarmerBills, colCustSales, colFarmerPay, colCustRec);
        rawReportData.addAll(rows);

        BigDecimal totFB = sumDecimals(rows, DailyBusinessSummaryRow::getFarmerSalesTotal);
        BigDecimal totCS = sumDecimals(rows, DailyBusinessSummaryRow::getCustomerSalesTotal);
        BigDecimal totFP = sumDecimals(rows, DailyBusinessSummaryRow::getFarmerPaymentsTotal);
        BigDecimal totCC = sumDecimals(rows, DailyBusinessSummaryRow::getCustomerCollectionsTotal);

        setKpis("👨‍🌾", "FARMER BILLS TOTAL", CurrencyFormatter.format(totFB), "Produce payable",
                "👥", "CUSTOMER SALES TOTAL", CurrencyFormatter.format(totCS), "Trade invoices",
                "💳", "DISBURSED PAYMENTS", CurrencyFormatter.format(totFP), "Paid to farmers",
                "💰", "COLLECTED FROM BUYERS", CurrencyFormatter.format(totCC), "Cash / bank inward");
    }

    private void renderMonthlySummary(List<MonthlyBusinessSummaryRow> rows) {
        TableColumn<Object, String> colMonth = new TableColumn<>("Month");
        colMonth.setCellValueFactory(r -> new SimpleStringProperty(((MonthlyBusinessSummaryRow) r.getValue()).getMonthName()));
        colMonth.setPrefWidth(120);

        TableColumn<Object, String> colFarmerBills = new TableColumn<>("Farmer Bills Total");
        colFarmerBills.setCellValueFactory(r -> new SimpleStringProperty(((MonthlyBusinessSummaryRow) r.getValue()).getFormattedFarmerSales()));
        colFarmerBills.setStyle("-fx-alignment: CENTER-RIGHT;");
        colFarmerBills.setPrefWidth(150);

        TableColumn<Object, String> colCustSales = new TableColumn<>("Customer Sales Total");
        colCustSales.setCellValueFactory(r -> new SimpleStringProperty(((MonthlyBusinessSummaryRow) r.getValue()).getFormattedCustomerSales()));
        colCustSales.setStyle("-fx-alignment: CENTER-RIGHT;");
        colCustSales.setPrefWidth(160);

        TableColumn<Object, String> colFarmerPay = new TableColumn<>("Farmer Disbursements");
        colFarmerPay.setCellValueFactory(r -> new SimpleStringProperty(((MonthlyBusinessSummaryRow) r.getValue()).getFormattedFarmerPayments()));
        colFarmerPay.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #e11d48;");
        colFarmerPay.setPrefWidth(150);

        TableColumn<Object, String> colCustRec = new TableColumn<>("Customer Collections");
        colCustRec.setCellValueFactory(r -> new SimpleStringProperty(((MonthlyBusinessSummaryRow) r.getValue()).getFormattedCustomerCollections()));
        colCustRec.setStyle("-fx-alignment: CENTER-RIGHT; -fx-text-fill: #16a34a;");
        colCustRec.setPrefWidth(150);

        tblReport.getColumns().addAll(colMonth, colFarmerBills, colCustSales, colFarmerPay, colCustRec);
        rawReportData.addAll(rows);

        BigDecimal totFB = sumDecimals(rows, MonthlyBusinessSummaryRow::getFarmerSalesTotal);
        BigDecimal totCS = sumDecimals(rows, MonthlyBusinessSummaryRow::getCustomerSalesTotal);
        BigDecimal totFP = sumDecimals(rows, MonthlyBusinessSummaryRow::getFarmerPaymentsTotal);
        BigDecimal totCC = sumDecimals(rows, MonthlyBusinessSummaryRow::getCustomerCollectionsTotal);

        setKpis("👨‍🌾", "FARMER BILLS TOTAL", CurrencyFormatter.format(totFB), "Produce turnover",
                "👥", "CUSTOMER SALES TOTAL", CurrencyFormatter.format(totCS), "Sales volume",
                "💳", "DISBURSED PAYMENTS", CurrencyFormatter.format(totFP), "Paid to farmers",
                "💰", "COLLECTED FROM BUYERS", CurrencyFormatter.format(totCC), "Cash / bank inward");
    }

    private void renderCommoditySummary(List<CommoditySummaryRow> rows) {
        TableColumn<Object, String> colName = new TableColumn<>("Commodity");
        colName.setCellValueFactory(r -> new SimpleStringProperty(((CommoditySummaryRow) r.getValue()).getCommodityDisplay()));
        colName.setPrefWidth(210);

        TableColumn<Object, String> colUnit = new TableColumn<>("Unit");
        colUnit.setCellValueFactory(r -> new SimpleStringProperty(((CommoditySummaryRow) r.getValue()).getUnit()));
        colUnit.setStyle("-fx-alignment: CENTER;");
        colUnit.setPrefWidth(80);

        TableColumn<Object, String> colBills = new TableColumn<>("Bills");
        colBills.setCellValueFactory(r -> new SimpleStringProperty(String.valueOf(((CommoditySummaryRow) r.getValue()).getFarmerBillsCount())));
        colBills.setStyle("-fx-alignment: CENTER;");
        colBills.setPrefWidth(90);

        TableColumn<Object, String> colBags = new TableColumn<>("Total Bags");
        colBags.setCellValueFactory(r -> new SimpleStringProperty(String.valueOf(((CommoditySummaryRow) r.getValue()).getTotalBags())));
        colBags.setStyle("-fx-alignment: CENTER;");
        colBags.setPrefWidth(110);

        TableColumn<Object, String> colWeight = new TableColumn<>("Net Weight (KG)");
        colWeight.setCellValueFactory(r -> new SimpleStringProperty(((CommoditySummaryRow) r.getValue()).getFormattedFarmerWeight()));
        colWeight.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold;");
        colWeight.setPrefWidth(140);

        TableColumn<Object, String> colGross = new TableColumn<>("Total Produce Value (₹)");
        colGross.setCellValueFactory(r -> new SimpleStringProperty(((CommoditySummaryRow) r.getValue()).getFormattedFarmerGrossValue()));
        colGross.setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
        colGross.setPrefWidth(160);

        tblReport.getColumns().addAll(colName, colUnit, colBills, colBags, colWeight, colGross);
        rawReportData.addAll(rows);

        int totalBags = rows.stream().mapToInt(CommoditySummaryRow::getTotalBags).sum();
        BigDecimal totWeight = sumDecimals(rows, CommoditySummaryRow::getFarmerWeightKg);
        BigDecimal totGross = sumDecimals(rows, CommoditySummaryRow::getFarmerGrossValue);

        setKpis("🌾", "COMMODITIES", String.valueOf(rows.size()), "Varieties handled",
                "📦", "TOTAL BAGS", String.valueOf(totalBags), "Bags inward",
                "⚖️", "TOTAL WEIGHT (KG)", String.format("%.3f KG", totWeight.doubleValue()), "Physical produce",
                "💰", "PRODUCE VALUE", CurrencyFormatter.format(totGross), "Auction turnover");
    }

    private <T> BigDecimal sumDecimals(List<T> rows, java.util.function.Function<T, BigDecimal> extractor) {
        if (rows == null || rows.isEmpty()) return BigDecimal.ZERO;
        return rows.stream()
                .filter(Objects::nonNull)
                .map(extractor)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void applySearchFilter(String query) {
        if (filteredReportData == null) return;
        if (query == null || query.isBlank()) {
            filteredReportData.setPredicate(p -> true);
            return;
        }
        String lower = query.toLowerCase().trim();
        filteredReportData.setPredicate(item -> {
            if (item == null) return false;
            for (TableColumn<Object, ?> col : tblReport.getColumns()) {
                Object cellVal = col.getCellData(item);
                if (cellVal != null && cellVal.toString().toLowerCase().contains(lower)) {
                    return true;
                }
            }
            return item.toString().toLowerCase().contains(lower);
        });
    }

    private void setKpis(String icon1, String title1, String val1, String sub1,
                         String icon2, String title2, String val2, String sub2,
                         String icon3, String title3, String val3, String sub3,
                         String icon4, String title4, String val4, String sub4) {
        lblKpiIcon1.setText(icon1);
        lblKpiTitle1.setText(title1);
        lblKpiValue1.setText(val1);
        lblKpiSub1.setText(sub1);

        lblKpiIcon2.setText(icon2);
        lblKpiTitle2.setText(title2);
        lblKpiValue2.setText(val2);
        lblKpiSub2.setText(sub2);

        lblKpiIcon3.setText(icon3);
        lblKpiTitle3.setText(title3);
        lblKpiValue3.setText(val3);
        lblKpiSub3.setText(sub3);

        lblKpiIcon4.setText(icon4);
        lblKpiTitle4.setText(title4);
        lblKpiValue4.setText(val4);
        lblKpiSub4.setText(sub4);
    }

    private void clearResults() {
        tblReport.getColumns().clear();
        rawReportData.clear();
        currentReportContainer = null;
        btnExportPdf.setDisable(true);
        btnPrint.setDisable(true);
        setKpis("📋", "RECORDS", "0", "Count",
                "💰", "TOTAL AMOUNT", "₹ 0.00", "Gross amount",
                "📉", "ALLOCATIONS / EXPENSES", "₹ 0.00", "Deductions",
                "⚖️", "NET OUTSTANDING", "₹ 0.00", "Net balance");
        lblStatus.setText("Ready");
    }

    private void setLoading(boolean loading) {
        boxLoading.setVisible(loading);
        boxLoading.setManaged(loading);
        btnGenerateReport.setDisable(loading);
    }

    @FXML
    public void handleExportPdf() {
        if (isExportBusy) return;
        if (currentReportContainer == null || rawReportData.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "No Data", "Please generate a report first before exporting.");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save Business Report PDF");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Documents (*.pdf)", "*.pdf"));

        String dateSuffix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String defaultFileName = currentActiveReportKind.name() + "_" + dateSuffix + ".pdf";
        fileChooser.setInitialFileName(defaultFileName);

        Window window = tblReport.getScene() != null ? tblReport.getScene().getWindow() : null;
        File destFile = fileChooser.showSaveDialog(window);
        if (destFile == null) {
            return;
        }

        runPdfExportAsync(destFile, false);
    }

    @FXML
    public void handlePrint() {
        if (isExportBusy) return;
        if (currentReportContainer == null || rawReportData.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "No Data", "Please generate a report first before printing.");
            return;
        }

        try {
            File tempFile = File.createTempFile("ReportPrint_", ".pdf");
            tempFile.deleteOnExit();
            runPdfExportAsync(tempFile, true);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed creating temp report file", e);
            showAlert(Alert.AlertType.ERROR, "Print Error",
                    com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(e, "preparing report for printing"));
        }
    }

    private void runPdfExportAsync(File destFile, boolean directOpen) {
        isExportBusy = true;
        btnExportPdf.setDisable(true);
        btnPrint.setDisable(true);
        final ReportKind snapshotKind = currentActiveReportKind;
        final Object snapshotContainer = currentReportContainer;
        final BusinessSummaryReport snapshotBsr = generatedBusinessSummary;
        final String snapshotFilter = generatedFilterDescription;
        final String snapshotRange = getDateRangeDescription(generatedFromDate, generatedToDate);
        final LocalDate snapshotFrom = generatedFromDate;
        final LocalDate snapshotTo = generatedToDate;

        Task<File> task = new Task<>() {
            @Override
            protected File call() {
                exportPdfToTarget(snapshotKind, snapshotContainer, snapshotBsr, snapshotFilter, snapshotRange, snapshotFrom, snapshotTo, destFile);
                return destFile;
            }
        };

        task.setOnSucceeded(e -> {
            isExportBusy = false;
            btnExportPdf.setDisable(rawReportData.isEmpty());
            btnPrint.setDisable(rawReportData.isEmpty());
            File out = task.getValue();
            if (!directOpen) {
                showAlert(Alert.AlertType.INFORMATION, "Export Successful",
                        "Report PDF saved successfully to:\n" + out.getAbsolutePath());
            }
            pdfReportService.openPdf(out);
        });

        task.setOnFailed(e -> {
            isExportBusy = false;
            btnExportPdf.setDisable(rawReportData.isEmpty());
            btnPrint.setDisable(rawReportData.isEmpty());
            LOGGER.log(Level.SEVERE, "Failed exporting report PDF", task.getException());
            showAlert(Alert.AlertType.ERROR, "PDF Error",
                    com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(task.getException(), "exporting report PDF"));
        });

        Thread t = new Thread(task, "export-report-pdf");
        t.setDaemon(true);
        t.start();
    }

    @SuppressWarnings("unchecked")
    private <T> List<T> castRows(Object container, Class<T> rowClass) {
        if (!(container instanceof List<?> list)) {
            return List.of();
        }
        List<T> result = new ArrayList<>(list.size());
        for (Object item : list) {
            if (rowClass.isInstance(item)) {
                result.add(rowClass.cast(item));
            }
        }
        return result;
    }

    private void exportPdfToTarget(ReportKind kind,
                                   Object container,
                                   BusinessSummaryReport bsr,
                                   String filterDesc,
                                   String dateRangeDesc,
                                   LocalDate fromDate,
                                   LocalDate toDate,
                                   File dest) {
        switch (kind) {
            case FARMER_OUTSTANDING:
                pdfReportService.exportFarmerOutstandingPdf(castRows(container, FarmerOutstandingRow.class), filterDesc, dest);
                break;
            case FARMER_STATEMENT:
                pdfReportService.exportFarmerStatementPdf((FarmerLedgerStatement) container, dest);
                break;
            case FARMER_SALES:
                pdfReportService.exportFarmerSalesPdf(castRows(container, FarmerSalesRow.class), filterDesc, dateRangeDesc, dest);
                break;
            case FARMER_PAYMENTS:
                pdfReportService.exportFarmerPaymentPdf(castRows(container, FarmerPaymentRow.class), filterDesc, dateRangeDesc, dest);
                break;
            case CUSTOMER_OUTSTANDING:
                pdfReportService.exportCustomerOutstandingPdf(castRows(container, CustomerOutstandingRow.class), filterDesc, dest);
                break;
            case CUSTOMER_STATEMENT:
                pdfReportService.exportCustomerStatementPdf((CustomerLedgerStatement) container, dest);
                break;
            case INVOICE_OUTSTANDING:
                pdfReportService.exportInvoiceOutstandingPdf(castRows(container, InvoiceOutstandingRow.class), filterDesc, dateRangeDesc, dest);
                break;
            case CUSTOMER_COLLECTIONS:
                pdfReportService.exportCustomerCollectionPdf(castRows(container, CustomerCollectionRow.class), filterDesc, dateRangeDesc, dest);
                break;
            case DAILY_SUMMARY:
            case MONTHLY_SUMMARY:
                BusinessSummaryReport summaryToExport = (bsr != null) ? bsr
                        : reportService.getBusinessSummaryReport(fromDate, toDate);
                boolean isMonthly = (kind == ReportKind.MONTHLY_SUMMARY);
                pdfReportService.exportBusinessSummaryPdf(summaryToExport, isMonthly, dest);
                break;
            case COMMODITY_SUMMARY:
                pdfReportService.exportCommodityReportPdf(castRows(container, CommoditySummaryRow.class), filterDesc, dateRangeDesc, dest);
                break;
        }
    }

    private String getFilterDescription() {
        Object val = cmbEntity.getValue();
        if (val == null || val instanceof String) {
            return "All Records";
        }
        if (val instanceof Farmer) {
            Farmer f = (Farmer) val;
            return f.getFarmerName() + (f.getVillage() != null ? " (" + f.getVillage() + ")" : "");
        }
        if (val instanceof Customer) {
            Customer c = (Customer) val;
            return c.getCustomerName() + (c.getBusinessName() != null ? " (" + c.getBusinessName() + ")" : "");
        }
        if (val instanceof Commodity) {
            return ((Commodity) val).getDisplayName();
        }
        return val.toString();
    }

    private String getDateRangeDescription(LocalDate f, LocalDate t) {
        if (f != null && t != null) {
            return DateTimeUtil.formatDate(f) + " to " + DateTimeUtil.formatDate(t);
        }
        return "All Dates";
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }
}
