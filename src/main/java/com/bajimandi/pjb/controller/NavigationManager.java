package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.service.UserSession;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.io.IOException;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Coordinates view transitions and navigation state in the Bajimandi Dalal Management System.
 * Replaces the content inside the main content area StackPane without recreating stages or scenes.
 */
public class NavigationManager {

    private static final Logger LOGGER = Logger.getLogger(NavigationManager.class.getName());
    private static final NavigationManager INSTANCE = new NavigationManager();

    private static final String DASHBOARD_FXML = "/com/bajimandi/pjb/view/fxml/dashboard.fxml";
    private static final String SETTINGS_FXML = "/com/bajimandi/pjb/view/fxml/shop-settings.fxml";
    private static final String FARMER_LIST_FXML = "/com/bajimandi/pjb/view/fxml/farmer-list.fxml";
    private static final String FARMER_PROFILE_FXML = "/com/bajimandi/pjb/view/fxml/farmer-profile.fxml";
    private static final String COMMODITIES_FXML = "/com/bajimandi/pjb/view/fxml/commodities.fxml";
    private static final String EXPENSE_CATEGORIES_FXML = "/com/bajimandi/pjb/view/fxml/expense-categories.fxml";
    private static final String FARMER_BILLS_FXML = "/com/bajimandi/pjb/view/fxml/farmer-bills.fxml";
    private static final String FARMER_PAYMENTS_FXML = "/com/bajimandi/pjb/view/fxml/farmer-payments.fxml";
    private static final String FARMER_LEDGER_FXML = "/com/bajimandi/pjb/view/fxml/farmer-ledger.fxml";
    private static final String CUSTOMERS_FXML = "/com/bajimandi/pjb/view/fxml/customers.fxml";
    private static final String CUSTOMER_PROFILE_FXML = "/com/bajimandi/pjb/view/fxml/customer-profile.fxml";
    private static final String CUSTOMER_SALES_FXML = "/com/bajimandi/pjb/view/fxml/customer-sales.fxml";
    private static final String CUSTOMER_PAYMENTS_FXML = "/com/bajimandi/pjb/view/fxml/customer-payments.fxml";
    private static final String CUSTOMER_LEDGER_FXML = "/com/bajimandi/pjb/view/fxml/customer-ledger.fxml";
    private static final String REPORTS_FXML = "/com/bajimandi/pjb/view/fxml/reports.fxml";
    private static final String BACKUP_RESTORE_FXML = "/com/bajimandi/pjb/view/fxml/backup-settings.fxml";

    private MainLayoutController mainLayoutController;
    private StackPane contentArea;
    private ViewType currentView;

    // View cache to preserve state and avoid re-parsing FXML continuously
    private Node cachedDashboardView;
    private DashboardController dashboardController;
    private Node cachedSettingsView;
    private ShopSettingsController shopSettingsController;
    private Node cachedFarmerListView;
    private FarmerListController farmerListController;
    private Node cachedCommoditiesView;
    private CommodityController commodityController;
    private Node cachedExpenseCategoriesView;
    private ExpenseCategoryController expenseCategoryController;
    private Node cachedFarmerBillsView;
    private FarmerBillingController farmerBillingController;
    private Node cachedFarmerPaymentsView;
    private FarmerPaymentController farmerPaymentController;
    private Node cachedFarmerLedgerView;
    private FarmerLedgerController farmerLedgerController;
    private Node cachedCustomersView;
    private CustomerController customerController;
    private Node cachedCustomerSalesView;
    private CustomerSaleListController customerSaleListController;
    private Node cachedCustomerPaymentsView;
    private CustomerPaymentHistoryController customerPaymentHistoryController;
    private Node cachedCustomerLedgerView;
    private CustomerLedgerController customerLedgerController;
    private Node cachedReportsView;
    private ReportController reportController;
    private Node cachedBackupRestoreView;
    private BackupController backupController;

    private NavigationManager() {
        // Private singleton constructor
    }

    public static NavigationManager getInstance() {
        return INSTANCE;
    }

