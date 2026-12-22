package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.DashboardSummary;
import com.bajimandi.pjb.model.DateFilterOption;
import com.bajimandi.pjb.model.OutstandingSummary;
import com.bajimandi.pjb.model.RecentCustomerSale;
import com.bajimandi.pjb.model.RecentFarmerBill;
import com.bajimandi.pjb.service.DashboardService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;

import java.time.LocalDate;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the live accounting dashboard.
 * Queries aggregated financial figures, recent transactions, and debtor/creditor rankings
 * asynchronously from MySQL without blocking the JavaFX Application Thread.
 */
public class DashboardController {

    private static final Logger LOGGER = Logger.getLogger(DashboardController.class.getName());

    // --- Financial Summary Cards ---
    @FXML private Label lblFarmerPayable;
    @FXML private Label lblFarmerPayableSub;

    @FXML private Label lblCustomerReceivable;
    @FXML private Label lblCustomerReceivableSub;

    @FXML private Label lblFarmerSales;
    @FXML private Label lblFarmerSalesSub;

    @FXML private Label lblCustomerSales;
    @FXML private Label lblCustomerSalesSub;

    @FXML private Label lblExpenses;
    @FXML private Label lblExpensesSub;

    @FXML private Label lblCollections;
    @FXML private Label lblCollectionsSub;

    @FXML private Label lblFarmerPayments;
    @FXML private Label lblFarmerPaymentsSub;

    // --- Filter Controls ---
    @FXML private ComboBox<DateFilterOption> cmbDateFilter;
    @FXML private HBox boxCustomDate;
    @FXML private DatePicker dpStartDate;
    @FXML private DatePicker dpEndDate;
    @FXML private Button btnApplyFilter;
    @FXML private Button btnRefresh;
    @FXML private ProgressIndicator progressSpinner;
    @FXML private Label lblPeriodInfo;
    @FXML private HBox bannerOffline;

    // --- Table 1: Recent Farmer Bills ---
    @FXML private TableView<RecentFarmerBill> tblFarmerBills;
    @FXML private TableColumn<RecentFarmerBill, String> colBillNo;
    @FXML private TableColumn<RecentFarmerBill, String> colFarmerName;
    @FXML private TableColumn<RecentFarmerBill, String> colBillDate;
    @FXML private TableColumn<RecentFarmerBill, String> colNetPayable;
    @FXML private TableColumn<RecentFarmerBill, String> colBillPaymentStatus;

    // --- Table 2: Recent Customer Sales ---
    @FXML private TableView<RecentCustomerSale> tblCustomerSales;
    @FXML private TableColumn<RecentCustomerSale, String> colInvoiceNo;
    @FXML private TableColumn<RecentCustomerSale, String> colCustomerName;
    @FXML private TableColumn<RecentCustomerSale, String> colSaleDate;
    @FXML private TableColumn<RecentCustomerSale, String> colNetTotal;
    @FXML private TableColumn<RecentCustomerSale, String> colSalePaymentStatus;

    // --- Table 3: Top Farmer Outstanding ---
    @FXML private TableView<OutstandingSummary> tblFarmerOutstanding;
    @FXML private TableColumn<OutstandingSummary, String> colOutFarmerName;
    @FXML private TableColumn<OutstandingSummary, String> colOutFarmerVillage;
    @FXML private TableColumn<OutstandingSummary, String> colOutFarmerTotal;
    @FXML private TableColumn<OutstandingSummary, String> colOutFarmerPaid;
    @FXML private TableColumn<OutstandingSummary, String> colOutFarmerBalance;

    // --- Table 4: Top Customer Outstanding ---
    @FXML private TableView<OutstandingSummary> tblCustomerOutstanding;
    @FXML private TableColumn<OutstandingSummary, String> colOutCustomerName;
    @FXML private TableColumn<OutstandingSummary, String> colOutCustomerVillage;
    @FXML private TableColumn<OutstandingSummary, String> colOutCustomerTotal;
    @FXML private TableColumn<OutstandingSummary, String> colOutCustomerReceived;
    @FXML private TableColumn<OutstandingSummary, String> colOutCustomerBalance;

