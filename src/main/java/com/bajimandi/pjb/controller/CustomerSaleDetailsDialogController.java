package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.CustomerSale;
import com.bajimandi.pjb.model.CustomerSaleItem;
import com.bajimandi.pjb.service.CustomerSalesService;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Customer Sale Details read-only view dialog.
 */
public class CustomerSaleDetailsDialogController {

    private static final Logger LOGGER = Logger.getLogger(CustomerSaleDetailsDialogController.class.getName());

    @FXML private Label lblInvoiceNo;
    @FXML private Label lblStatusBadge;
    @FXML private Label lblPaymentStatusBadge;
    @FXML private Label lblCustomerSummary;
    @FXML private Button btnRecordPayment;
    @FXML private Button btnCancelSale;
    @FXML private Button btnClose;

    // Details Grid
    @FXML private Label lblCustomerName;
    @FXML private Label lblSaleDate;
    @FXML private Label lblCustomerMobile;
    @FXML private Label lblDueDate;
    @FXML private Label lblCustomerBusiness;
    @FXML private Label lblFinalizedAt;
    @FXML private Label lblNotes;

    // Items Table
    @FXML private TableView<CustomerSaleItem> tblItems;
    @FXML private TableColumn<CustomerSaleItem, String> colItemCommodity;
    @FXML private TableColumn<CustomerSaleItem, String> colItemQuantity;
    @FXML private TableColumn<CustomerSaleItem, String> colItemRate;
    @FXML private TableColumn<CustomerSaleItem, String> colItemLineTotal;

    // Financial Breakdown
    @FXML private Label lblGrossTotal;
    @FXML private Label lblDiscount;
    @FXML private Label lblNetTotal;
    @FXML private Label lblAmountReceived;
    @FXML private Label lblOutstandingAmount;

    private final CustomerSalesService salesService = CustomerSalesService.getInstance();
    private Long currentSaleId;
    private CustomerSale currentSale;
    private Runnable onStateChanged;

    @FXML
    public void initialize() {
        setupItemsTable();
    }

    public void setOnStateChanged(Runnable callback) {
        this.onStateChanged = callback;
    }

