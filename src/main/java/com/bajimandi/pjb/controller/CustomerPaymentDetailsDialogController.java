package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.CustomerPayment;
import com.bajimandi.pjb.model.CustomerPaymentAllocation;
import com.bajimandi.pjb.service.CustomerPaymentService;
import com.bajimandi.pjb.service.UserSession;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the read-only Customer Payment details modal dialog.
 * Displays payment breakdown, allocated invoices, customer advance,
 * and handles controlled payment reversals.
 */
public class CustomerPaymentDetailsDialogController {

    private static final Logger LOGGER = Logger.getLogger(CustomerPaymentDetailsDialogController.class.getName());

    @FXML private Label lblStatusBadge;
    @FXML private Label lblPaymentNumberBadge;
    @FXML private VBox bannerReversal;
    @FXML private Label lblReversalDetails;

    // Payment Info
    @FXML private Label lblPaymentDate;
    @FXML private Label lblPaymentAmount;
    @FXML private Label lblPaymentMode;
    @FXML private Label lblReferenceNumber;
    @FXML private Label lblCustomerName;
    @FXML private Label lblCustomerContact;
    @FXML private Label lblNotes;

    // Metrics
    @FXML private Label lblMetricTotalAmount;
    @FXML private Label lblMetricTotalAllocated;
    @FXML private Label lblMetricCustomerAdvance;

    // Allocations Table
    @FXML private Label lblAllocationsSummary;
    @FXML private TableView<CustomerPaymentAllocation> tblAllocations;
    @FXML private TableColumn<CustomerPaymentAllocation, String> colInvoiceNo;
    @FXML private TableColumn<CustomerPaymentAllocation, String> colSaleDate;
    @FXML private TableColumn<CustomerPaymentAllocation, String> colInvoiceTotal;
    @FXML private TableColumn<CustomerPaymentAllocation, String> colAllocatedAmount;

    // Footer Buttons
    @FXML private Button btnReversePayment;
    @FXML private Button btnClose;

    private final CustomerPaymentService paymentService = new CustomerPaymentService();
    private final ObservableList<CustomerPaymentAllocation> allocationsList = FXCollections.observableArrayList();

    private Long paymentId;
    private CustomerPayment currentPayment;
    private Runnable onReversedCallback;

