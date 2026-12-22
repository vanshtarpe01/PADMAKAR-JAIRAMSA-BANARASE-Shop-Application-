package com.bajimandi.pjb.controller;

import com.bajimandi.pjb.config.AppConfig;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Top-level application stage manager.
 * Coordinates transitions between Login, Initial Setup, and Main Application screens.
 */
public class StageManager {

    private static final Logger LOGGER = Logger.getLogger(StageManager.class.getName());
    private static final StageManager INSTANCE = new StageManager();

    private static final String LOGIN_FXML = "/com/bajimandi/pjb/view/fxml/login.fxml";
    private static final String INITIAL_SETUP_FXML = "/com/bajimandi/pjb/view/fxml/initial-setup.fxml";
    private static final String MAIN_LAYOUT_FXML = "/com/bajimandi/pjb/view/fxml/main-layout.fxml";

    private static final List<String> MAIN_STYLESHEETS = List.of(
            "/com/bajimandi/pjb/view/css/main.css",
            "/com/bajimandi/pjb/view/css/sidebar.css",
            "/com/bajimandi/pjb/view/css/components.css"
    );

    private static final List<String> AUTH_STYLESHEETS = List.of(
            "/com/bajimandi/pjb/view/css/main.css",
            "/com/bajimandi/pjb/view/css/components.css"
    );

    private Stage primaryStage;

    private StageManager() {
    }

    public static StageManager getInstance() {
        return INSTANCE;
    }

    public void setPrimaryStage(Stage stage) {
        this.primaryStage = stage;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    /**
     * Configures a modal Stage with screen-bounded dimensions and centered placement
     * so its title bar and top-right close (X) button are always visible on screen.
     */
    public void configureModalStage(Stage stage, Parent root, double prefWidth, double prefHeight,
                                    double minWidth, double minHeight) {
        if (stage == null || root == null) {
            return;
        }
        javafx.geometry.Rectangle2D bounds = javafx.stage.Screen.getPrimary().getVisualBounds();
        double targetW = Math.min(prefWidth, Math.max(400.0, bounds.getWidth() - 40.0));
        double targetH = Math.min(prefHeight, Math.max(360.0, bounds.getHeight() - 50.0));

        if (primaryStage != null && stage.getOwner() == null && stage != primaryStage) {
            stage.initOwner(primaryStage);
        }
        stage.setScene(new Scene(root, targetW, targetH));
        stage.setResizable(true);
        stage.setMinWidth(Math.min(minWidth, targetW));
        stage.setMinHeight(Math.min(minHeight, targetH));
        stage.setMaxWidth(bounds.getWidth() - 16.0);
        stage.setMaxHeight(bounds.getHeight() - 16.0);
        stage.centerOnScreen();
    }

    /**
     * Displays the Owner Login screen.
     */
    public void showLogin() {
        switchScene(LOGIN_FXML, AUTH_STYLESHEETS, "Bajimandi Management System PJB - Login");
    }

    /**
     * Displays the First-Time Owner Setup screen.
     */
    public void showInitialSetup() {
        switchScene(INITIAL_SETUP_FXML, AUTH_STYLESHEETS, "Bajimandi Management System PJB - First-Time Setup");
    }

    /**
     * Displays the Main Application Layout with the sidebar and dashboard.
     */
    public void showMainLayout() {
        switchScene(MAIN_LAYOUT_FXML, MAIN_STYLESHEETS, AppConfig.getInstance().getAppName());
    }

    private void switchScene(String fxmlPath, List<String> stylesheets, String windowTitle) {
        if (primaryStage == null) {
            LOGGER.severe("Cannot switch scene: Primary stage has not been registered with StageManager");
            return;
        }

        try {
            URL fxmlUrl = getClass().getResource(fxmlPath);
            if (fxmlUrl == null) {
                throw new IllegalStateException("FXML resource not found: " + fxmlPath);
            }

            FXMLLoader loader = new FXMLLoader(fxmlUrl);
            Parent root = loader.load();

            AppConfig config = AppConfig.getInstance();
            javafx.geometry.Rectangle2D screenBounds = javafx.stage.Screen.getPrimary().getVisualBounds();
            double targetWidth = Math.min(config.getWindowWidth(), screenBounds.getWidth() - 16);
            double targetHeight = Math.min(config.getWindowHeight(), screenBounds.getHeight() - 16);

            Scene scene = primaryStage.getScene();

            if (scene == null) {
                scene = new Scene(root, targetWidth, targetHeight);
                primaryStage.setScene(scene);
            } else {
                scene.setRoot(root);
            }

            scene.getStylesheets().clear();
            for (String css : stylesheets) {
                URL cssUrl = getClass().getResource(css);
                if (cssUrl != null) {
                    scene.getStylesheets().add(cssUrl.toExternalForm());
                }
            }

            primaryStage.setTitle(windowTitle);
            primaryStage.setMinWidth(Math.min(config.getMinWindowWidth(), screenBounds.getWidth()));
            primaryStage.setMinHeight(Math.min(config.getMinWindowHeight(), screenBounds.getHeight()));

            if (MAIN_LAYOUT_FXML.equals(fxmlPath)) {
                primaryStage.setMaximized(true);
            }

            if (!primaryStage.isShowing()) {
                primaryStage.centerOnScreen();
                primaryStage.show();
            }

            LOGGER.info("Switched scene to: " + fxmlPath);

        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to load scene from " + fxmlPath + ": " + e.getMessage(), e);
            throw new RuntimeException("Failed to load interface: " + fxmlPath, e);
        }
    }
}