    private void setupItemsTable() {
        colItemCommodity.setCellValueFactory(cellData -> {
            CustomerSaleItem item = cellData.getValue();
            String comm = item.getCommodityDisplayName();
            String cat = item.getCategoryDisplayName();
            if (!cat.isBlank()) {
                return new javafx.beans.property.SimpleStringProperty(comm + " - " + cat);
            }
            return new javafx.beans.property.SimpleStringProperty(comm);
        });

        colItemQuantity.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getFormattedQuantity()));

        colItemRate.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getFormattedRate()));

        colItemLineTotal.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getFormattedLineTotal()));
    }

    public void loadSale(Long saleId) {
        this.currentSaleId = saleId;

        Task<CustomerSale> task = new Task<>() {
            @Override
            protected CustomerSale call() {
                return salesService.getSaleById(saleId)
                        .orElseThrow(() -> new IllegalArgumentException("Customer sale not found with ID: " + saleId));
            }

            @Override
            protected void succeeded() {
                CustomerSale sale = getValue();
                populateDetails(sale);
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.SEVERE, "Failed loading customer sale details for ID: " + saleId, getException());
                Alert alert = new Alert(Alert.AlertType.ERROR, "Could not load sale details: " + getException().getMessage());
                alert.showAndWait();
            }
        };
        new Thread(task).start();
    }

    private void populateDetails(CustomerSale sale) {
        this.currentSale = sale;

        lblInvoiceNo.setText(sale.getInvoiceNo());
        lblStatusBadge.setText(sale.getStatus());

        if (sale.isFinalized()) {
            lblStatusBadge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
            boolean canPay = !sale.isFullyPaid();
            if (btnRecordPayment != null) {
                btnRecordPayment.setVisible(canPay);
                btnRecordPayment.setManaged(canPay);
            }
            btnCancelSale.setVisible(true);
            btnCancelSale.setManaged(true);
        } else if (sale.isCancelled()) {
            lblStatusBadge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
            if (btnRecordPayment != null) {
                btnRecordPayment.setVisible(false);
                btnRecordPayment.setManaged(false);
            }
            btnCancelSale.setVisible(false);
            btnCancelSale.setManaged(false);
        } else {
            lblStatusBadge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #475569; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
            if (btnRecordPayment != null) {
                btnRecordPayment.setVisible(false);
                btnRecordPayment.setManaged(false);
            }
            btnCancelSale.setVisible(false);
            btnCancelSale.setManaged(false);
        }

        lblPaymentStatusBadge.setText(sale.getPaymentStatus());
        if (sale.isFullyPaid()) {
            lblPaymentStatusBadge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
        } else if (sale.isPartiallyPaid()) {
            lblPaymentStatusBadge.setStyle("-fx-background-color: #fef3c7; -fx-text-fill: #b45309; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
        } else {
            lblPaymentStatusBadge.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #b91c1c; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px;");
        }

        lblCustomerSummary.setText(sale.getCustomerName() + " • Sale Date: " + sale.getFormattedSaleDate());

        lblCustomerName.setText(sale.getCustomerName());
        lblSaleDate.setText(sale.getFormattedSaleDate());
        lblCustomerMobile.setText(sale.getCustomerMobile() != null ? sale.getCustomerMobile() : "-");
        lblDueDate.setText(sale.getFormattedDueDate());
        lblCustomerBusiness.setText(sale.getCustomerBusinessName() != null ? sale.getCustomerBusinessName() : "-");
        lblFinalizedAt.setText(sale.getFormattedFinalizedAt());
        lblNotes.setText(sale.getNotes() != null ? sale.getNotes() : "-");

        // Line Items
        tblItems.setItems(FXCollections.observableArrayList(sale.getItems()));

        // Financial Breakdown
        lblGrossTotal.setText(sale.getFormattedGrossTotal());
        lblDiscount.setText(sale.getFormattedDiscount());
        lblNetTotal.setText(sale.getFormattedNetTotal());
        lblAmountReceived.setText(sale.getFormattedAmountReceived());
        lblOutstandingAmount.setText(sale.getFormattedOutstandingAmount());
    }

    @FXML
    private void handleRecordPayment() {
        if (currentSale == null || currentSale.getCustomerId() == null) return;
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(
                    getClass().getResource("/com/bajimandi/pjb/view/fxml/customer-payment-form-dialog.fxml"));
            javafx.scene.Parent root = loader.load();

            CustomerPaymentController controller = loader.getController();
            controller.preselectCustomerById(currentSale.getCustomerId());
            controller.setOnSaveSuccess(saved -> {
                loadSale(currentSaleId);
                if (onStateChanged != null) onStateChanged.run();
            });

            Stage stage = new Stage();
            stage.setTitle("Record Customer Payment (Internal)");
            stage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
            StageManager.getInstance().configureModalStage(stage, root, 960, 710, 760, 560);
            stage.showAndWait();
        } catch (java.io.IOException e) {
            LOGGER.log(Level.SEVERE, "Failed opening customer payment dialog", e);
            new Alert(Alert.AlertType.ERROR, "Unable to open payment dialog: " + e.getMessage()).showAndWait();
        }
    }

    @FXML
    private void handleCancelSale() {
        if (currentSale == null || currentSaleId == null) return;

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Cancel Finalized Customer Invoice");
        dialog.setHeaderText("Cancel Invoice " + currentSale.getInvoiceNo() + " for " + currentSale.getCustomerName());
        dialog.setContentText("Enter cancellation reason (mandatory):");

        Optional<String> result = dialog.showAndWait();
        if (result.isPresent()) {
            String reason = result.get().trim();
            if (reason.isBlank()) {
                Alert alert = new Alert(Alert.AlertType.ERROR, "Cancellation reason is mandatory.");
                alert.showAndWait();
                return;
            }

            Task<Boolean> cancelTask = new Task<>() {
                @Override
                protected Boolean call() {
                    return salesService.cancelSale(currentSaleId, reason);
                }

                @Override
                protected void succeeded() {
                    if (onStateChanged != null) onStateChanged.run();
                    loadSale(currentSaleId);
                }

                @Override
                protected void failed() {
                    LOGGER.log(Level.SEVERE, "Failed cancelling sale", getException());
                    Alert alert = new Alert(Alert.AlertType.ERROR, "Cancellation Failed: " + getException().getMessage());
                    alert.showAndWait();
                }
            };
            new Thread(cancelTask).start();
        }
    }

    @FXML
    private void handleClose() {
        Stage stage = (Stage) btnClose.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }
}

