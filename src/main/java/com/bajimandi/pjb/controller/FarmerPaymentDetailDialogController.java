package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Farmer;
import com.bajimandi.pjb.model.FarmerPayment;
import com.bajimandi.pjb.model.PaymentAllocation;
import com.bajimandi.pjb.model.ShopSettings;
import com.bajimandi.pjb.service.FarmerPaymentService;
import com.bajimandi.pjb.service.FarmerService;
import com.bajimandi.pjb.service.ShopSettingsService;
import com.bajimandi.pjb.util.CurrencyFormatter;
import com.bajimandi.pjb.util.DateTimeUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the read-only Farmer Payment Details & Voucher modal dialog.
 * Displays disbursed amount, payment mode, reference, notes, allocated bills breakdown,
 * unallocated advance, and provides voucher printing capabilities.
 */
public class FarmerPaymentDetailDialogController {

    private static final Logger LOGGER = Logger.getLogger(FarmerPaymentDetailDialogController.class.getName());

    // --- Header Badges & Summary ---
    @FXML private Label lblPaymentNumberBadge;
    @FXML private Label lblPaymentDate;
    @FXML private Label lblPaymentAmount;
    @FXML private Label lblPaymentMode;
    @FXML private Label lblReferenceNumber;
    @FXML private Label lblFarmerName;
    @FXML private Label lblFarmerContact;
    @FXML private Label lblNotes;

    // --- Allocations Table & KPI ---
    @FXML private Label lblAllocationsBadge;
    @FXML private TableView<PaymentAllocation> tblAllocations;
    @FXML private TableColumn<PaymentAllocation, String> colBillNo;
    @FXML private TableColumn<PaymentAllocation, String> colBillDate;
    @FXML private TableColumn<PaymentAllocation, String> colNetPayable;
    @FXML private TableColumn<PaymentAllocation, String> colAllocatedAmount;
    @FXML private Label lblTotalAllocated;
    @FXML private Label lblUnallocatedAdvance;

    // --- Action Buttons ---
    @FXML private Button btnPrintVoucher;
    @FXML private Button btnClose;

    // --- Services & State ---
    private final FarmerPaymentService paymentService = FarmerPaymentService.getInstance();
    private final FarmerService farmerService = FarmerService.getInstance();
    private final ShopSettingsService shopSettingsService = ShopSettingsService.getInstance();

    private FarmerPayment currentPayment;
    private final ObservableList<PaymentAllocation> allocationsList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        LOGGER.fine("Initializing FarmerPaymentDetailDialogController...");