    private final DashboardService dashboardService = DashboardService.getInstance();
    private final java.util.concurrent.atomic.AtomicLong dashboardLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);

    @FXML
    public void initialize() {
        setupFilterControls();
        setupRecentFarmerBillsTable();
        setupRecentCustomerSalesTable();
        setupFarmerOutstandingTable();
        setupCustomerOutstandingTable();

        // Load live dashboard data asynchronously
        loadDashboardDataAsync();
    }

    private void setupFilterControls() {
        if (cmbDateFilter != null) {
            cmbDateFilter.setItems(FXCollections.observableArrayList(DateFilterOption.values()));
            cmbDateFilter.setValue(DateFilterOption.TODAY);

            cmbDateFilter.setOnAction(e -> {
                DateFilterOption selected = cmbDateFilter.getValue();
                boolean isCustom = (selected == DateFilterOption.CUSTOM);
                if (boxCustomDate != null) {
                    boxCustomDate.setVisible(isCustom);
                    boxCustomDate.setManaged(isCustom);
                }
                if (!isCustom) {
                    loadDashboardDataAsync();
                }
            });
        }

        if (dpStartDate != null) dpStartDate.setValue(LocalDate.now());
        if (dpEndDate != null) dpEndDate.setValue(LocalDate.now());
    }

    private void setupRecentFarmerBillsTable() {
        if (tblFarmerBills == null) return;

        colBillNo.setCellValueFactory(new PropertyValueFactory<>("billNo"));
        colFarmerName.setCellValueFactory(new PropertyValueFactory<>("farmerName"));
        colBillDate.setCellValueFactory(new PropertyValueFactory<>("formattedDate"));
        colNetPayable.setCellValueFactory(new PropertyValueFactory<>("formattedNetPayable"));
        colBillPaymentStatus.setCellValueFactory(new PropertyValueFactory<>("paymentStatus"));

        colBillPaymentStatus.setCellFactory(col -> createStatusCell());

        // Row double click action
        tblFarmerBills.setRowFactory(tv -> {
            TableRow<RecentFarmerBill> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && (!row.isEmpty())) {
                    RecentFarmerBill bill = row.getItem();
                    showRecordDetails("Farmer Bill Details",
                            "Bill Number: " + bill.getBillNo() + "\n" +
                            "Farmer: " + bill.getFarmerName() + "\n" +
                            "Date: " + bill.getFormattedDate() + "\n" +
                            "Net Payable: " + bill.getFormattedNetPayable() + "\n" +
                            "Settled Amount: " + bill.getFormattedAmountPaid() + "\n" +
                            "Status: " + bill.getPaymentStatus(),
                            ViewType.FARMER_BILLS);
                }
            });
            return row;
        });
    }

    private void setupRecentCustomerSalesTable() {
        if (tblCustomerSales == null) return;

        colInvoiceNo.setCellValueFactory(new PropertyValueFactory<>("invoiceNo"));
        colCustomerName.setCellValueFactory(new PropertyValueFactory<>("customerName"));
        colSaleDate.setCellValueFactory(new PropertyValueFactory<>("formattedSaleDate"));
        colNetTotal.setCellValueFactory(new PropertyValueFactory<>("formattedNetTotal"));
        colSalePaymentStatus.setCellValueFactory(new PropertyValueFactory<>("paymentStatus"));

        colSalePaymentStatus.setCellFactory(col -> createStatusCell());

        // Row double click action
        tblCustomerSales.setRowFactory(tv -> {
            TableRow<RecentCustomerSale> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && (!row.isEmpty())) {
                    RecentCustomerSale sale = row.getItem();
                    showRecordDetails("Customer Sale Details",
                            "Invoice: " + sale.getInvoiceNo() + "\n" +
                            "Customer: " + sale.getCustomerName() + "\n" +
                            "Sale Date: " + sale.getFormattedSaleDate() + "\n" +
                            "Due Date: " + sale.getFormattedDueDate() + (sale.isOverdue() ? " (OVERDUE)" : "") + "\n" +
                            "Net Total: " + sale.getFormattedNetTotal() + "\n" +
                            "Collected Amount: " + sale.getFormattedAmountReceived() + "\n" +
                            "Status: " + sale.getPaymentStatus(),
                            ViewType.CUSTOMER_SALE);
                }
            });
            return row;
        });
    }

    private void setupFarmerOutstandingTable() {
        if (tblFarmerOutstanding == null) return;

        colOutFarmerName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colOutFarmerVillage.setCellValueFactory(new PropertyValueFactory<>("village"));
        colOutFarmerTotal.setCellValueFactory(new PropertyValueFactory<>("formattedTotalAmount"));
        colOutFarmerPaid.setCellValueFactory(new PropertyValueFactory<>("formattedSettledAmount"));
        colOutFarmerBalance.setCellValueFactory(new PropertyValueFactory<>("formattedOutstandingBalance"));

        tblFarmerOutstanding.setRowFactory(tv -> {
            TableRow<OutstandingSummary> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && (!row.isEmpty())) {
                    OutstandingSummary summary = row.getItem();
                    NavigationManager.getInstance().navigateToFarmerProfile(summary.getId());
                }
            });
            return row;
        });
    }

    private void setupCustomerOutstandingTable() {
        if (tblCustomerOutstanding == null) return;

        colOutCustomerName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colOutCustomerVillage.setCellValueFactory(new PropertyValueFactory<>("village"));
        colOutCustomerTotal.setCellValueFactory(new PropertyValueFactory<>("formattedTotalAmount"));
        colOutCustomerReceived.setCellValueFactory(new PropertyValueFactory<>("formattedSettledAmount"));
        colOutCustomerBalance.setCellValueFactory(new PropertyValueFactory<>("formattedOutstandingBalance"));
    }

    private <T> TableCell<T, String> createStatusCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(status);
                    getStyleClass().removeAll("badge", "badge-paid", "badge-unpaid", "badge-partial");
                    getStyleClass().add("badge");
                    if ("PAID".equalsIgnoreCase(status)) {
                        getStyleClass().add("badge-paid");
                    } else if ("PARTIAL".equalsIgnoreCase(status) || "PARTIALLY_PAID".equalsIgnoreCase(status)) {
                        getStyleClass().add("badge-partial");
                    } else {
                        getStyleClass().add("badge-unpaid");
                    }
                }
            }
        };
    }

    @FXML
    public void onRefresh() {
        loadDashboardDataAsync();
    }

    @FXML
    public void onApplyCustomFilter() {
        LocalDate start = (dpStartDate != null) ? dpStartDate.getValue() : null;
        LocalDate end = (dpEndDate != null) ? dpEndDate.getValue() : null;
        if (start != null && end != null && start.isAfter(end)) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Invalid Date Range");
            alert.setHeaderText("From Date cannot be after To Date");
            alert.setContentText("Please choose a valid start and end date before applying the filter.");
            alert.showAndWait();
            return;
        }
        loadDashboardDataAsync();
    }

    /**
     * Executes dashboard aggregate queries on a background thread.
     */
    private void loadDashboardDataAsync() {
        DateFilterOption filter = (cmbDateFilter != null && cmbDateFilter.getValue() != null) ?
                cmbDateFilter.getValue() : DateFilterOption.TODAY;

        LocalDate customStart = (dpStartDate != null) ? dpStartDate.getValue() : LocalDate.now();
        LocalDate customEnd = (dpEndDate != null) ? dpEndDate.getValue() : LocalDate.now();
        final long seq = dashboardLoadSeq.incrementAndGet();
        final boolean needOutstandingTables = (tblFarmerOutstanding != null || tblCustomerOutstanding != null);

        setLoading(true);

        Task<DashboardDataPackage> task = new Task<>() {
            @Override
            protected DashboardDataPackage call() {
                DashboardSummary summary = dashboardService.getDashboardSummary(filter, customStart, customEnd);
                List<RecentFarmerBill> bills = dashboardService.getRecentFarmerBills(10);
                List<RecentCustomerSale> sales = dashboardService.getRecentCustomerSales(10);
                List<OutstandingSummary> topFarmers = needOutstandingTables
                        ? dashboardService.getTopOutstandingFarmers(10) : List.of();
                List<OutstandingSummary> topCustomers = needOutstandingTables
                        ? dashboardService.getTopOutstandingCustomers(10) : List.of();

                return new DashboardDataPackage(summary, bills, sales, topFarmers, topCustomers);
            }
        };

        task.setOnSucceeded(event -> {
            if (dashboardLoadSeq.get() != seq) {
                return;
            }
            DashboardDataPackage pkg = task.getValue();
            populateDashboardUI(pkg);
            setLoading(false);
            if (bannerOffline != null) {
                bannerOffline.setVisible(false);
                bannerOffline.setManaged(false);
            }
        });

        task.setOnFailed(event -> {
            if (dashboardLoadSeq.get() != seq) {
                return;
            }
            Throwable ex = task.getException();
            LOGGER.log(Level.WARNING, "Failed to load dashboard data from MySQL: " + (ex != null ? ex.getMessage() : "unknown"), ex);
            setLoading(false);
            if (bannerOffline != null) {
                bannerOffline.setVisible(true);
                bannerOffline.setManaged(true);
            }
        });

        Thread worker = new Thread(task);
        worker.setDaemon(true);
        worker.start();
    }

    private void populateDashboardUI(DashboardDataPackage pkg) {
        if (pkg == null) return;
        DashboardSummary s = pkg.summary;

        // 1. Farmer Payable
        if (lblFarmerPayable != null) {
            lblFarmerPayable.setText(CurrencyFormatter.format(s.getTotalFarmerPayable()));
        }
        if (lblFarmerPayableSub != null) {
            String adv = CurrencyFormatter.format(s.getTotalFarmerAdvances());
            lblFarmerPayableSub.setText("Lifetime Net Payable • Advances: " + adv);
        }

        // 2. Customer Receivable
        if (lblCustomerReceivable != null) {
            lblCustomerReceivable.setText(CurrencyFormatter.format(s.getTotalCustomerReceivable()));
        }
        if (lblCustomerReceivableSub != null) {
            String adv = CurrencyFormatter.format(s.getTotalCustomerAdvances());
            lblCustomerReceivableSub.setText("Lifetime Net Udhari • Advances: " + adv);
        }

        // 3. Period Farmer Sales / Arrivals
        if (lblFarmerSales != null) {
            lblFarmerSales.setText(CurrencyFormatter.format(s.getPeriodFarmerSales()));
        }
        if (lblFarmerSalesSub != null) {
            lblFarmerSalesSub.setText("Finalized bills net total for selected period");
        }

        // 4. Period Customer Sales
        if (lblCustomerSales != null) {
            lblCustomerSales.setText(CurrencyFormatter.format(s.getPeriodCustomerSales()));
        }
        if (lblCustomerSalesSub != null) {
            lblCustomerSalesSub.setText("Finalized sales invoices for selected period");
        }

        // 5. Period Expenses Deducted
        if (lblExpenses != null) {
            lblExpenses.setText(CurrencyFormatter.format(s.getPeriodExpenses()));
        }
        if (lblExpensesSub != null) {
            lblExpensesSub.setText("Hamali, Mapai, Freight & Mandi levies deducted");
        }

        // 6. Period Customer Collections
        if (lblCollections != null) {
            lblCollections.setText(CurrencyFormatter.format(s.getPeriodCustomerCollections()));
        }
        if (lblCollectionsSub != null) {
            lblCollectionsSub.setText("Cash, UPI & bank receipts collected");
        }

        // 7. Period Farmer Payments
        if (lblFarmerPayments != null) {
            lblFarmerPayments.setText(CurrencyFormatter.format(s.getPeriodFarmerPayments()));
        }
        if (lblFarmerPaymentsSub != null) {
            lblFarmerPaymentsSub.setText("Payments disbursed to farmers");
        }

        // Period Info Text
        if (lblPeriodInfo != null) {
            lblPeriodInfo.setText("Showing: " + s.getFilterOption().getDisplayName() +
                    " (" + DateTimeUtil.formatDate(s.getStartDate()) + " - " +
                    DateTimeUtil.formatDate(s.getEndDate()) + ")");
        }

        // Tables
        if (tblFarmerBills != null) {
            tblFarmerBills.setItems(FXCollections.observableArrayList(pkg.recentBills));
        }
        if (tblCustomerSales != null) {
            tblCustomerSales.setItems(FXCollections.observableArrayList(pkg.recentSales));
        }
        if (tblFarmerOutstanding != null) {
            tblFarmerOutstanding.setItems(FXCollections.observableArrayList(pkg.topFarmers));
        }
        if (tblCustomerOutstanding != null) {
            tblCustomerOutstanding.setItems(FXCollections.observableArrayList(pkg.topCustomers));
        }
    }

    private void setLoading(boolean loading) {
        if (progressSpinner != null) {
            progressSpinner.setVisible(loading);
            progressSpinner.setManaged(loading);
        }
        if (btnRefresh != null) {
            btnRefresh.setDisable(loading);
        }
        if (btnApplyFilter != null) {
            btnApplyFilter.setDisable(loading);
        }
        if (cmbDateFilter != null) {
            cmbDateFilter.setDisable(loading);
        }
        if (dpStartDate != null) {
            dpStartDate.setDisable(loading);
        }
        if (dpEndDate != null) {
            dpEndDate.setDisable(loading);
        }
    }

    private void showRecordDetails(String title, String content, ViewType targetModule) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText("Transaction Record Summary");
        alert.setContentText(content + "\n\nOpen the " + targetModule.getTitle() + " tab to edit, allocate payments, or print PDFs.");
        alert.showAndWait();
    }

    // --- Six Quick Action Handlers ---

    @FXML
    private void onQuickAddFarmer() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMERS);
    }

    @FXML
    private void onQuickCreateFarmerBill() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMER_BILLS);
    }

    @FXML
    private void onQuickFarmerPayment() {
        NavigationManager.getInstance().navigateTo(ViewType.PAYMENTS);
    }

    @FXML
    private void onQuickAddCustomer() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMERS);
    }

    @FXML
    private void onQuickCustomerSale() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_SALE);
    }

    @FXML
    private void onQuickCollectUdhari() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_LEDGER);
    }

    // --- Navigation Shortcuts ---

    @FXML
    private void onViewAllFarmerBills() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMER_BILLS);
    }

    @FXML
    private void onViewAllCustomerSales() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_SALE);
    }

    @FXML
    private void onViewAllFarmerLedger() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMER_LEDGER);
    }

    @FXML
    private void onViewAllCustomerLedger() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_LEDGER);
    }

    /**
     * DTO container for background query execution.
     */
    private static class DashboardDataPackage {
        final DashboardSummary summary;
        final List<RecentFarmerBill> recentBills;
        final List<RecentCustomerSale> recentSales;
        final List<OutstandingSummary> topFarmers;
        final List<OutstandingSummary> topCustomers;

        DashboardDataPackage(DashboardSummary summary,
                             List<RecentFarmerBill> recentBills,
                             List<RecentCustomerSale> recentSales,
                             List<OutstandingSummary> topFarmers,
                             List<OutstandingSummary> topCustomers) {
            this.summary = summary;
            this.recentBills = recentBills;
            this.recentSales = recentSales;
            this.topFarmers = topFarmers;
            this.topCustomers = topCustomers;
        }
    }
}