    /**
     * Initializes the NavigationManager with layout dependencies.
     *
     * @param controller  The top-level main layout controller.
     * @param contentPane The center content StackPane.
     */
    public void init(MainLayoutController controller, StackPane contentPane) {
        this.mainLayoutController = controller;
        this.contentArea = contentPane;
        LOGGER.info("NavigationManager initialized with MainLayoutController.");
    }

    /**
     * Navigates to the specified ViewType.
     * Enforces active user session check to prevent unauthorized view access.
     *
     * @param viewType Target view to display.
     */
    public void navigateTo(ViewType viewType) {
        if (viewType == null) {
            LOGGER.warning("Cannot navigate to null ViewType.");
            return;
        }

        // Security check: must have active user session
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to " + viewType + ". Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        if (contentArea == null) {
            LOGGER.severe("Content area not set in NavigationManager.");
            return;
        }

        try {
            Node targetNode;

            if (viewType.isDashboard()) {
                if (cachedDashboardView == null) {
                    URL fxmlUrl = getClass().getResource(DASHBOARD_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + DASHBOARD_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedDashboardView = loader.load();
                    dashboardController = loader.getController();
                } else if (dashboardController != null) {
                    dashboardController.onRefresh();
                }
                targetNode = cachedDashboardView;

            } else if (viewType == ViewType.SETTINGS) {
                // Shop Settings screen
                if (cachedSettingsView == null) {
                    URL fxmlUrl = getClass().getResource(SETTINGS_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + SETTINGS_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedSettingsView = loader.load();
                    shopSettingsController = loader.getController();
                } else if (shopSettingsController != null) {
                    shopSettingsController.loadSettings();
                }
                targetNode = cachedSettingsView;

            } else if (viewType == ViewType.FARMERS) {
                // Farmers Directory list screen
                if (cachedFarmerListView == null) {
                    URL fxmlUrl = getClass().getResource(FARMER_LIST_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + FARMER_LIST_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedFarmerListView = loader.load();
                    farmerListController = loader.getController();
                } else if (farmerListController != null) {
                    farmerListController.loadFarmersAsync();
                }
                targetNode = cachedFarmerListView;

            } else if (viewType == ViewType.COMMODITIES) {
                // Commodities Master screen
                if (cachedCommoditiesView == null) {
                    URL fxmlUrl = getClass().getResource(COMMODITIES_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + COMMODITIES_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedCommoditiesView = loader.load();
                    commodityController = loader.getController();
                } else if (commodityController != null) {
                    commodityController.loadCommoditiesAsync();
                }
                targetNode = cachedCommoditiesView;

            } else if (viewType == ViewType.EXPENSE_CATEGORIES) {
                // Expense Categories screen
                if (cachedExpenseCategoriesView == null) {
                    URL fxmlUrl = getClass().getResource(EXPENSE_CATEGORIES_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + EXPENSE_CATEGORIES_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedExpenseCategoriesView = loader.load();
                    expenseCategoryController = loader.getController();
                } else if (expenseCategoryController != null) {
                    expenseCategoryController.loadExpenseCategoriesAsync();
                }
                targetNode = cachedExpenseCategoriesView;

            } else if (viewType == ViewType.FARMER_BILLS) {
                // Farmer Bills (Patti) Directory screen
                if (cachedFarmerBillsView == null) {
                    URL fxmlUrl = getClass().getResource(FARMER_BILLS_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + FARMER_BILLS_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedFarmerBillsView = loader.load();
                    farmerBillingController = loader.getController();
                } else if (farmerBillingController != null) {
                    farmerBillingController.refreshOnShow();
                }
                targetNode = cachedFarmerBillsView;

            } else if (viewType == ViewType.PAYMENTS) {
                // Farmer Payments Directory screen
                if (cachedFarmerPaymentsView == null) {
                    URL fxmlUrl = getClass().getResource(FARMER_PAYMENTS_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + FARMER_PAYMENTS_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedFarmerPaymentsView = loader.load();
                    farmerPaymentController = loader.getController();
                } else if (farmerPaymentController != null) {
                    farmerPaymentController.refreshOnShow();
                }
                targetNode = cachedFarmerPaymentsView;

            } else if (viewType == ViewType.FARMER_LEDGER) {
                // Farmer Ledger Statement screen
                if (cachedFarmerLedgerView == null) {
                    URL fxmlUrl = getClass().getResource(FARMER_LEDGER_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + FARMER_LEDGER_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedFarmerLedgerView = loader.load();
                    farmerLedgerController = loader.getController();
                } else if (farmerLedgerController != null) {
                    farmerLedgerController.refreshOnShow();
                }
                targetNode = cachedFarmerLedgerView;

            } else if (viewType == ViewType.CUSTOMERS) {
                // Customers & Buyers Directory screen
                if (cachedCustomersView == null) {
                    URL fxmlUrl = getClass().getResource(CUSTOMERS_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + CUSTOMERS_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedCustomersView = loader.load();
                    customerController = loader.getController();
                } else if (customerController != null) {
                    customerController.loadCustomersAsync();
                }
                targetNode = cachedCustomersView;

            } else if (viewType == ViewType.CUSTOMER_SALE) {
                // Customer Sales & Udhari Directory screen
                if (cachedCustomerSalesView == null) {
                    URL fxmlUrl = getClass().getResource(CUSTOMER_SALES_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + CUSTOMER_SALES_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedCustomerSalesView = loader.load();
                    customerSaleListController = loader.getController();
                } else if (customerSaleListController != null) {
                    customerSaleListController.refreshOnShow();
                }
                targetNode = cachedCustomerSalesView;

            } else if (viewType == ViewType.CUSTOMER_PAYMENTS) {
                // Customer Payments Directory screen
                if (cachedCustomerPaymentsView == null) {
                    URL fxmlUrl = getClass().getResource(CUSTOMER_PAYMENTS_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + CUSTOMER_PAYMENTS_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedCustomerPaymentsView = loader.load();
                    customerPaymentHistoryController = loader.getController();
                } else if (customerPaymentHistoryController != null) {
                    customerPaymentHistoryController.refreshOnShow();
                }
                targetNode = cachedCustomerPaymentsView;

            } else if (viewType == ViewType.CUSTOMER_LEDGER) {
                // Customer Udhari Ledger screen
                if (cachedCustomerLedgerView == null) {
                    URL fxmlUrl = getClass().getResource(CUSTOMER_LEDGER_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + CUSTOMER_LEDGER_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedCustomerLedgerView = loader.load();
                    customerLedgerController = loader.getController();
                } else if (customerLedgerController != null) {
                    customerLedgerController.refreshOnShow();
                }
                targetNode = cachedCustomerLedgerView;

            } else if (viewType == ViewType.REPORTS) {
                // Business Reports & Intelligence screen
                if (cachedReportsView == null) {
                    URL fxmlUrl = getClass().getResource(REPORTS_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + REPORTS_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedReportsView = loader.load();
                    reportController = loader.getController();
                } else if (reportController != null) {
                    reportController.refreshOnShow();
                }
                targetNode = cachedReportsView;

            } else if (viewType == ViewType.BACKUP_RESTORE) {
                // Database Backup & Restore screen
                if (cachedBackupRestoreView == null) {
                    URL fxmlUrl = getClass().getResource(BACKUP_RESTORE_FXML);
                    if (fxmlUrl == null) {
                        throw new IllegalStateException("FXML not found at: " + BACKUP_RESTORE_FXML);
                    }
                    FXMLLoader loader = new FXMLLoader(fxmlUrl);
                    cachedBackupRestoreView = loader.load();
                    backupController = loader.getController();
                } else if (backupController != null) {
                    backupController.loadConfigAndMetrics();
                    backupController.loadHistoryAsync();
                }
                targetNode = cachedBackupRestoreView;

            } else {
                throw new IllegalStateException("Unhandled navigation view: " + viewType);
            }

            // Replace content in contentArea
            contentArea.getChildren().setAll(targetNode);
            this.currentView = viewType;

            // Update header and active sidebar state
            if (mainLayoutController != null) {
                mainLayoutController.updateHeader(viewType.getTitle(), viewType.getSubtitle());
                mainLayoutController.setActiveButton(viewType);
            }

            LOGGER.info("Successfully navigated to view: " + viewType.name());

        } catch (IOException | IllegalStateException e) {
            LOGGER.log(Level.SEVERE, "Failed to navigate to view " + viewType.name() + ": " + e.getMessage(), e);
            Label errorLabel = new Label("Unable to load view: " + viewType.getTitle() + "\n" + e.getMessage());
            errorLabel.setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-padding: 20px;");
            contentArea.getChildren().setAll(errorLabel);
        }
    }

    public ViewType getCurrentView() {
        return currentView;
    }

    /**
     * Navigates directly to the Farmer Profile view for the specified farmer.
     *
     * @param farmerId The farmer ID to load.
     */
    public void navigateToFarmerProfile(Long farmerId) {
        if (farmerId == null) {
            LOGGER.warning("Cannot navigate to null farmer ID profile.");
            return;
        }

        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to farmer profile. Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        if (contentArea == null) {
            LOGGER.severe("Content area not set in NavigationManager.");
            return;
        }

        try {
            URL fxmlUrl = getClass().getResource(FARMER_PROFILE_FXML);
            if (fxmlUrl == null) {
                throw new IllegalStateException("FXML not found at: " + FARMER_PROFILE_FXML);
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Node profileNode = loader.load();
            FarmerProfileController profileController = loader.getController();
            profileController.loadFarmer(farmerId);

            contentArea.getChildren().setAll(profileNode);
            this.currentView = ViewType.FARMERS;

            if (mainLayoutController != null) {
                mainLayoutController.setActiveButton(ViewType.FARMERS);
            }

            LOGGER.info("Navigated to farmer profile for ID: " + farmerId);

        } catch (IOException | IllegalStateException e) {
            LOGGER.log(Level.SEVERE, "Failed loading farmer profile for ID " + farmerId + ": " + e.getMessage(), e);
            Label errorLabel = new Label("Unable to load farmer profile:\n" + e.getMessage());
            errorLabel.setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-padding: 20px;");
            contentArea.getChildren().setAll(errorLabel);
        }
    }

    /**
     * Navigates directly to the Farmer Ledger view and preloads the statement for the specified farmer.
     *
     * @param farmerId The farmer ID whose ledger should be loaded.
     */
    public void navigateToFarmerLedger(Long farmerId) {
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to farmer ledger. Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        navigateTo(ViewType.FARMER_LEDGER);
        if (farmerLedgerController != null && farmerId != null) {
            farmerLedgerController.loadFarmerLedger(farmerId);
        }
    }

    /**
     * Navigates directly to the Customer Profile view for the specified customer.
     *
     * @param customerId The customer ID to load.
     */
    public void navigateToCustomerProfile(Long customerId) {
        if (customerId == null) {
            LOGGER.warning("Cannot navigate to null customer ID profile.");
            return;
        }

        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to customer profile. Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        if (contentArea == null) {
            LOGGER.severe("Content area not set in NavigationManager.");
            return;
        }

        try {
            URL fxmlUrl = getClass().getResource(CUSTOMER_PROFILE_FXML);
            if (fxmlUrl == null) {
                throw new IllegalStateException("FXML not found at: " + CUSTOMER_PROFILE_FXML);
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Node profileNode = loader.load();
            CustomerProfileController profileController = loader.getController();
            profileController.loadCustomer(customerId);

            contentArea.getChildren().setAll(profileNode);
            this.currentView = ViewType.CUSTOMERS;

            if (mainLayoutController != null) {
                mainLayoutController.setActiveButton(ViewType.CUSTOMERS);
            }

            LOGGER.info("Navigated to customer profile for ID: " + customerId);

        } catch (IOException | IllegalStateException e) {
            LOGGER.log(Level.SEVERE, "Failed loading customer profile for ID " + customerId + ": " + e.getMessage(), e);
            Label errorLabel = new Label("Unable to load customer profile:\n" + e.getMessage());
            errorLabel.setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-padding: 20px;");
            contentArea.getChildren().setAll(errorLabel);
        }
    }

    /**
     * Navigates directly to the Customer Ledger view for the specified customer.
     *
     * @param customerId The customer ID whose ledger should be loaded.
     */
    public void navigateToCustomerLedger(Long customerId) {
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to customer ledger. Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        navigateTo(ViewType.CUSTOMER_LEDGER);
        if (customerLedgerController != null && customerId != null) {
            customerLedgerController.selectCustomer(customerId);
        }
    }

    /**
     * Navigates directly to the Customer Payments History view filtered to a specific customer.
     *
     * @param customerId The customer ID whose payments should be filtered.
     */
    public void navigateToCustomerPayments(Long customerId) {
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to customer payments. Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        navigateTo(ViewType.CUSTOMER_PAYMENTS);
        if (customerPaymentHistoryController != null && customerId != null) {
            customerPaymentHistoryController.filterByCustomer(customerId);
        }
    }

    /**
     * Navigates directly to the Customer Sales view filtered to a specific customer.
     *
     * @param customerId The customer ID whose sales invoices should be viewed.
     */
    public void navigateToCustomerSales(Long customerId) {
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized navigation attempt to customer sales. Redirecting to login.");
            StageManager.getInstance().showLogin();
            return;
        }

        navigateTo(ViewType.CUSTOMER_SALE);
        if (customerSaleListController != null && customerId != null) {
            customerSaleListController.filterByCustomer(customerId);
        }
    }

    /**
     * Opens the Record Customer Payment dialog prefilled with the specified customer.
     *
     * @param customer   Customer entity to preselect.
     * @param onComplete Callback invoked when payment is successfully saved.
     */
    public void showCustomerPaymentDialog(com.bajimandi.pjb.model.Customer customer, Runnable onComplete) {
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthorized attempt to open customer payment dialog.");
            StageManager.getInstance().showLogin();
            return;
        }
        try {
            URL fxmlUrl = getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-payment-form-dialog.fxml");
            if (fxmlUrl == null) {
                throw new IllegalStateException("FXML not found: customer-payment-form-dialog.fxml");
            }
            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            javafx.scene.Parent root = loader.load();

            CustomerPaymentController controller = loader.getController();
            if (customer != null) {
                controller.preselectCustomer(customer);
            }
            if (onComplete != null) {
                controller.setOnSaveSuccess(saved -> onComplete.run());
            }

            javafx.stage.Stage stage = new javafx.stage.Stage();
            stage.setTitle("Record Customer Payment (Internal)");
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            StageManager.getInstance().configureModalStage(stage, root, 960, 710, 760, 560);
            stage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer payment dialog: " + e.getMessage(), e);
        }
    }

    public void refreshHeaderProfile() {
        if (mainLayoutController != null) {
            mainLayoutController.refreshUserProfile();
        }
    }

    /**
     * Clears cached views when a full UI refresh or session reload is desired.
     */
    public void clearCache() {
        currentView = null;
        cachedDashboardView = null;
        dashboardController = null;
        cachedSettingsView = null;
        shopSettingsController = null;
        cachedFarmerListView = null;
        farmerListController = null;
        cachedCommoditiesView = null;
        commodityController = null;
        cachedExpenseCategoriesView = null;
        expenseCategoryController = null;
        cachedFarmerBillsView = null;
        farmerBillingController = null;
        cachedFarmerPaymentsView = null;
        farmerPaymentController = null;
        cachedFarmerLedgerView = null;
        farmerLedgerController = null;
        cachedCustomersView = null;
        customerController = null;
        cachedCustomerSalesView = null;
        customerSaleListController = null;
        cachedCustomerPaymentsView = null;
        customerPaymentHistoryController = null;
        cachedCustomerLedgerView = null;
        customerLedgerController = null;
        cachedReportsView = null;
        reportController = null;
        cachedBackupRestoreView = null;
        backupController = null;
        LOGGER.info("NavigationManager view cache cleared.");
    }

    public ReportController getReportController() {
        return reportController;
    }
}
