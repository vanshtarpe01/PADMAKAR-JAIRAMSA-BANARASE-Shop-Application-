package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.model.CustomerActivityItem;
import com.bajimandi.pjb.model.CustomerFinancialSummary;
import com.bajimandi.pjb.service.CustomerService;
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
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Profile screen.
 * Displays personal details, credit policy, 5 financial KPI cards,
 * and recent transactions (sales invoices and payment receipts).
 */
public class CustomerProfileController {

    private static final Logger LOGGER = Logger.getLogger(CustomerProfileController.class.getName());

    // Top Header & Actions
    @FXML private Button btnBack;
    @FXML private Label lblCustomerName;
    @FXML private Label lblCustomerCode;
    @FXML private Label lblStatusBadge;
    @FXML private Label lblCustomerSubtitle;
    @FXML private Button btnEditCustomer;
    @FXML private Button btnToggleStatus;

    // 5 Financial KPI Summary Cards
    @FXML private Label lblOpeningBalance;
    @FXML private Label lblOpeningBalanceDate;
    @FXML private Label lblTotalSalesAmount;
    @FXML private Label lblFinalizedSalesCount;
    @FXML private Label lblInvoiceStatusBreakdown;
    @FXML private Label lblTotalReceipts;
    @FXML private Label lblOutstandingBalance;
    @FXML private Label lblCreditLimitWarning;
    @FXML private Label lblCustomerAdvance;

    // Left Card: Customer & Business Details
    @FXML private Label lblProfileId;
    @FXML private Label lblProfileCreated;
    @FXML private Label lblProfileName;
    @FXML private Label lblProfileBusiness;
    @FXML private Label lblProfileMobile;
    @FXML private Label lblProfileVillage;
    @FXML private Label lblProfileAddress;

    // Right Card: Credit Limit & Terms
    @FXML private Label lblProfileCreditBadge;
    @FXML private Label lblProfileCreditLimit;
    @FXML private Label lblProfileOutstanding;
    @FXML private Label lblProfileAvailableCredit;
    @FXML private Label lblProfileOpeningBalance;
    @FXML private Label lblProfileRiskMessage;

    // Recent Activity Table
    @FXML private Button btnViewFullLedger;
    @FXML private HBox boxActivityLoading;
    @FXML private TableView<CustomerActivityItem> tblActivity;
    @FXML private TableColumn<CustomerActivityItem, String> colActivityDate;
    @FXML private TableColumn<CustomerActivityItem, String> colActivityType;
    @FXML private TableColumn<CustomerActivityItem, String> colActivityRef;
    @FXML private TableColumn<CustomerActivityItem, String> colActivityDesc;
    @FXML private TableColumn<CustomerActivityItem, String> colActivityAmount;
    @FXML private TableColumn<CustomerActivityItem, String> colActivityStatus;

    private final CustomerService customerService = CustomerService.getInstance();
    private final ObservableList<CustomerActivityItem> activityList = FXCollections.observableArrayList();

