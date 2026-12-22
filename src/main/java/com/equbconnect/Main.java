package com.equbconnect;

import com.equbconnect.network.EqubClient;
import com.equbconnect.ui.AppShell;
import com.equbconnect.ui.ClientSession;
import com.equbconnect.ui.LoginView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Entry point for the EqubConnect JavaFX Desktop Client.
 * Run with: mvn clean javafx:run
 */
public class Main extends Application {

    private Stage primaryStage;
    private ClientSession session;

    @Override
    public void start(Stage primaryStage) {
        this.primaryStage = primaryStage;
        this.session = new ClientSession(new EqubClient());

        primaryStage.setTitle("EqubConnect — Ethiopian Equb Management System");
        primaryStage.setMinWidth(1040);
        primaryStage.setMinHeight(680);

        showLoginScreen();
        primaryStage.show();
    }

    private void showLoginScreen() {
        LoginView loginView = new LoginView(session, this::showMainApplication);
        Scene scene = new Scene(loginView.getRoot(), 1080, 700);
        attachStylesheet(scene);
        primaryStage.setScene(scene);
    }

    private void showMainApplication() {
        AppShell appShell = new AppShell(session, this::showLoginScreen);
        Scene scene = new Scene(appShell.getRoot(), 1200, 760);
        attachStylesheet(scene);
        primaryStage.setScene(scene);
    }

    private void attachStylesheet(Scene scene) {
        var cssUrl = getClass().getResource("/css/style.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
