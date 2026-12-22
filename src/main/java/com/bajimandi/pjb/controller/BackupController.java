package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.*;
import com.bajimandi.pjb.service.BackupService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.awt.Desktop;
import java.io.File;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Database Backup & Restore interface.
 * Coordinates manual backup execution, automatic scheduling settings,
 * integrity verification, and safe database restoration.
 */
public class BackupController {

    private static final Logger LOGGER = Logger.getLogger(BackupController.class.getName());

    // --- Header & Progress ---
    @FXML private Label lblEncryptionBadge;
    @FXML private VBox boxProgress;
    @FXML private Label lblProgressMessage;
    @FXML private ProgressBar progressBar;
    @FXML private Label lblAlertMessage;

    // --- Metrics Cards ---
    @FXML private Label lblCardStatus;
    @FXML private Label lblCardStatusSub;
    @FXML private Label lblCardLastBackup;
    @FXML private Label lblCardLastBackupSub;
    @FXML private Label lblCardNextRun;
    @FXML private Label lblCardNextRunSub;
    @FXML private Label lblCardTotalStorage;
    @FXML private Label lblCardTotalStorageSub;

    // --- Configuration Panel ---
    @FXML private CheckBox chkAutoBackup;
    @FXML private ComboBox<String> cmbScheduleHour;
    @FXML private ComboBox<String> cmbScheduleMinute;
    @FXML private TextField txtBackupDirectory;
    @FXML private Button btnBrowseDirectory;
    @FXML private Spinner<Integer> spnRetentionDaily;
    @FXML private Spinner<Integer> spnRetentionWeekly;
    @FXML private Spinner<Integer> spnRetentionMonthly;
    @FXML private Button btnSaveSettings;

    // --- Action Buttons ---
    @FXML private Button btnBackupNow;
    @FXML private Button btnOpenFolder;
    @FXML private Button btnRefresh;

    // --- Table & History ---
    @FXML private Label lblHistoryCount;
    @FXML private TableView<BackupHistory> tblBackupHistory;
    @FXML private TableColumn<BackupHistory, Number> colSrNo;
    @FXML private TableColumn<BackupHistory, String> colCreatedAt;
    @FXML private TableColumn<BackupHistory, String> colFilename;
    @FXML private TableColumn<BackupHistory, BackupType> colType;
    @FXML private TableColumn<BackupHistory, String> colSize;
    @FXML private TableColumn<BackupHistory, String> colDuration;
    @FXML private TableColumn<BackupHistory, BackupStatus> colStatus;
    @FXML private TableColumn<BackupHistory, Void> colActions;

    private final ObservableList<BackupHistory> historyList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        LOGGER.info("Initializing BackupController...");