    private Long currentCustomerId;
    private Customer currentCustomer;
    private CustomerFinancialSummary currentSummary;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerProfileController...");
        setupActivityTable();
    }

    private void setupActivityTable() {
        colActivityDate.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDate() != null ?
                        DateTimeUtil.formatDate(cellData.getValue().getDate()) : "-"));

        colActivityType.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getActivityType()));
        colActivityType.setCellFactory(col -> new TableCell<CustomerActivityItem, String>() {
            @Override
            protected void updateItem(String type, boolean empty) {
                super.updateItem(type, empty);
                if (empty || type == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label badge = new Label(type);
                    if ("SALE".equalsIgnoreCase(type)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-background-color: #eff6ff; -fx-text-fill: #1d4ed8; -fx-border-color: #bfdbfe; -fx-border-radius: 4px;");
                    } else if ("RECEIPT".equalsIgnoreCase(type)) {
                        badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-background-color: #f0fdf4; -fx-text-fill: #15803d; -fx-border-color: #bbf7d0; -fx-border-radius: 4px;");
                    } else {
                        badge.setStyle("-fx-font-size: 11px; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-background-color: #f1f5f9; -fx-text-fill: #475569;");
                    }
                    HBox box = new HBox(badge);
                    box.setAlignment(Pos.CENTER);
                    setGraphic(box);
                    setText(null);
                }
            }
        });

        colActivityRef.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getReferenceNumber()));

        colActivityDesc.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDescription()));

        colActivityAmount.setCellValueFactory(cellData ->
                new SimpleStringProperty(CurrencyFormatter.format(cellData.getValue().getAmount())));

        colActivityStatus.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getStatus()));
        colActivityStatus.setCellFactory(col -> new TableCell<CustomerActivityItem, String>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status);
                    setAlignment(Pos.CENTER);
                    if ("FINALIZED".equalsIgnoreCase(status) || "VALID".equalsIgnoreCase(status)) {
                        setStyle("-fx-text-fill: #15803d; -fx-font-weight: bold; -fx-font-size: 11px;");
                    } else if ("CANCELLED".equalsIgnoreCase(status) || "VOID".equalsIgnoreCase(status)) {
                        setStyle("-fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-font-size: 11px;");
                    } else {
                        setStyle("-fx-text-fill: #64748b; -fx-font-size: 11px;");
                    }
                }
            }
        });

        tblActivity.setItems(activityList);
    }

    /**
     * Loads the customer and associated financial profile asynchronously.
     *
     * @param customerId The ID of the customer to display.
     */
    public void loadCustomer(Long customerId) {
        if (customerId == null) {
            LOGGER.warning("Attempted to load customer profile with null ID.");
            return;
        }

        this.currentCustomerId = customerId;
        if (boxActivityLoading != null) {
            boxActivityLoading.setVisible(true);
            boxActivityLoading.setManaged(true);
        }

        Task<CustomerProfileData> loadTask = new Task<>() {
            @Override
            protected CustomerProfileData call() throws Exception {
                Optional<Customer> customerOpt = customerService.getCustomerById(customerId);
                if (customerOpt.isEmpty()) {
                    throw new IllegalArgumentException("Customer not found with ID: " + customerId);
                }
                Customer customer = customerOpt.get();
                CustomerFinancialSummary summary = customerService.getFinancialSummary(customerId);
                List<CustomerActivityItem> activities = customerService.getRecentActivities(customerId, 20);
                List<com.bajimandi.pjb.model.EligibleSaleInvoiceItem> eligible =
                        com.bajimandi.pjb.service.CustomerPaymentService.getInstance().getEligibleInvoicesForCustomer(customerId);

                return new CustomerProfileData(customer, summary, activities, eligible);
            }

            @Override
            protected void succeeded() {
                if (boxActivityLoading != null) {
                    boxActivityLoading.setVisible(false);
                    boxActivityLoading.setManaged(false);
                }
                CustomerProfileData data = getValue();
                populateProfile(data.customer, data.summary, data.activities, data.eligibleInvoices);
            }

            @Override
            protected void failed() {
                if (boxActivityLoading != null) {
                    boxActivityLoading.setVisible(false);
                    boxActivityLoading.setManaged(false);
                }
                Throwable ex = getException();
                LOGGER.log(Level.SEVERE, "Failed loading customer profile: " + ex.getMessage(), ex);
                showAlert(Alert.AlertType.ERROR, "Profile Error", "Could not load customer data: " + ex.getMessage());
            }
        };

        new Thread(loadTask).start();
    }

    private void populateProfile(Customer customer, CustomerFinancialSummary summary,
                                List<CustomerActivityItem> activities,
                                List<com.bajimandi.pjb.model.EligibleSaleInvoiceItem> eligibleInvoices) {
        this.currentCustomer = customer;
        this.currentSummary = summary;

        // Top Header
        lblCustomerName.setText(customer.getName());
        lblCustomerCode.setText(customer.getCustomerCode());

        if (customer.isActive()) {
            lblStatusBadge.setText("ACTIVE");
            lblStatusBadge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-border-color: #86efac; -fx-border-radius: 4px; -fx-background-radius: 4px; -fx-padding: 3px 8px; -fx-font-weight: bold; -fx-font-size: 11px;");
            btnToggleStatus.setText("🚫 Deactivate");
            btnToggleStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #be123c; -fx-border-color: #fecdd3; -fx-background-color: #fff1f2; -fx-border-radius: 6px; -fx-background-radius: 6px; -fx-cursor: hand;");
        } else {
            lblStatusBadge.setText("INACTIVE");
            lblStatusBadge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #64748b; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-background-radius: 4px; -fx-padding: 3px 8px; -fx-font-weight: bold; -fx-font-size: 11px;");
            btnToggleStatus.setText("✅ Activate");
            btnToggleStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #15803d; -fx-border-color: #bbf7d0; -fx-background-color: #f0fdf4; -fx-border-radius: 6px; -fx-background-radius: 6px; -fx-cursor: hand;");
        }

        StringBuilder subtitle = new StringBuilder();
        if (customer.getBusinessName() != null && !customer.getBusinessName().isBlank()) {
            subtitle.append(customer.getBusinessName()).append(" • ");
        }
        if (customer.getVillage() != null && !customer.getVillage().isBlank()) {
            subtitle.append(customer.getVillage()).append(" • ");
        }
        subtitle.append(customer.getFormattedMobile());
        lblCustomerSubtitle.setText(subtitle.toString());

        // 5 KPI Summary Cards
        lblOpeningBalance.setText(summary.getFormattedOpeningBalance());
        lblOpeningBalanceDate.setText(customer.getOpeningBalanceDate() != null ?
                "As of " + customer.getFormattedOpeningBalanceDate() : "As of registration");

        lblTotalSalesAmount.setText(summary.getFormattedTotalFinalizedSales());
        lblFinalizedSalesCount.setText(summary.getFinalizedSalesCount() + " finalized invoices");

        if (lblInvoiceStatusBreakdown != null) {
            int unpaid = 0;
            int partial = 0;
            if (eligibleInvoices != null) {
                for (com.bajimandi.pjb.model.EligibleSaleInvoiceItem item : eligibleInvoices) {
                    if (item.getPreviouslyPaid() == null || item.getPreviouslyPaid().compareTo(BigDecimal.ZERO) == 0) {
                        unpaid++;
                    } else {
                        partial++;
                    }
                }
            }
            lblInvoiceStatusBreakdown.setText(String.format("%d unpaid • %d partially paid", unpaid, partial));
        }

        lblTotalReceipts.setText(summary.getFormattedTotalReceipts());

        lblOutstandingBalance.setText(summary.getFormattedOutstandingBalance());
        lblCustomerAdvance.setText(summary.getFormattedCustomerAdvance());

        // Left Card: Details
        lblProfileId.setText(customer.getCustomerCode());
        lblProfileCreated.setText(customer.getFormattedCreatedDate());
        lblProfileName.setText(customer.getName());
        lblProfileBusiness.setText(customer.getBusinessName() != null && !customer.getBusinessName().isBlank() ?
                customer.getBusinessName() : "-");
        lblProfileMobile.setText(customer.getFormattedMobile());
        lblProfileVillage.setText(customer.getVillage() != null && !customer.getVillage().isBlank() ?
                customer.getVillage() : "-");
        lblProfileAddress.setText(customer.getAddress() != null && !customer.getAddress().isBlank() ?
                customer.getAddress() : "-");

        // Right Card: Credit Limit & Terms
        lblProfileOpeningBalance.setText(summary.getFormattedOpeningBalance());
        lblProfileOutstanding.setText(summary.getFormattedOutstandingBalance());

        if (summary.hasCreditLimit()) {
            lblProfileCreditLimit.setText(CurrencyFormatter.format(summary.getCreditLimit()));

            if (summary.isCreditExceeded()) {
                BigDecimal excess = summary.getOutstandingBalance().subtract(summary.getCreditLimit());
                lblProfileCreditBadge.setText("EXCEEDED");
                lblProfileCreditBadge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-border-color: #fca5a5; -fx-border-radius: 4px; -fx-background-radius: 4px; -fx-padding: 3px 8px; -fx-font-weight: bold; -fx-font-size: 11px;");
                lblCreditLimitWarning.setText("⚠️ Exceeded by " + CurrencyFormatter.format(excess));
                lblProfileAvailableCredit.setText("₹ 0.00 (Limit Exceeded)");
                lblProfileAvailableCredit.setStyle("-fx-font-weight: bold; -fx-text-fill: #b91c1c;");
                lblProfileRiskMessage.setText("Warning: Outstanding balance exceeds approved credit limit by " + CurrencyFormatter.format(excess) + ".");
                lblProfileRiskMessage.setStyle("-fx-text-fill: #b91c1c; -fx-font-weight: bold;");
            } else {
                lblProfileCreditBadge.setText("WITHIN LIMIT");
                lblProfileCreditBadge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-border-color: #86efac; -fx-border-radius: 4px; -fx-background-radius: 4px; -fx-padding: 3px 8px; -fx-font-weight: bold; -fx-font-size: 11px;");
                lblCreditLimitWarning.setText("Within approved limit");
                lblProfileAvailableCredit.setText(CurrencyFormatter.format(summary.getAvailableCredit()));
                lblProfileAvailableCredit.setStyle("-fx-font-weight: bold; -fx-text-fill: #15803d;");
                lblProfileRiskMessage.setText("Account in good credit standing. Credit headroom available.");
                lblProfileRiskMessage.setStyle("-fx-text-fill: #15803d;");
            }
        } else {
            lblProfileCreditLimit.setText("No Limit (मर्यादा नाही)");
            lblProfileCreditBadge.setText("UNLIMITED");
            lblProfileCreditBadge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #475569; -fx-border-color: #cbd5e1; -fx-border-radius: 4px; -fx-background-radius: 4px; -fx-padding: 3px 8px; -fx-font-weight: bold; -fx-font-size: 11px;");
            lblCreditLimitWarning.setText("No limit configured");
            lblProfileAvailableCredit.setText("Unlimited (अमर्यादित)");
            lblProfileAvailableCredit.setStyle("-fx-font-weight: bold; -fx-text-fill: #0284c7;");
            lblProfileRiskMessage.setText("Owner has not configured a strict credit ceiling for this buyer.");
            lblProfileRiskMessage.setStyle("-fx-text-fill: #64748b;");
        }

        // Activity Table
        activityList.setAll(activities);
    }

    // --- Actions ---

    @FXML
    private void handleBack() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMERS);
    }

    @FXML
    private void handleEditCustomer() {
        if (currentCustomer == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-form-dialog.fxml"));
            Parent root = loader.load();

            CustomerFormDialogController controller = loader.getController();
            controller.setCustomer(currentCustomer);
            controller.setOnSaveSuccess(saved -> loadCustomer(currentCustomerId));

            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Edit Customer Details - " + currentCustomer.getName());
            stage.setScene(new Scene(root));
            stage.setResizable(true);
            stage.setMinWidth(720);
            stage.setMinHeight(580);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer edit modal: " + e.getMessage(), e);
            showAlert(Alert.AlertType.ERROR, "Dialog Error", "Could not open edit dialog: " + e.getMessage());
        }
    }

    @FXML
    private void handleToggleStatus() {
        if (currentCustomer == null || currentCustomerId == null) return;

        boolean isCurrentlyActive = currentCustomer.isActive();
        String actionName = isCurrentlyActive ? "Deactivate" : "Activate";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(actionName + " Customer");
        confirm.setHeaderText(actionName + " Customer Account - " + currentCustomer.getName());
        if (isCurrentlyActive) {
            confirm.setContentText("Deactivating will hide this customer from daily sales autocomplete.\nAll outstanding balances, invoices, and payment history will be preserved.\n\nProceed with deactivation?");
        } else {
            confirm.setContentText("Reactivating will make this customer available for daily produce billing.\n\nProceed with activation?");
        }

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            Task<Boolean> task = new Task<>() {
                @Override
                protected Boolean call() throws Exception {
                    if (isCurrentlyActive) {
                        return customerService.deactivateCustomer(currentCustomerId);
                    } else {
                        return customerService.reactivateCustomer(currentCustomerId);
                    }
                }

                @Override
                protected void succeeded() {
                    boolean success = getValue();
                    if (success) {
                        loadCustomer(currentCustomerId);
                    } else {
                        showAlert(Alert.AlertType.ERROR, "Status Error", "Failed to update customer status.");
                    }
                }

                @Override
                protected void failed() {
                    Throwable ex = getException();
                    LOGGER.log(Level.SEVERE, "Failed status update: " + ex.getMessage(), ex);
                    showAlert(Alert.AlertType.ERROR, "Status Error", "Error updating status: " + ex.getMessage());
                }
            };
            new Thread(task).start();
        }
    }

    @FXML
    private void handleRecordPayment() {
        if (currentCustomer == null) return;
        NavigationManager.getInstance().showCustomerPaymentDialog(currentCustomer, () -> loadCustomer(currentCustomerId));
    }

    @FXML
    private void handleViewPaymentHistory() {
        if (currentCustomerId == null) return;
        NavigationManager.getInstance().navigateToCustomerPayments(currentCustomerId);
    }

    @FXML
    private void handleViewInvoices() {
        if (currentCustomerId == null) return;
        NavigationManager.getInstance().navigateToCustomerSales(currentCustomerId);
    }

    @FXML
    private void handleViewFullLedger() {
        if (currentCustomerId == null) return;
        NavigationManager.getInstance().navigateToCustomerLedger(currentCustomerId);
    }

    private void showAlert(Alert.AlertType alertType, String title, String content) {
        Platform.runLater(() -> {
            Alert alert = new Alert(alertType);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(content);
            alert.showAndWait();
        });
    }

    // Helper carrier record
    private static class CustomerProfileData {
        final Customer customer;
        final CustomerFinancialSummary summary;
        final List<CustomerActivityItem> activities;
        final List<com.bajimandi.pjb.model.EligibleSaleInvoiceItem> eligibleInvoices;

        CustomerProfileData(Customer customer, CustomerFinancialSummary summary,
                            List<CustomerActivityItem> activities,
                            List<com.bajimandi.pjb.model.EligibleSaleInvoiceItem> eligibleInvoices) {
            this.customer = customer;
            this.summary = summary;
            this.activities = activities;
            this.eligibleInvoices = eligibleInvoices;
        }
    }
}

