package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.model.Commodity;
import com.bajimandi.pjb.model.CommodityCategory;
import com.bajimandi.pjb.service.CommodityCategoryService;
import com.bajimandi.pjb.service.CommodityService;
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
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller for the Commodities & Categories screen.
 * Displays bilingual commodity names ("English Name (Marathi Name)") on the left
 * and inline category management for the selected commodity on the right.
 */
public class CommodityController {

    private static final Logger LOGGER = Logger.getLogger(CommodityController.class.getName());

    @FXML private TextField txtSearch;
    @FXML private Button btnClearSearch;
    @FXML private ComboBox<String> cmbStatusFilter;
    @FXML private ComboBox<String> cmbSortBy;
    @FXML private Button btnRefresh;
    @FXML private Button btnAddCommodity;

    @FXML private Label lblStatTotal;
    @FXML private Label lblStatActive;
    @FXML private Label lblStatInactive;

    @FXML private HBox boxLoading;
    @FXML private TableView<Commodity> tblCommodities;
    @FXML private TableColumn<Commodity, String> colCode;
    @FXML private TableColumn<Commodity, String> colName;
    @FXML private TableColumn<Commodity, String> colUnit;
    @FXML private TableColumn<Commodity, String> colStatus;
    @FXML private TableColumn<Commodity, Void> colActions;
    @FXML private Label lblRecordSummary;

    // Right Pane: Categories for Selected Commodity
    @FXML private Label lblSelectedCommodityTitle;
    @FXML private Label lblSelectedCommoditySubtitle;
    @FXML private VBox bannerCatError;
    @FXML private Label lblCatError;
    @FXML private VBox boxCategoryForm;
    @FXML private Label lblCatFormTitle;
    @FXML private TextField txtCatEnglishName;
    @FXML private TextField txtCatMarathiName;
    @FXML private Button btnCatCancelEdit;
    @FXML private Button btnCatSave;
    @FXML private TableView<CommodityCategory> tblCategories;
    @FXML private TableColumn<CommodityCategory, String> colCatDisplayName;
    @FXML private TableColumn<CommodityCategory, String> colCatStatus;
    @FXML private TableColumn<CommodityCategory, Void> colCatActions;

    private final CommodityService commodityService = new CommodityService();
    private final CommodityCategoryService categoryService = new CommodityCategoryService();

    private final ObservableList<Commodity> commodityList = FXCollections.observableArrayList();
    private final ObservableList<CommodityCategory> categoryList = FXCollections.observableArrayList();

    private Commodity selectedCommodity;
    private CommodityCategory categoryUnderEdit;
    private final java.util.concurrent.atomic.AtomicLong categoryLoadSeq = new java.util.concurrent.atomic.AtomicLong(0);
    private javafx.animation.PauseTransition searchDebounce;

