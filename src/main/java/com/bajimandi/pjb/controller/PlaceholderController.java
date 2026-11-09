package com.bajimandi.pjb.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Controller for the reusable module placeholder view.
 * Displays planned features, descriptions, and category information for modules scheduled
 * in subsequent development phases.
 */
public class PlaceholderController {

    @FXML
    private Label lblCategory;

    @FXML
    private Label lblIcon;

    @FXML
    private Label lblTitle;

    @FXML
    private Label lblDescription;

    @FXML
    private VBox featureListBox;

    @FXML
    private Button btnBackToDashboard;

    private ViewType currentViewType;

    @FXML
    public void initialize() {
        // Default initialization if needed
    }

    /**
     * Populates the placeholder view with the specified module metadata.
     *
     * @param viewType The navigation view type to display.
     */
    public void setViewType(ViewType viewType) {
        this.currentViewType = viewType;
        if (viewType == null) {
            return;
        }

        if (lblCategory != null) {
            lblCategory.setText(viewType.getCategory());
        }

        if (lblIcon != null) {
            lblIcon.setText(viewType.getIconGlyph());
        }

        if (lblTitle != null) {
            lblTitle.setText(viewType.getTitle());
        }

        if (lblDescription != null) {
            lblDescription.setText(viewType.getDescription());
        }

        if (featureListBox != null) {
            featureListBox.getChildren().clear();
            for (String feature : viewType.getPlannedFeatures()) {
                HBox row = new HBox(10);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("feature-item-row");

                Label check = new Label("✓");
                check.getStyleClass().add("feature-check-icon");

                Label text = new Label(feature);
                text.setWrapText(true);
                text.getStyleClass().add("feature-item-text");

                row.getChildren().addAll(check, text);
                featureListBox.getChildren().add(row);
            }
        }
    }

    @FXML
    private void onBackToDashboard() {
        NavigationManager.getInstance().navigateTo(ViewType.DASHBOARD);
    }
}