    @FXML
    public void initialize() {
        colInvoiceNo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getInvoiceNo()));
        colSaleDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedSaleDate()));
        colInvoiceTotal.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedInvoiceNetTotal()));
        colAllocatedAmount.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedAllocatedAmount()));

        tblAllocations.setItems(allocationsList);
    }

    public void setPayment(Long paymentId, Runnable onReversedCallback) {
        this.paymentId = paymentId;
        this.onReversedCallback = onReversedCallback;
        loadPaymentDetailsAsync();
    }

    private void loadPaymentDetailsAsync() {
        if (paymentId == null) return;

        Task<Optional<CustomerPayment>> task = new Task<>() {
            @Override
            protected Optional<CustomerPayment> call() {
                return paymentService.getPaymentById(paymentId);
            }
        };

        task.setOnSucceeded(evt -> {
            Optional<CustomerPayment> opt = task.getValue();
            if (opt.isPresent()) {
                currentPayment = opt.get();
                populateView(currentPayment);
            } else {
                Alert alert = new Alert(Alert.AlertType.ERROR, "Payment record not found with ID: " + paymentId);
                alert.showAndWait();
                handleClose();
            }
        });

        task.setOnFailed(evt -> {
            LOGGER.log(Level.SEVERE, "Failed loading payment details: ", task.getException());
            Alert alert = new Alert(Alert.AlertType.ERROR, "Failed to load payment details: " + task.getException().getMessage());
            alert.showAndWait();
        });

        new Thread(task).start();
    }

    private void populateView(CustomerPayment p) {
        lblPaymentNumberBadge.setText(p.getPaymentNumber());

        if (p.isReversed()) {
            lblStatusBadge.setText("REVERSED");
            lblStatusBadge.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #b91c1c; -fx-background-color: #fee2e2; -fx-padding: 6px 14px; -fx-background-radius: 16px;");

            bannerReversal.setVisible(true);
            bannerReversal.setManaged(true);
            String revInfo = String.format("Reversed on %s. Reason: %s",
                    p.getFormattedReversedAt() != null ? p.getFormattedReversedAt() : "N/A",
                    p.getReversalReason() != null ? p.getReversalReason() : "No reason specified");
            lblReversalDetails.setText(revInfo);

            btnReversePayment.setVisible(false);
            btnReversePayment.setManaged(false);
        } else {
            lblStatusBadge.setText("ACTIVE");
            lblStatusBadge.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #15803d; -fx-background-color: #dcfce7; -fx-padding: 6px 14px; -fx-background-radius: 16px;");

            bannerReversal.setVisible(false);
            bannerReversal.setManaged(false);

            btnReversePayment.setVisible(true);
            btnReversePayment.setManaged(true);
        }

        lblPaymentDate.setText(p.getFormattedPaymentDate());
        lblPaymentAmount.setText(p.getFormattedAmount());
        lblPaymentMode.setText(p.getPaymentMode());
        lblReferenceNumber.setText(p.getReferenceNumber() != null && !p.getReferenceNumber().isBlank() ? p.getReferenceNumber() : "-");

        lblCustomerName.setText(p.getCustomerName() != null ? p.getCustomerName() : "Customer #" + p.getCustomerId());

        StringBuilder contactSb = new StringBuilder();
        if (p.getCustomerBusiness() != null && !p.getCustomerBusiness().isBlank()) contactSb.append(p.getCustomerBusiness());
        if (p.getCustomerVillage() != null && !p.getCustomerVillage().isBlank()) {
            if (contactSb.length() > 0) contactSb.append(" | ");
            contactSb.append(p.getCustomerVillage());
        }
        if (p.getCustomerMobile() != null && !p.getCustomerMobile().isBlank()) {
            if (contactSb.length() > 0) contactSb.append(" | ");
            contactSb.append(p.getCustomerMobile());
        }
        lblCustomerContact.setText(contactSb.length() > 0 ? contactSb.toString() : "-");

        lblNotes.setText(p.getNotes() != null && !p.getNotes().isBlank() ? p.getNotes() : "No internal notes.");

        lblMetricTotalAmount.setText(p.getFormattedAmount());
        lblMetricTotalAllocated.setText(p.getFormattedTotalAllocated());
        lblMetricCustomerAdvance.setText(p.getFormattedUnallocatedAdvance());

        allocationsList.clear();
        if (p.getAllocations() != null) {
            allocationsList.addAll(p.getAllocations());
        }
        lblAllocationsSummary.setText(allocationsList.size() + (allocationsList.size() == 1 ? " Invoice allocated" : " Invoices allocated"));
    }

    @FXML
    private void handleReversePayment() {
        if (currentPayment == null || currentPayment.isReversed()) return;

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Payment Reversal Confirmation");
        dialog.setHeaderText("Reverse Customer Payment #" + currentPayment.getPaymentNumber());
        dialog.setContentText("Enter reason for reversing this payment (mandatory):");

        Optional<String> result = dialog.showAndWait();
        if (result.isEmpty()) return;

        String reason = result.get().trim();
        if (reason.length() < 5) {
            Alert alert = new Alert(Alert.AlertType.WARNING, "Reversal reason must be at least 5 characters.");
            alert.showAndWait();
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Payment Reversal");
        confirm.setHeaderText("Are you sure you want to reverse payment #" + currentPayment.getPaymentNumber() + "?");
        confirm.setContentText(String.format("Amount: ₹ %.2f\nCustomer: %s\nReason: %s\n\nAll allocated amounts will be released back to the respective invoices.",
                currentPayment.getAmount().doubleValue(), currentPayment.getCustomerName(), reason));

        Optional<ButtonType> confirmResult = confirm.showAndWait();
        if (confirmResult.isEmpty() || confirmResult.get() != ButtonType.OK) return;

        Long currentUserId = UserSession.getInstance().getUserId();

        Task<Boolean> reverseTask = new Task<>() {
            @Override
            protected Boolean call() {
                return paymentService.reversePayment(currentPayment.getPaymentId(), currentUserId, reason);
            }
        };

        reverseTask.setOnSucceeded(evt -> {
            LOGGER.info("Payment #" + currentPayment.getPaymentNumber() + " reversed successfully.");
            Alert success = new Alert(Alert.AlertType.INFORMATION, "Payment #" + currentPayment.getPaymentNumber() + " has been reversed.");
            success.showAndWait();

            if (onReversedCallback != null) {
                onReversedCallback.run();
            }
            loadPaymentDetailsAsync();
        });

        reverseTask.setOnFailed(evt -> {
            LOGGER.log(Level.SEVERE, "Payment reversal failed: ", reverseTask.getException());
            Alert error = new Alert(Alert.AlertType.ERROR, "Failed to reverse payment: " + reverseTask.getException().getMessage());
            error.showAndWait();
        });

        new Thread(reverseTask).start();
    }

    @FXML
    private void handleClose() {
        Stage stage = (Stage) btnClose.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }
}