    @FXML
    public void initialize() {
        setupTableColumns();
        setupCategoryTableColumns();
        setupFilters();

        searchDebounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(260));
        searchDebounce.setOnFinished(e -> loadCommoditiesAsync());
        txtSearch.textProperty().addListener((obs, o, n) -> searchDebounce.playFromStart());
        txtSearch.setOnAction(e -> {
            searchDebounce.stop();
            loadCommoditiesAsync();
        });
        loadCommoditiesAsync();
    }

    private void setupTableColumns() {
        colCode.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedCode()));
        colName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDisplayName()));
        colUnit.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getUnit()));

        colStatus.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus()));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                } else {
                    Label badge = new Label(status);
                    badge.getStyleClass().add("badge");
                    if ("ACTIVE".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 10px; -fx-background-radius: 4px; -fx-font-size: 13px;");
                    } else {
                        badge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #64748b; -fx-font-weight: bold; -fx-padding: 3px 10px; -fx-background-radius: 4px; -fx-font-size: 13px;");
                    }
                    setGraphic(badge);
                }
            }
        });

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit = new Button("Edit");
            private final Button btnToggleStatus = new Button();
            private final HBox actionBox = new HBox(8.0, btnEdit, btnToggleStatus);

            {
                actionBox.setAlignment(Pos.CENTER);
                btnEdit.setMinWidth(Region.USE_PREF_SIZE);
                btnEdit.getStyleClass().addAll("btn", "btn-secondary");
                btnEdit.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px;");

                btnToggleStatus.setMinWidth(Region.USE_PREF_SIZE);
                btnToggleStatus.getStyleClass().addAll("btn", "btn-secondary");
                btnToggleStatus.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px;");

                btnEdit.setOnAction(e -> {
                    TableRow<Commodity> row = getTableRow();
                    if (row != null && row.getItem() != null) openEditCommodityDialog(row.getItem());
                });

                btnToggleStatus.setOnAction(e -> {
                    TableRow<Commodity> row = getTableRow();
                    if (row != null && row.getItem() != null) handleToggleStatus(row.getItem());
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<Commodity> row = getTableRow();
                Commodity c = (row != null) ? row.getItem() : null;
                if (empty || c == null) {
                    setGraphic(null);
                } else {
                    if (c.isActive()) {
                        btnToggleStatus.setText("Deactivate");
                        btnToggleStatus.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px; -fx-text-fill: #b91c1c;");
                    } else {
                        btnToggleStatus.setText("Activate");
                        btnToggleStatus.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px; -fx-text-fill: #15803d;");
                    }
                    setGraphic(actionBox);
                }
            }
        });

        tblCommodities.setItems(commodityList);
        tblCommodities.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            onCommoditySelected(newSel);
        });
    }

    private void setupCategoryTableColumns() {
        colCatDisplayName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDisplayName()));

        colCatStatus.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus()));
        colCatStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                } else {
                    Label badge = new Label(status);
                    if ("ACTIVE".equalsIgnoreCase(status)) {
                        badge.setStyle("-fx-background-color: #dcfce7; -fx-text-fill: #15803d; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 13px;");
                    } else {
                        badge.setStyle("-fx-background-color: #f1f5f9; -fx-text-fill: #64748b; -fx-font-weight: bold; -fx-padding: 3px 8px; -fx-background-radius: 4px; -fx-font-size: 13px;");
                    }
                    setGraphic(badge);
                }
            }
        });

        colCatActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit = new Button("Edit");
            private final Button btnToggle = new Button();
            private final HBox box = new HBox(6.0, btnEdit, btnToggle);

            {
                box.setAlignment(Pos.CENTER);
                btnEdit.setMinWidth(Region.USE_PREF_SIZE);
                btnEdit.getStyleClass().addAll("btn", "btn-secondary");
                btnEdit.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px;");

                btnToggle.setMinWidth(Region.USE_PREF_SIZE);
                btnToggle.getStyleClass().addAll("btn", "btn-secondary");
                btnToggle.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px;");

                btnEdit.setOnAction(e -> {
                    TableRow<CommodityCategory> row = getTableRow();
                    if (row != null && row.getItem() != null) beginCategoryEdit(row.getItem());
                });

                btnToggle.setOnAction(e -> {
                    TableRow<CommodityCategory> row = getTableRow();
                    if (row != null && row.getItem() != null) handleToggleCategoryStatus(row.getItem());
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                TableRow<CommodityCategory> row = getTableRow();
                CommodityCategory cat = (row != null) ? row.getItem() : null;
                if (empty || cat == null) {
                    setGraphic(null);
                } else {
                    if (cat.isActive()) {
                        btnToggle.setText("Deactivate");
                        btnToggle.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px; -fx-text-fill: #b91c1c;");
                    } else {
                        btnToggle.setText("Activate");
                        btnToggle.setStyle("-fx-min-width: 0; -fx-font-size: 13px; -fx-padding: 4px 10px; -fx-text-fill: #15803d;");
                    }
                    setGraphic(box);
                }
            }
        });

        tblCategories.setItems(categoryList);
    }

    private void setupFilters() {
        cmbStatusFilter.setItems(FXCollections.observableArrayList("All Commodities", "Active Only", "Inactive Only"));
        cmbStatusFilter.setValue("All Commodities");
        cmbStatusFilter.valueProperty().addListener((obs, o, n) -> loadCommoditiesAsync());

        cmbSortBy.setItems(FXCollections.observableArrayList("Name (A-Z)", "Newest First"));
        cmbSortBy.setValue("Name (A-Z)");
        cmbSortBy.valueProperty().addListener((obs, o, n) -> loadCommoditiesAsync());
    }

    public void loadCommoditiesAsync() {
        if (boxLoading != null) {
            boxLoading.setVisible(true);
            boxLoading.setManaged(true);
        }

        String searchRaw = txtSearch != null ? txtSearch.getText() : null;
        String query = (searchRaw != null && !searchRaw.isBlank()) ? searchRaw.trim() : null;

        String statusSelection = cmbStatusFilter != null ? cmbStatusFilter.getValue() : "All Commodities";
        String statusFilter = "ALL";
        if ("Active Only".equalsIgnoreCase(statusSelection)) {
            statusFilter = "ACTIVE";
        } else if ("Inactive Only".equalsIgnoreCase(statusSelection)) {
            statusFilter = "INACTIVE";
        }

        String sortSelection = cmbSortBy != null ? cmbSortBy.getValue() : "Name (A-Z)";
        String sortBy = "NEWEST".equalsIgnoreCase(sortSelection) || "Newest First".equalsIgnoreCase(sortSelection)
                ? "NEWEST" : "NAME";

        final String finalStatusFilter = statusFilter;
        final String finalSortBy = sortBy;

        Task<List<Commodity>> loadTask = new Task<>() {
            @Override
            protected List<Commodity> call() {
                return commodityService.searchCommodities(query, finalStatusFilter, finalSortBy);
            }
        };

        loadTask.setOnSucceeded(e -> {
            List<Commodity> results = loadTask.getValue();
            Long prevSelectedId = selectedCommodity != null ? selectedCommodity.getId() : null;
            commodityList.setAll(results);

            if (!results.isEmpty()) {
                Commodity toSelect = results.get(0);
                if (prevSelectedId != null) {
                    for (Commodity c : results) {
                        if (prevSelectedId.equals(c.getId())) {
                            toSelect = c;
                            break;
                        }
                    }
                }
                tblCommodities.getSelectionModel().select(toSelect);
            } else {
                onCommoditySelected(null);
            }

            int total = results.size();
            long activeCount = results.stream().filter(Commodity::isActive).count();
            long inactiveCount = total - activeCount;

            if (!"ALL".equalsIgnoreCase(finalStatusFilter) || query != null) {
                Task<List<Commodity>> allTask = new Task<>() {
                    @Override
                    protected List<Commodity> call() {
                        return commodityService.getAllCommodities();
                    }
                };
                allTask.setOnSucceeded(ev -> {
                    List<Commodity> all = allTask.getValue();
                    long allActive = all.stream().filter(Commodity::isActive).count();
                    updateKpis(all.size(), allActive, all.size() - allActive);
                });
                new Thread(allTask).start();
            } else {
                updateKpis(total, activeCount, inactiveCount);
            }

            if (lblRecordSummary != null) {
                lblRecordSummary.setText("Showing " + results.size() + " commodity record(s)");
            }

            if (boxLoading != null) {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
            }
        });

        loadTask.setOnFailed(e -> {
            LOGGER.log(Level.SEVERE, "Failed to load commodities", loadTask.getException());
            if (boxLoading != null) {
                boxLoading.setVisible(false);
                boxLoading.setManaged(false);
            }
            showErrorMessage("Error Loading Commodities", "Failed to retrieve commodity list from database:\n" +
                    loadTask.getException().getMessage());
        });

        new Thread(loadTask).start();
    }

    private void onCommoditySelected(Commodity commodity) {
        this.selectedCommodity = commodity;
        resetCategoryForm();

        if (commodity == null || commodity.getId() == null) {
            lblSelectedCommodityTitle.setText("Select a Commodity");
            lblSelectedCommoditySubtitle.setText("Choose a commodity on the left to add or edit its categories.");
            boxCategoryForm.setDisable(true);
            categoryList.clear();
            return;
        }

        lblSelectedCommodityTitle.setText("Categories: " + commodity.getDisplayName());
        if (commodity.isActive()) {
            lblSelectedCommoditySubtitle.setText("Manage varieties for " + commodity.getDisplayName());
            boxCategoryForm.setDisable(false);
        } else {
            lblSelectedCommoditySubtitle.setText("Commodity is INACTIVE — activate it to add or edit varieties");
            boxCategoryForm.setDisable(true);
        }
        loadCategoriesForSelectedAsync();
    }

    private void loadCategoriesForSelectedAsync() {
        if (selectedCommodity == null || selectedCommodity.getId() == null) return;
        final Long commodityId = selectedCommodity.getId();
        final long seq = categoryLoadSeq.incrementAndGet();

        Task<List<CommodityCategory>> task = new Task<>() {
            @Override
            protected List<CommodityCategory> call() {
                return categoryService.getCategoriesByCommodity(commodityId, false);
            }

            @Override
            protected void succeeded() {
                if (categoryLoadSeq.get() != seq || selectedCommodity == null || !commodityId.equals(selectedCommodity.getId())) {
                    return;
                }
                categoryList.setAll(getValue());
            }

            @Override
            protected void failed() {
                if (categoryLoadSeq.get() == seq) {
                    showCatError(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(getException(), "loading categories"));
                }
            }
        };
        Thread t = new Thread(task, "load-selected-commodity-categories");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleSaveCategory() {
        hideCatError();
        if (selectedCommodity == null || selectedCommodity.getId() == null) {
            showCatError("Please select a commodity first.");
            return;
        }
        if (!selectedCommodity.isActive()) {
            showCatError("Cannot add or edit categories for an INACTIVE commodity.");
            return;
        }

        String nameEn = txtCatEnglishName.getText() != null ? txtCatEnglishName.getText().trim() : "";
        String nameMr = txtCatMarathiName.getText() != null ? txtCatMarathiName.getText().trim() : "";

        if (nameEn.isEmpty()) {
            showCatError("English category name is required.");
            txtCatEnglishName.requestFocus();
            return;
        }

        btnCatSave.setDisable(true);
        final Long commId = selectedCommodity.getId();
        final CommodityCategory editing = categoryUnderEdit;

        Task<Void> saveTask = new Task<>() {
            @Override
            protected Void call() {
                if (editing == null) {
                    CommodityCategory cat = new CommodityCategory(commId, nameEn, nameMr, null);
                    categoryService.createCategory(cat);
                } else {
                    editing.setCategoryName(nameEn);
                    editing.setMarathiName(nameMr);
                    categoryService.updateCategory(editing);
                }
                return null;
            }
        };
        saveTask.setOnSucceeded(e -> {
            btnCatSave.setDisable(false);
            resetCategoryForm();
            loadCategoriesForSelectedAsync();
        });
        saveTask.setOnFailed(e -> {
            btnCatSave.setDisable(false);
            Throwable ex = saveTask.getException();
            LOGGER.log(Level.WARNING, "Error saving category", ex);
            showCatError(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(ex, "saving category"));
        });
        Thread t = new Thread(saveTask, "save-commodity-category");
        t.setDaemon(true);
        t.start();
    }

    private void beginCategoryEdit(CommodityCategory cat) {
        if (cat == null) return;
        this.categoryUnderEdit = cat;
        lblCatFormTitle.setText("Edit Category: " + cat.getDisplayName());
        txtCatEnglishName.setText(cat.getCategoryName());
        txtCatMarathiName.setText(cat.getMarathiName() != null ? cat.getMarathiName() : "");
        btnCatCancelEdit.setVisible(true);
        btnCatCancelEdit.setManaged(true);
        btnCatSave.setText("Update Category");
        txtCatEnglishName.requestFocus();
    }

    @FXML
    private void handleCancelCategoryEdit() {
        resetCategoryForm();
    }

    private void resetCategoryForm() {
        this.categoryUnderEdit = null;
        if (lblCatFormTitle != null) lblCatFormTitle.setText("Add Category");
        if (txtCatEnglishName != null) txtCatEnglishName.clear();
        if (txtCatMarathiName != null) txtCatMarathiName.clear();
        if (btnCatCancelEdit != null) {
            btnCatCancelEdit.setVisible(false);
            btnCatCancelEdit.setManaged(false);
        }
        if (btnCatSave != null) btnCatSave.setText("Save Category");
        hideCatError();
    }

    private void handleToggleCategoryStatus(CommodityCategory cat) {
        if (cat == null) return;
        hideCatError();
        String newStatus = cat.isActive() ? "INACTIVE" : "ACTIVE";
        Task<Void> toggleTask = new Task<>() {
            @Override
            protected Void call() {
                categoryService.setStatus(cat.getCategoryId(), newStatus);
                return null;
            }
        };
        toggleTask.setOnSucceeded(e -> loadCategoriesForSelectedAsync());
        toggleTask.setOnFailed(e -> showCatError(com.bajimandi.pjb.util.ErrorMessageHelper.toFriendlyMessage(
                toggleTask.getException(), "updating category status")));
        Thread t = new Thread(toggleTask, "toggle-category-status");
        t.setDaemon(true);
        t.start();
    }

    private void updateKpis(long total, long active, long inactive) {
        if (lblStatTotal != null) lblStatTotal.setText(String.valueOf(total));
        if (lblStatActive != null) lblStatActive.setText(String.valueOf(active));
        if (lblStatInactive != null) lblStatInactive.setText(String.valueOf(inactive));
    }

    @FXML
    private void handleClearSearch() {
        if (txtSearch != null) {
            txtSearch.clear();
        }
        loadCommoditiesAsync();
    }

    @FXML
    private void handleRefresh() {
        loadCommoditiesAsync();
    }

    @FXML
    private void handleAddCommodity() {
        openEditCommodityDialog(null);
    }

    @FXML
    private void handleOpenExpenseCategories() {
        NavigationManager.getInstance().navigateTo(ViewType.EXPENSE_CATEGORIES);
    }

    private void openEditCommodityDialog(Commodity commodity) {
        try {
            URL fxmlUrl = getClass().getResource("/com/bajimandi/pjb/view/fxml/commodity-form-dialog.fxml");
            if (fxmlUrl == null) {
                showErrorMessage("Error", "Could not find commodity form FXML file.");
                return;
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            CommodityFormDialogController dialogController = loader.getController();
            dialogController.setCommodity(commodity);
            dialogController.setOnSaveSuccess(saved -> loadCommoditiesAsync());

            Stage dialogStage = new Stage();
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setTitle(commodity == null ? "New Commodity" : "Edit Commodity");
            dialogStage.setScene(new Scene(root));
            dialogStage.setResizable(false);
            dialogStage.showAndWait();

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to open commodity form dialog", e);
            showErrorMessage("Error", "Could not open dialog: " + e.getMessage());
        }
    }

    private void handleToggleStatus(Commodity commodity) {
        if (commodity == null || commodity.getId() == null) return;

        if (commodity.isActive()) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Deactivate Commodity");
            confirm.setHeaderText("Deactivate commodity: " + commodity.getDisplayName() + "?");
            confirm.setContentText("Inactive commodities cannot be selected for new bills or sales.\n" +
                    "Existing bills, ledger records, and reports will preserve historical data.");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        commodityService.deactivateCommodity(commodity.getId());
                        return null;
                    }
                };
                task.setOnSucceeded(e -> loadCommoditiesAsync());
                task.setOnFailed(e -> showErrorMessage("Deactivation Failed", task.getException().getMessage()));
                new Thread(task).start();
            }
        } else {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Activate Commodity");
            confirm.setHeaderText("Activate commodity: " + commodity.getDisplayName() + "?");
            confirm.setContentText("This commodity will become available for selection in new bills and customer sales.");

            Optional<ButtonType> result = confirm.showAndWait();
            if (result.isPresent() && result.get() == ButtonType.OK) {
                Task<Void> task = new Task<>() {
                    @Override
                    protected Void call() {
                        commodityService.reactivateCommodity(commodity.getId());
                        return null;
                    }
                };
                task.setOnSucceeded(e -> loadCommoditiesAsync());
                task.setOnFailed(e -> showErrorMessage("Activation Failed", task.getException().getMessage()));
                new Thread(task).start();
            }
        }
    }

    private void showCatError(String msg) {
        if (lblCatError != null && bannerCatError != null) {
            lblCatError.setText(msg);
            bannerCatError.setVisible(true);
            bannerCatError.setManaged(true);
        }
    }

    private void hideCatError() {
        if (bannerCatError != null) {
            bannerCatError.setVisible(false);
            bannerCatError.setManaged(false);
        }
    }

    private void showErrorMessage(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