        initFormControls();
        initTableColumns();
        loadConfigAndMetrics();
        loadHistoryAsync();
    }

    private void initFormControls() {
        // Schedule Hours (00 - 23)
        for (int h = 0; h < 24; h++) {
            cmbScheduleHour.getItems().add(String.format("%02d", h));
        }

        // Schedule Minutes (00, 15, 30, 45)
        cmbScheduleMinute.getItems().addAll("00", "15", "30", "45");

        // GFS Spinners
        spnRetentionDaily.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 365, 7));
        spnRetentionWeekly.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 104, 4));
        spnRetentionMonthly.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 60, 12));
    }

    private void initTableColumns() {
        // Sr No
        colSrNo.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(tblBackupHistory.getItems().indexOf(cellData.getValue()) + 1));

        // Created At
        colCreatedAt.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().getFormattedCreatedAt()));

        // Filename
        colFilename.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().getFilename()));

        // Backup Type with styled badge
        colType.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().getBackupType()));
        colType.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BackupType item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label badge = new Label(item.getDisplayName());
                    badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 2 6; -fx-background-radius: 4;");
                    if (item == BackupType.SCHEDULED) {
                        badge.setStyle(badge.getStyle() + "-fx-background-color: #dbeafe; -fx-text-fill: #1e40af;");
                    } else if (item == BackupType.PRE_RESTORE) {
                        badge.setStyle(badge.getStyle() + "-fx-background-color: #fef3c7; -fx-text-fill: #92400e;");
                    } else {
                        badge.setStyle(badge.getStyle() + "-fx-background-color: #f1f5f9; -fx-text-fill: #334155;");
                    }
                    setGraphic(badge);
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                    setAlignment(Pos.CENTER);
                }
            }
        });

        // Size
        colSize.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().getFormattedFileSize()));

        // Duration
        colDuration.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().getFormattedDuration()));

        // Status with styled badge
        colStatus.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BackupStatus item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label badge = new Label(item.getDisplayName());
                    badge.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 2 6; -fx-background-radius: 4;");
                    if (item == BackupStatus.VERIFIED) {
                        badge.setStyle(badge.getStyle() + "-fx-background-color: #dcfce7; -fx-text-fill: #166534;");
                    } else if (item == BackupStatus.SUCCESS) {
                        badge.setStyle(badge.getStyle() + "-fx-background-color: #e0f2fe; -fx-text-fill: #0369a1;");
                    } else {
                        badge.setStyle(badge.getStyle() + "-fx-background-color: #fee2e2; -fx-text-fill: #991b1b;");
                    }
                    setGraphic(badge);
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                    setAlignment(Pos.CENTER);
                }
            }
        });

        // Actions: Verify & Restore buttons
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnVerify = new Button("🔍 Verify");
            private final Button btnRestore = new Button("♻️ Restore");
            private final HBox buttonBox = new HBox(6, btnVerify, btnRestore);

            {
                buttonBox.setAlignment(Pos.CENTER);
                btnVerify.setStyle("-fx-font-size: 11px; -fx-background-radius: 4; -fx-padding: 3 8; -fx-font-weight: bold;");
                btnRestore.setStyle("-fx-font-size: 11px; -fx-background-radius: 4; -fx-padding: 3 8; -fx-font-weight: bold; -fx-background-color: #fee2e2; -fx-text-fill: #991b1b;");

                btnVerify.setOnAction(e -> {
                    TableRow<BackupHistory> row = getTableRow();
                    if (row != null && row.getItem() != null) handleVerify(row.getItem());
                });

                btnRestore.setOnAction(e -> {
                    TableRow<BackupHistory> row = getTableRow();
                    if (row != null && row.getItem() != null) handleRestore(row.getItem());
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<BackupHistory> row = getTableRow();
                BackupHistory hist = (row != null) ? row.getItem() : null;
                if (empty || hist == null) {
                    setGraphic(null);
                } else {
                    btnRestore.setDisable(hist.getStatus() == BackupStatus.FAILED || hist.getStatus() == BackupStatus.INVALID);
                    setGraphic(buttonBox);
                }
            }
        });

        tblBackupHistory.setItems(historyList);
    }

    /**
     * Loads settings from database and updates controls and dashboard cards asynchronously.
     */
    public void loadConfigAndMetrics() {
        Task<Void> task = new Task<>() {
            private BackupConfig config;
            private BackupSummary summary;

            @Override
            protected Void call() {
                BackupService service = BackupService.getInstance();
                config = service.getConfig();
                summary = service.getSummary();
                return null;
            }

            @Override
            protected void succeeded() {
                if (config != null) {
                    chkAutoBackup.setSelected(config.isEnabled());
                    LocalTime time = config.getScheduleTime();
                    cmbScheduleHour.setValue(String.format("%02d", time.getHour()));
                    cmbScheduleMinute.setValue(String.format("%02d", time.getMinute()));
                    txtBackupDirectory.setText(config.getBackupDirectory());
                    spnRetentionDaily.getValueFactory().setValue(config.getRetentionDaily());
                    spnRetentionWeekly.getValueFactory().setValue(config.getRetentionWeekly());
                    spnRetentionMonthly.getValueFactory().setValue(config.getRetentionMonthly());
                }
                if (summary != null) {
                    updateSummaryCards(summary, config);
                }
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.WARNING, "Failed to load backup configuration", getException());
                showAlert(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(getException(), "loading backup configuration"), true);
            }
        };
        Thread t = new Thread(task, "Bajimandi-LoadBackupConfig");
        t.setDaemon(true);
        t.start();
    }

    private void updateSummaryCards(BackupSummary summary, BackupConfig config) {
        if (summary.isEnabled()) {
            lblCardStatus.setText("ACTIVE");
            lblCardStatus.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #16a34a;");
            String schedText = (config != null && config.getScheduleTime() != null)
                    ? String.format("%02d:%02d", config.getScheduleTime().getHour(), config.getScheduleTime().getMinute())
                    : (cmbScheduleHour.getValue() + ":" + cmbScheduleMinute.getValue());
            lblCardStatusSub.setText("Daily at " + schedText);
        } else {
            lblCardStatus.setText("PAUSED");
            lblCardStatus.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #64748b;");
            lblCardStatusSub.setText("Auto Backup Disabled");
        }

        lblCardLastBackup.setText(summary.getFormattedLastBackupTime());
        lblCardLastBackupSub.setText("Size: " + summary.getFormattedLastBackupSize());

        lblCardNextRun.setText(summary.getFormattedNextScheduledTime());
        lblCardNextRunSub.setText("Directory: " + new File(summary.getBackupDirectory()).getName());

        lblCardTotalStorage.setText(summary.getTotalBackupFiles() + " Files");
        lblCardTotalStorageSub.setText("Total: " + summary.getFormattedTotalStorage() + " on Disk");
    }

    /**
     * Asynchronously loads backup history records from database.
     */
    public void loadHistoryAsync() {
        Task<Void> task = new Task<>() {
            private List<BackupHistory> history;
            private BackupConfig config;
            private BackupSummary summary;

            @Override
            protected Void call() {
                BackupService service = BackupService.getInstance();
                history = service.getHistory();
                config = service.getConfig();
                summary = service.getSummary();
                return null;
            }

            @Override
            protected void succeeded() {
                historyList.setAll(history != null ? history : List.of());
                lblHistoryCount.setText("Total: " + historyList.size() + " records");
                if (summary != null) {
                    updateSummaryCards(summary, config);
                }
            }

            @Override
            protected void failed() {
                LOGGER.log(Level.WARNING, "Failed to load backup history", getException());
                showAlert(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(getException(), "loading backup history"), true);
            }
        };

        Thread t = new Thread(task, "Bajimandi-LoadBackupHistory");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void onSaveSettings() {
        try {
            spnRetentionDaily.commitValue();
            spnRetentionWeekly.commitValue();
            spnRetentionMonthly.commitValue();

            BackupConfig config = new BackupConfig();
            config.setEnabled(chkAutoBackup.isSelected());

            int hour = Integer.parseInt(cmbScheduleHour.getValue());
            int min = Integer.parseInt(cmbScheduleMinute.getValue());
            config.setScheduleTime(LocalTime.of(hour, min));

            String dir = txtBackupDirectory.getText() != null ? txtBackupDirectory.getText().trim() : "";
            if (dir.isBlank()) {
                showAlert("Backup directory cannot be empty.", true);
                return;
            }
            config.setBackupDirectory(dir);

            config.setRetentionDaily(spnRetentionDaily.getValue());
            config.setRetentionWeekly(spnRetentionWeekly.getValue());
            config.setRetentionMonthly(spnRetentionMonthly.getValue());

            btnSaveSettings.setDisable(true);
            Task<Void> saveTask = new Task<>() {
                @Override
                protected Void call() {
                    BackupService.getInstance().saveConfig(config);
                    return null;
                }
            };
            saveTask.setOnSucceeded(e -> {
                btnSaveSettings.setDisable(false);
                showAlert("Backup settings saved successfully. Scheduler updated.", false);
                loadConfigAndMetrics();
            });
            saveTask.setOnFailed(e -> {
                btnSaveSettings.setDisable(false);
                LOGGER.log(Level.SEVERE, "Failed saving backup settings", saveTask.getException());
                showAlert(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(saveTask.getException(), "saving backup settings"), true);
            });
            Thread t = new Thread(saveTask, "Bajimandi-SaveBackupConfig");
            t.setDaemon(true);
            t.start();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Invalid backup settings input: " + e.getMessage());
            showAlert("Please check your backup schedule and retention numbers.", true);
        }
    }

    @FXML
    private void onBrowseDirectory() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Select Backup Storage Directory");
        File currentDir = new File(txtBackupDirectory.getText());
        if (currentDir.exists() && currentDir.isDirectory()) {
            chooser.setInitialDirectory(currentDir);
        }
        File selected = chooser.showDialog(txtBackupDirectory.getScene().getWindow());
        if (selected != null) {
            txtBackupDirectory.setText(selected.getAbsolutePath());
        }
    }

    @FXML
    private void onBackupNow() {
        setOperationBusy(true, "Creating and encrypting database backup...");

        Task<BackupHistory> task = new Task<>() {
            @Override
            protected BackupHistory call() {
                return BackupService.getInstance().performBackup(BackupType.MANUAL);
            }
        };

        task.setOnSucceeded(e -> {
            setOperationBusy(false, null);
            BackupHistory history = task.getValue();
            showAlert("Backup created successfully: " + history.getFilename() +
                    " (" + history.getFormattedFileSize() + ", " + history.getStatus() + ")", false);
            loadHistoryAsync();
        });

        task.setOnFailed(e -> {
            setOperationBusy(false, null);
            Throwable ex = task.getException();
            LOGGER.log(Level.SEVERE, "Manual backup failed: " + ex.getMessage(), ex);
            showAlert("Backup failed: " + ex.getMessage(), true);
            loadHistoryAsync();
        });

        Thread t = new Thread(task, "Bajimandi-ManualBackup");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void onOpenBackupFolder() {
        try {
            String dirPath = txtBackupDirectory.getText() != null ? txtBackupDirectory.getText().trim() : "";
            if (dirPath.isBlank()) {
                showAlert("Backup directory path is empty. Select a folder first.", true);
                return;
            }
            File dir = new File(dirPath);
            if (!dir.exists() && !dir.mkdirs()) {
                showAlert("Could not create backup directory: " + dirPath, true);
                return;
            }
            if (!Desktop.isDesktopSupported()) {
                showAlert("Opening folders automatically is not supported on this system.\nPath: " + dir.getAbsolutePath(), true);
                return;
            }
            Desktop.getDesktop().open(dir);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to open backup folder: " + e.getMessage(), e);
            showAlert("Could not open folder in Explorer: " + e.getMessage(), true);
        }
    }

    @FXML
    private void onRefresh() {
        loadConfigAndMetrics();
        loadHistoryAsync();
    }

    private void handleVerify(BackupHistory item) {
        if (item == null) return;

        setOperationBusy(true, "Decrypting and verifying backup integrity for: " + item.getFilename() + "...");

        Task<VerificationResult> task = new Task<>() {
            @Override
            protected VerificationResult call() {
                return BackupService.getInstance().verifyBackup(item.getBackupId());
            }
        };

        task.setOnSucceeded(e -> {
            setOperationBusy(false, null);
            VerificationResult result = task.getValue();
            if (result.isValid()) {
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle("Backup Verified");
                alert.setHeaderText("Backup Integrity Check Passed");
                alert.setContentText(
                        "File: " + item.getFilename() + "\n" +
                        "Status: VALID & AUTHENTIC\n" +
                        "Detected Tables: " + result.getDetectedTables() + "\n" +
                        "Decrypted Size: " + result.getDecryptedSize() + " bytes\n" +
                        "SHA-256: " + result.getChecksumSha256()
                );
                alert.showAndWait();
            } else {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Verification Failed");
                alert.setHeaderText("Integrity Check Failed");
                alert.setContentText("Reason: " + result.getMessage());
                alert.showAndWait();
            }
            loadHistoryAsync();
        });

        task.setOnFailed(e -> {
            setOperationBusy(false, null);
            showAlert("Verification error: " + task.getException().getMessage(), true);
            loadHistoryAsync();
        });

        Thread t = new Thread(task, "Bajimandi-VerifyBackup");
        t.setDaemon(true);
        t.start();
    }

    private void handleRestore(BackupHistory item) {
        if (item == null) return;

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirm Database Restore");
        confirm.setHeaderText("CRITICAL OVERWRITE WARNING");
        confirm.setContentText(
                "Restoring will overwrite the current live MySQL database with data from this backup.\n\n" +
                "File: " + item.getFilename() + "\n" +
                "Date: " + item.getFormattedCreatedAt() + "\n" +
                "Size: " + item.getFormattedFileSize() + "\n\n" +
                "Safety Protocol:\n" +
                "An automatic verified Safety Pre-Restore Backup will be created before restoring.\n\n" +
                "Are you sure you want to proceed with database restore?"
        );

        ButtonType btnProceed = new ButtonType("Yes, Restore Database", ButtonBar.ButtonData.OK_DONE);
        ButtonType btnCancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        confirm.getButtonTypes().setAll(btnProceed, btnCancel);

        Optional<ButtonType> chosen = confirm.showAndWait();
        if (chosen.isEmpty() || chosen.get() != btnProceed) {
            return;
        }

        setOperationBusy(true, "Restoring database from: " + item.getFilename() + " (Safety backup in progress)...");

        Task<RestoreResult> task = new Task<>() {
            @Override
            protected RestoreResult call() {
                return BackupService.getInstance().restoreBackup(item.getBackupId());
            }
        };

        task.setOnSucceeded(e -> {
            setOperationBusy(false, null);
            RestoreResult result = task.getValue();
            if (result.isSuccessful()) {
                NavigationManager.getInstance().clearCache();
                NavigationManager.getInstance().refreshHeaderProfile();
                BackupService.getInstance().initializeScheduler();
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle("Database Restored Successfully");
                alert.setHeaderText("Database Restoration Complete");
                alert.setContentText(
                        result.getMessage() + "\n\n" +
                        "Restored from: " + result.getRestoredFromFilename() + "\n" +
                        "Safety Backup preserved as: " + result.getSafetyBackupFilename() + "\n" +
                        "Duration: " + String.format("%.1fs", result.getDurationMs() / 1000.0)
                );
                alert.showAndWait();
                showAlert("Database successfully restored from " + item.getFilename(), false);
            } else {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Restore Failed");
                alert.setHeaderText("Database Restoration Failed");
                alert.setContentText(result.getErrorMessage());
                alert.showAndWait();
                showAlert("Restore failed: " + result.getErrorMessage(), true);
            }
            loadHistoryAsync();
        });

        task.setOnFailed(e -> {
            setOperationBusy(false, null);
            Throwable ex = task.getException();
            LOGGER.log(Level.SEVERE, "Restore task failed: " + ex.getMessage(), ex);
            showAlert("Restore failed: " + ex.getMessage(), true);
            loadHistoryAsync();
        });

        Thread t = new Thread(task, "Bajimandi-RestoreDatabase");
        t.setDaemon(true);
        t.start();
    }

    private void setOperationBusy(boolean busy, String message) {
        btnBackupNow.setDisable(busy);
        btnSaveSettings.setDisable(busy);
        btnRefresh.setDisable(busy);
        tblBackupHistory.setDisable(busy);

        boxProgress.setVisible(busy);
        boxProgress.setManaged(busy);
        if (message != null) {
            lblProgressMessage.setText(message);
        }
    }

    private void showAlert(String message, boolean isError) {
        lblAlertMessage.setText(message);
        lblAlertMessage.setVisible(true);
        lblAlertMessage.setManaged(true);
        if (isError) {
            lblAlertMessage.setStyle("-fx-background-color: #fee2e2; -fx-text-fill: #991b1b; -fx-padding: 8 12; -fx-background-radius: 6; -fx-font-size: 12px; -fx-font-weight: bold;");
        } else {
            lblAlertMessage.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #166534; -fx-padding: 8 12; -fx-background-radius: 6; -fx-font-size: 12px; -fx-font-weight: bold;");
        }
    }
}

