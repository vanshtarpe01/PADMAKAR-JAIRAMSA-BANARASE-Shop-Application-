package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Customer;
import com.bajimandi.pjb.service.CustomerService;
import com.bajimandi.pjb.validation.CustomerValidator;
import com.bajimandi.pjb.validation.ValidationResult;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Registration and Edit modal dialog.
 * Handles validation, optional credit limit configuration, non-negative opening balances,
 * duplicate warnings, and structured audit logs.
 */
public class CustomerFormDialogController {

    private static final Logger LOGGER = Logger.getLogger(CustomerFormDialogController.class.getName());

    // --- Header & Banners ---
    @FXML private Label lblDialogTitle;
    @FXML private Label lblDialogSubtitle;
    @FXML private Label lblCustomerCodeBadge;
    @FXML private VBox bannerError;
    @FXML private Label lblErrorMessage;
    @FXML private VBox bannerDuplicateWarning;
    @FXML private Label lblDuplicateWarningText;

    // --- Form Controls ---
    @FXML private TextField txtName;
    @FXML private TextField txtMobile;
    @FXML private TextField txtBusinessName;
    @FXML private TextField txtVillage;
    @FXML private TextArea txtAddress;

    @FXML private CheckBox chkNoCreditLimit;
    @FXML private TextField txtCreditLimit;
    @FXML private ComboBox<String> cmbStatus;

    @FXML private TextField txtOpeningBalance;
    @FXML private DatePicker dpOpeningBalanceDate;

    @FXML private Button btnCancel;
    @FXML private Button btnSave;

    // --- Services & State ---
    private final CustomerService customerService = CustomerService.getInstance();
    private Customer currentCustomer;
    private boolean isEditMode = false;
    private Consumer<Customer> onSaveSuccess;

