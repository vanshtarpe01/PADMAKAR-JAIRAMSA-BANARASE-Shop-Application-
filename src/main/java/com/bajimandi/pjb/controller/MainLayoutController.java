package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.service.AuthenticationService;
import com.bajimandi.pjb.service.ShopSettingsService;
import com.bajimandi.pjb.service.UserSession;
import com.bajimandi.pjb.util.DateTimeUtil;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Controller for the main top-level layout of the Bajimandi Dalal Management System.
 * Hosts the fixed sidebar navigation, dynamic top header, and central content area.
 */
public class MainLayoutController {

    private static final Logger LOGGER = Logger.getLogger(MainLayoutController.class.getName());

    // --- Header Labels ---
    @FXML private Label lblPageTitle;
    @FXML private Label lblPageSubtitle;
    @FXML private Label lblHeaderDate;
    @FXML private Label lblUserName;
    @FXML private Label lblUserRole;

    // --- Content Area Container ---
    @FXML private StackPane contentArea;

    // --- Sidebar Navigation Buttons ---
    @FXML private Button btnNavDashboard;
    @FXML private Button btnNavFarmers;
    @FXML private Button btnNavFarmerBills;
    @FXML private Button btnNavPayments;
    @FXML private Button btnNavFarmerLedger;
    @FXML private Button btnNavCustomers;
    @FXML private Button btnNavCustomerSale;
    @FXML private Button btnNavCustomerLedger;
    @FXML private Button btnNavCommodities;
    @FXML private Button btnNavExpenseCategories;
    @FXML private Button btnNavReports;
    @FXML private Button btnNavBackup;
    @FXML private Button btnNavSettings;
    @FXML private Button btnLogout;

    private final Map<ViewType, Button> navButtonMap = new HashMap<>();

    @FXML
    public void initialize() {
        LOGGER.info("Initializing MainLayoutController...");

        // 1. Security Check: Redirect to login if unauthenticated
        if (!UserSession.getInstance().isAuthenticated()) {
            LOGGER.warning("Unauthenticated access to main layout. Redirecting to login.");
            Platform.runLater(() -> StageManager.getInstance().showLogin());
            return;
        }

        // 2. Populate current date formatted dd/MM/yyyy
        if (lblHeaderDate != null) {
            lblHeaderDate.setText("Date: " + DateTimeUtil.formatDate(LocalDate.now()));
        }

        // 3. Populate authenticated owner profile asynchronously
        refreshUserProfile();

        // 4. Map ViewTypes to their respective Sidebar Buttons
        mapNavButtons();

        // 5. Connect to NavigationManager
        NavigationManager.getInstance().init(this, contentArea);

        // 6. Default to Dashboard View
        NavigationManager.getInstance().navigateTo(ViewType.DASHBOARD);
    }

    public void refreshUserProfile() {
        if (lblHeaderDate != null) {
            lblHeaderDate.setText("Date: " + DateTimeUtil.formatDate(LocalDate.now()));
        }
        javafx.concurrent.Task<ShopSettings> task = new javafx.concurrent.Task<>() {
            @Override
            protected ShopSettings call() {
                return ShopSettingsService.getInstance().getShopSettings();
            }
        };
        task.setOnSucceeded(e -> applyUserProfile(task.getValue()));
        task.setOnFailed(e -> applyUserProfile(null));
        Thread t = new Thread(task, "header-profile-loader");
        t.setDaemon(true);
        t.start();
    }

    private void applyUserProfile(ShopSettings settings) {
        if (lblUserName != null) {
            if (settings != null && settings.getOwnerName() != null && !settings.getOwnerName().isBlank()) {
                lblUserName.setText(settings.getOwnerName());
            } else if (UserSession.getInstance().getUsername() != null) {
                lblUserName.setText(UserSession.getInstance().getUsername());
            } else {
                lblUserName.setText("Padmakar Jairamsa Banarase");
            }
        }
        if (lblUserRole != null) {
            lblUserRole.setText("Proprietor / Dalal");
        }
    }