        // Setup allocations table columns
        colBillNo.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getBillNumber() != null ? data.getValue().getBillNumber() : "BILL-" + data.getValue().getBillId()));

        colBillDate.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedBillDate() != null ? data.getValue().getFormattedBillDate() : "-"));

        colNetPayable.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedBillNetPayable() != null ? data.getValue().getFormattedBillNetPayable() : "-"));

        colAllocatedAmount.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getFormattedAllocatedAmount() != null ? data.getValue().getFormattedAllocatedAmount() : "₹ 0.00"));

        tblAllocations.setItems(allocationsList);
    }

    /**
     * Loads and displays payment data and associated bill allocations.
     *
     * @param payment The payment to inspect.
     */
    public void loadPayment(FarmerPayment payment) {
        if (payment == null) {
            LOGGER.warning("Null payment provided to loadPayment.");
            return;
        }

        this.currentPayment = payment;

        // Populate basic fields
        lblPaymentNumberBadge.setText(payment.getPaymentNumber() != null ? payment.getPaymentNumber() : "PAY-" + payment.getPaymentId());
        lblPaymentDate.setText(payment.getFormattedDate() != null ? payment.getFormattedDate() : "-");
        lblPaymentAmount.setText(payment.getFormattedAmount() != null ? payment.getFormattedAmount() : "₹ 0.00");
        lblReferenceNumber.setText(payment.getReferenceNumber() != null && !payment.getReferenceNumber().isBlank()
                ? payment.getReferenceNumber() : "None / N/A");
        lblNotes.setText(payment.getNotes() != null && !payment.getNotes().isBlank()
                ? payment.getNotes() : "No notes recorded");

        // Format payment mode badge
        String mode = payment.getPaymentMode() != null ? payment.getPaymentMode().toUpperCase() : "CASH";
        lblPaymentMode.setText(mode);
        if ("UPI".equals(mode)) {
            lblPaymentMode.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #15803d; -fx-background-color: #dcfce7; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
        } else if ("BANK".equals(mode)) {
            lblPaymentMode.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #0369a1; -fx-background-color: #e0f2fe; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
        } else {
            lblPaymentMode.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #b45309; -fx-background-color: #fef3c7; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
        }

        // Populate farmer information
        if (payment.getFarmerName() != null && !payment.getFarmerName().isBlank()) {
            lblFarmerName.setText(payment.getFarmerName());
            String contact = "";
            if (payment.getFarmerVillage() != null && !payment.getFarmerVillage().isBlank()) {
                contact += payment.getFarmerVillage();
            }
            if (payment.getFarmerMobile() != null && !payment.getFarmerMobile().isBlank()) {
                contact += (contact.isEmpty() ? "" : " | ") + payment.getFarmerMobile();
            }
            lblFarmerContact.setText(contact.isEmpty() ? "-" : contact);
        } else if (payment.getFarmerId() != null) {
            // Load farmer details asynchronously
            loadFarmerAsync(payment.getFarmerId());
        }

        // Load allocations
        loadAllocationsAsync(payment);
    }

    private void loadFarmerAsync(Long farmerId) {
        Task<Farmer> task = new Task<>() {
            @Override
            protected Farmer call() throws Exception {
                return farmerService.getFarmerById(farmerId).orElse(null);
            }
        };

        task.setOnSucceeded(e -> {
            Farmer f = task.getValue();
            if (f != null) {
                lblFarmerName.setText(f.getFullName());
                String contact = "";
                if (f.getVillage() != null && !f.getVillage().isBlank()) {
                    contact += f.getVillage();
                }
                if (f.getMobile() != null && !f.getMobile().isBlank()) {
                    contact += (contact.isEmpty() ? "" : " | ") + f.getMobile();
                }
                lblFarmerContact.setText(contact.isEmpty() ? "-" : contact);
            }
        });

        task.setOnFailed(e -> LOGGER.log(Level.WARNING, "Failed to load farmer info for payment: " + task.getException().getMessage()));
        new Thread(task).start();
    }

    private void loadAllocationsAsync(FarmerPayment payment) {
        if (payment.getAllocations() != null && !payment.getAllocations().isEmpty()) {
            displayAllocations(payment.getAllocations(), payment.getAmount());
            return;
        }

        if (payment.getPaymentId() == null) {
            displayAllocations(List.of(), payment.getAmount());
            return;
        }

        Task<List<PaymentAllocation>> task = new Task<>() {
            @Override
            protected List<PaymentAllocation> call() throws Exception {
                return paymentService.getAllocationsForPayment(payment.getPaymentId());
            }
        };

        task.setOnSucceeded(e -> {
            List<PaymentAllocation> allocs = task.getValue();
            currentPayment.setAllocations(allocs);
            displayAllocations(allocs, payment.getAmount());
        });

        task.setOnFailed(e -> {
            LOGGER.log(Level.WARNING, "Failed to load allocations for payment " + payment.getPaymentId(), task.getException());
            displayAllocations(List.of(), payment.getAmount());
        });

        new Thread(task).start();
    }

    private void displayAllocations(List<PaymentAllocation> allocs, BigDecimal paymentAmount) {
        allocationsList.setAll(allocs);
        int count = allocs.size();
        lblAllocationsBadge.setText(count + " Bill(s) Allocated");

        BigDecimal totalAllocated = BigDecimal.ZERO;
        for (PaymentAllocation a : allocs) {
            if (a.getAllocatedAmount() != null) {
                totalAllocated = totalAllocated.add(a.getAllocatedAmount());
            }
        }

        lblTotalAllocated.setText(CurrencyFormatter.formatRupees(totalAllocated));

        BigDecimal unallocatedAdvance = (paymentAmount != null ? paymentAmount : BigDecimal.ZERO).subtract(totalAllocated);
        if (unallocatedAdvance.compareTo(BigDecimal.ZERO) < 0) {
            unallocatedAdvance = BigDecimal.ZERO;
        }
        lblUnallocatedAdvance.setText(CurrencyFormatter.formatRupees(unallocatedAdvance));
    }

    @FXML
    private void handlePrintVoucher() {
        if (currentPayment == null) {
            return;
        }

        ShopSettings settings = shopSettingsService.getShopSettings();
        String shopName = settings != null && settings.getShopName() != null ? settings.getShopName() : "PADMAKAR JAIRAMSA BANARASE";
        String ownerName = settings != null && settings.getOwnerName() != null ? settings.getOwnerName() : "Padmakar Jairamsa Banarase";
        String shopNumber = settings != null && settings.getShopNumber() != null ? settings.getShopNumber() : "Shop No. 12";

        StringBuilder sb = new StringBuilder();
        sb.append("=========================================\n");
        sb.append("      ").append(shopName.toUpperCase()).append("\n");
        sb.append("      Mandi Commission Agent / अडत व्यापारी\n");
        sb.append("      ").append(shopNumber).append("\n");
        sb.append("=========================================\n");
        sb.append("PAYMENT VOUCHER / पेमेंट व्हाऊचर\n");
        sb.append("Voucher No: ").append(currentPayment.getPaymentNumber()).append("\n");
        sb.append("Date:       ").append(currentPayment.getFormattedDate()).append("\n");
        sb.append("Farmer:     ").append(lblFarmerName.getText()).append(" (").append(lblFarmerContact.getText()).append(")\n");
        sb.append("Amount:     ").append(currentPayment.getFormattedAmount()).append("\n");
        sb.append("Mode:       ").append(currentPayment.getPaymentMode()).append("\n");
        if (currentPayment.getReferenceNumber() != null && !currentPayment.getReferenceNumber().isBlank()) {
            sb.append("Ref / UTR:  ").append(currentPayment.getReferenceNumber()).append("\n");
        }
        sb.append("-----------------------------------------\n");
        sb.append("ALLOCATED BILLS (जमा पट्ट्या):\n");

        if (allocationsList.isEmpty()) {
            sb.append("  (No bills allocated - Unallocated Advance: ")
              .append(lblUnallocatedAdvance.getText()).append(")\n");
        } else {
            for (PaymentAllocation a : allocationsList) {
                String billNum = a.getBillNumber() != null ? a.getBillNumber() : "BILL-" + a.getBillId();
                sb.append(String.format("  • %-14s  Net: %-10s  Alloc: %s\n",
                        billNum,
                        a.getFormattedBillNetPayable() != null ? a.getFormattedBillNetPayable() : "-",
                        a.getFormattedAllocatedAmount()));
            }
            sb.append("Total Allocated:     ").append(lblTotalAllocated.getText()).append("\n");
            sb.append("Unallocated Advance: ").append(lblUnallocatedAdvance.getText()).append("\n");
        }

        sb.append("-----------------------------------------\n");
        sb.append("\n\n");
        sb.append("___________________          ___________________\n");
        sb.append("Farmer's Signature           Dalal Signature\n");
        sb.append("   (शेतकरी स्वाक्षरी)               (").append(ownerName).append(")\n");
        sb.append("=========================================\n");

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Payment Voucher Preview");
        alert.setHeaderText("Payment Voucher Ready for Printing");

        TextArea textArea = new TextArea(sb.toString());
        textArea.setEditable(false);
        textArea.setWrapText(true);
        textArea.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 12px;");
        textArea.setPrefWidth(520);
        textArea.setPrefHeight(400);

        alert.getDialogPane().setContent(textArea);
        alert.showAndWait();
    }

    @FXML
    private void handleClose() {
        if (btnClose != null && btnClose.getScene() != null && btnClose.getScene().getWindow() != null) {
            ((Stage) btnClose.getScene().getWindow()).close();
        }
    }
}