    @FXML
    public void initialize() {
        LOGGER.info("Initializing CustomerFormDialogController...");

        cmbStatus.setItems(FXCollections.observableArrayList("ACTIVE", "INACTIVE"));
        cmbStatus.setValue("ACTIVE");

        dpOpeningBalanceDate.setValue(LocalDate.now());
        txtOpeningBalance.setText("0.00");

        // Credit Limit Checkbox binding
        chkNoCreditLimit.selectedProperty().addListener((obs, oldV, isNoLimit) -> {
            if (isNoLimit) {
                txtCreditLimit.clear();
                txtCreditLimit.setDisable(true);
            } else {
                txtCreditLimit.setDisable(false);
            }
        });

        // Duplicate checking on Name or Mobile changes (debounced + guarded)
        dupCheckDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(280));
        dupCheckDebounce.setOnFinished(e -> runDuplicateCheckAsync());
        txtName.textProperty().addListener((obs, oldV, newV) -> dupCheckDebounce.playFromStart());
        txtMobile.textProperty().addListener((obs, oldV, newV) -> dupCheckDebounce.playFromStart());
    }

    private javafx.animation.PauseTransition dupCheckDebounce;
    private final java.util.concurrent.atomic.AtomicLong dupCheckSeq = new java.util.concurrent.atomic.AtomicLong(0);

    public void setCustomer(Customer customer) {
        this.currentCustomer = customer;
        this.isEditMode = (customer != null && customer.getId() != null);

        if (isEditMode) {
            lblDialogTitle.setText("Edit Customer Profile");
            lblDialogSubtitle.setText("Update contact info, credit limits, or correct opening balance for " + customer.getName());
            lblCustomerCodeBadge.setText(customer.getCustomerCode());
            btnSave.setText("Update Customer");

            txtName.setText(customer.getName());
            txtMobile.setText(customer.getMobile() != null ? customer.getMobile() : "");
            txtBusinessName.setText(customer.getBusinessName() != null ? customer.getBusinessName() : "");
            txtVillage.setText(customer.getVillage() != null ? customer.getVillage() : "");
            txtAddress.setText(customer.getAddress() != null ? customer.getAddress() : "");

            if (customer.getCreditLimit() != null) {
                chkNoCreditLimit.setSelected(false);
                txtCreditLimit.setText(customer.getCreditLimit().toPlainString());
                txtCreditLimit.setDisable(false);
            } else {
                chkNoCreditLimit.setSelected(true);
                txtCreditLimit.clear();
                txtCreditLimit.setDisable(true);
            }

            cmbStatus.setValue(customer.getStatus());

            txtOpeningBalance.setText(customer.getOpeningBalance() != null ? customer.getOpeningBalance().toPlainString() : "0.00");
            dpOpeningBalanceDate.setValue(customer.getOpeningBalanceDate());

        } else {
            lblDialogTitle.setText("Register New Customer");
            lblDialogSubtitle.setText("Create wholesale buyer profiles, configure credit limits, and set opening balances");
            lblCustomerCodeBadge.setText("C----");
            btnSave.setText("Save Customer");
            chkNoCreditLimit.setSelected(true);
            txtCreditLimit.setDisable(true);
        }
    }

    public void setOnSaveSuccess(Consumer<Customer> callback) {
        this.onSaveSuccess = callback;
    }

    private void runDuplicateCheckAsync() {
        String name = txtName.getText();
        String mobile = txtMobile.getText();

        if ((name == null || name.isBlank()) && (mobile == null || mobile.isBlank())) {
            hideDuplicateWarning();
            return;
        }

        final long seq = dupCheckSeq.incrementAndGet();
        final String normMobile = (mobile != null && !mobile.isBlank()) ? mobile.replaceAll("[\\s-]", "").trim() : mobile;
        Long excludeId = (currentCustomer != null) ? currentCustomer.getId() : null;
        Task<List<Customer>> task = new Task<>() {
            @Override
            protected List<Customer> call() throws Exception {
                return customerService.findDuplicates(name, normMobile, excludeId);
            }
        };

        task.setOnSucceeded(e -> {
            if (dupCheckSeq.get() != seq) return;
            List<Customer> duplicates = task.getValue();
            if (duplicates != null && !duplicates.isEmpty()) {
                Customer first = duplicates.get(0);
                String msg = String.format("A customer with name '%s' or mobile '%s' already exists (%s - %s). You can still proceed if this is a distinct customer.",
                        first.getName(), first.getMobile() != null ? first.getMobile() : "N/A",
                        first.getCustomerCode(), first.getVillage() != null ? first.getVillage() : "N/A");
                showDuplicateWarning(msg);
            } else {
                hideDuplicateWarning();
            }
        });
        task.setOnFailed(e -> LOGGER.log(Level.FINE, "Duplicate check skipped: " + task.getException().getMessage()));

        Thread t = new Thread(task, "customer-dup-check");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleSave() {
        hideError();

        // 1. Validate and assemble on a working copy so cancelled edits do not corrupt table rows
        Customer workingCopy = new Customer();
        if (isEditMode && currentCustomer != null) {
            workingCopy.setId(currentCustomer.getId());
            workingCopy.setCustomerCode(currentCustomer.getCustomerCode());
            workingCopy.setCreatedAt(currentCustomer.getCreatedAt());
        }

        String name = txtName.getText() != null ? txtName.getText().trim() : "";
        String rawMobile = txtMobile.getText() != null && !txtMobile.getText().isBlank()
                ? txtMobile.getText().replaceAll("[\\s-]", "").trim() : null;
        String businessName = txtBusinessName.getText() != null && !txtBusinessName.getText().isBlank() ? txtBusinessName.getText().trim() : null;
        String village = txtVillage.getText() != null && !txtVillage.getText().isBlank() ? txtVillage.getText().trim() : null;
        String address = txtAddress.getText() != null && !txtAddress.getText().isBlank() ? txtAddress.getText().trim() : null;

        workingCopy.setName(name);
        workingCopy.setMobile(rawMobile);
        workingCopy.setBusinessName(businessName);
        workingCopy.setVillage(village);
        workingCopy.setAddress(address);
        workingCopy.setStatus(cmbStatus.getValue());

        // Credit Limit
        if (chkNoCreditLimit.isSelected()) {
            workingCopy.setCreditLimit(null);
        } else {
            String limitRaw = txtCreditLimit.getText() != null ? txtCreditLimit.getText().trim().replace(",", "") : "";
            if (limitRaw.isBlank()) {
                showError("Please enter a credit limit amount or check 'No Limit / Unlimited'.");
                txtCreditLimit.requestFocus();
                return;
            }
            try {
                BigDecimal limit = new BigDecimal(limitRaw);
                if (limit.compareTo(BigDecimal.ZERO) < 0) {
                    showError("Credit limit cannot be negative.");
                    txtCreditLimit.requestFocus();
                    return;
                }
                workingCopy.setCreditLimit(limit.setScale(2, RoundingMode.HALF_UP));
            } catch (NumberFormatException e) {
                showError("Please enter a valid monetary amount for credit limit.");
                txtCreditLimit.requestFocus();
                return;
            }
        }

        // Opening Balance
        String openBalText = txtOpeningBalance.getText();
        BigDecimal openingBal = BigDecimal.ZERO;
        if (openBalText != null && !openBalText.isBlank()) {
            try {
                openingBal = new BigDecimal(openBalText.trim().replace(",", ""));
                if (openingBal.compareTo(BigDecimal.ZERO) < 0) {
                    showError("Opening balance must be non-negative (>= 0.00). Customer advances cannot be entered as negative balances.");
                    txtOpeningBalance.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                showError("Please enter a valid monetary amount for opening balance.");
                txtOpeningBalance.requestFocus();
                return;
            }
        }
        workingCopy.setOpeningBalance(openingBal.setScale(2, RoundingMode.HALF_UP));
        workingCopy.setOpeningBalanceDate(dpOpeningBalanceDate.getValue());

        // 2. Validate using CustomerValidator
        ValidationResult valResult = CustomerValidator.validate(workingCopy);
        if (!valResult.isValid()) {
            showError(valResult.getAllErrorsJoined());
            return;
        }

        // 3. Save asynchronously
        btnSave.setDisable(true);

        Task<Customer> saveTask = new Task<>() {
            @Override
            protected Customer call() throws Exception {
                if (isEditMode) {
                    customerService.updateCustomer(workingCopy);
                    return workingCopy;
                } else {
                    return customerService.registerCustomer(workingCopy);
                }
            }
        };

        saveTask.setOnSucceeded(e -> {
            Customer saved = saveTask.getValue();
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Customer Saved");
            alert.setHeaderText("Customer Record Successfully " + (isEditMode ? "Updated" : "Created"));
            alert.setContentText(String.format("Customer '%s' (%s) has been successfully saved to the database.",
                    saved.getName(), saved.getCustomerCode()));
            alert.showAndWait();

            if (onSaveSuccess != null) {
                onSaveSuccess.accept(saved);
            }
            closeDialog();
        });

        saveTask.setOnFailed(e -> {
            btnSave.setDisable(false);
            Throwable ex = saveTask.getException();
            LOGGER.log(Level.SEVERE, "Failed saving customer: " + ex.getMessage(), ex);
            showError(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(ex, "saving customer details"));
        });

        Thread t = new Thread(saveTask, "save-customer");
        t.setDaemon(true);
        t.start();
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

    private void showDuplicateWarning(String msg) {
        lblDuplicateWarningText.setText(msg);
        bannerDuplicateWarning.setVisible(true);
        bannerDuplicateWarning.setManaged(true);
    }

    private void hideDuplicateWarning() {
        bannerDuplicateWarning.setVisible(false);
        bannerDuplicateWarning.setManaged(false);
    }
}