    private void mapNavButtons() {
        if (btnNavDashboard != null) navButtonMap.put(ViewType.DASHBOARD, btnNavDashboard);
        if (btnNavFarmers != null) navButtonMap.put(ViewType.FARMERS, btnNavFarmers);
        if (btnNavFarmerBills != null) navButtonMap.put(ViewType.FARMER_BILLS, btnNavFarmerBills);
        if (btnNavPayments != null) navButtonMap.put(ViewType.PAYMENTS, btnNavPayments);
        if (btnNavFarmerLedger != null) navButtonMap.put(ViewType.FARMER_LEDGER, btnNavFarmerLedger);
        if (btnNavCustomers != null) navButtonMap.put(ViewType.CUSTOMERS, btnNavCustomers);
        if (btnNavCustomerSale != null) navButtonMap.put(ViewType.CUSTOMER_SALE, btnNavCustomerSale);
        if (btnNavCustomerLedger != null) navButtonMap.put(ViewType.CUSTOMER_LEDGER, btnNavCustomerLedger);
        if (btnNavCommodities != null) navButtonMap.put(ViewType.COMMODITIES, btnNavCommodities);
        if (btnNavExpenseCategories != null) navButtonMap.put(ViewType.EXPENSE_CATEGORIES, btnNavExpenseCategories);
        if (btnNavReports != null) navButtonMap.put(ViewType.REPORTS, btnNavReports);
        if (btnNavBackup != null) navButtonMap.put(ViewType.BACKUP_RESTORE, btnNavBackup);
        if (btnNavSettings != null) navButtonMap.put(ViewType.SETTINGS, btnNavSettings);
    }

    /**
     * Updates top header title and subtitle based on active view.
     *
     * @param title    Active module title.
     * @param subtitle Active module subtitle.
     */
    public void updateHeader(String title, String subtitle) {
        if (lblPageTitle != null) {
            lblPageTitle.setText(title);
        }
        if (lblPageSubtitle != null) {
            lblPageSubtitle.setText(subtitle);
        }
    }

    /**
     * Highlights the active sidebar button and unhighlights other buttons.
     *
     * @param activeView Active view type.
     */
    public void setActiveButton(ViewType activeView) {
        ViewType effective = activeView;
        if (effective != null && !navButtonMap.containsKey(effective)) {
            if (effective == ViewType.BACKUP_RESTORE && navButtonMap.containsKey(ViewType.SETTINGS)) {
                effective = ViewType.SETTINGS;
            } else if (effective == ViewType.EXPENSE_CATEGORIES && navButtonMap.containsKey(ViewType.COMMODITIES)) {
                effective = ViewType.COMMODITIES;
            } else if (effective == ViewType.FARMER_LEDGER && navButtonMap.containsKey(ViewType.FARMERS)) {
                effective = ViewType.FARMERS;
            } else if (effective == ViewType.CUSTOMER_PAYMENTS && navButtonMap.containsKey(ViewType.CUSTOMER_LEDGER)) {
                effective = ViewType.CUSTOMER_LEDGER;
            }
        }
        final ViewType targetView = effective;
        navButtonMap.forEach((viewType, button) -> {
            if (button != null) {
                button.getStyleClass().remove("active");
                if (viewType == targetView) {
                    if (!button.getStyleClass().contains("active")) {
                        button.getStyleClass().add("active");
                    }
                }
            }
        });
    }

    // --- Sidebar Navigation Action Handlers ---

    @FXML
    private void onNavDashboard() {
        NavigationManager.getInstance().navigateTo(ViewType.DASHBOARD);
    }

    @FXML
    private void onNavFarmers() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMERS);
    }

    @FXML
    private void onNavFarmerBills() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMER_BILLS);
    }

    @FXML
    private void onNavPayments() {
        NavigationManager.getInstance().navigateTo(ViewType.PAYMENTS);
    }

    @FXML
    private void onNavFarmerLedger() {
        NavigationManager.getInstance().navigateTo(ViewType.FARMER_LEDGER);
    }

    @FXML
    private void onNavCustomers() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMERS);
    }

    @FXML
    private void onNavCustomerSale() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_SALE);
    }

    @FXML
    private void onNavCustomerLedger() {
        NavigationManager.getInstance().navigateTo(ViewType.CUSTOMER_LEDGER);
    }

    @FXML
    private void onNavCommodities() {
        NavigationManager.getInstance().navigateTo(ViewType.COMMODITIES);
    }

    @FXML
    private void onNavExpenseCategories() {
        NavigationManager.getInstance().navigateTo(ViewType.EXPENSE_CATEGORIES);
    }

    @FXML
    private void onNavReports() {
        NavigationManager.getInstance().navigateTo(ViewType.REPORTS);
    }

    @FXML
    private void onNavBackup() {
        NavigationManager.getInstance().navigateTo(ViewType.BACKUP_RESTORE);
    }

    @FXML
    private void onNavSettings() {
        NavigationManager.getInstance().navigateTo(ViewType.SETTINGS);
    }

    @FXML
    private void onLogout() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Logout Confirmation");
        alert.setHeaderText("Log out of Bajimandi Dalal Management System?");
        alert.setContentText("Your authenticated session will be closed and you will be returned to the login screen.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            LOGGER.info("User confirmed logout. Clearing session and returning to Login screen.");
            AuthenticationService.getInstance().logout();
            NavigationManager.getInstance().clearCache();
            StageManager.getInstance().showLogin();
        }
    }
}
