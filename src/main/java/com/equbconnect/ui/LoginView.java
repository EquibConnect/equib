package com.equbconnect.ui;

import com.google.gson.JsonObject;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Modern split-panel Login screen with EqubConnect branding, live server
 * connection test, input validation, and async authentication via JavaFX Task.
 */
public class LoginView {

    private final ClientSession session;
    private final Runnable onLoginSuccess;
    private final StackPane root;

    private final TextField hostField = new TextField();
    private final TextField portField = new TextField();
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Label connectionPill = new Label("Checking server...");
    private final Label errorLabel = new Label();
    private final Button loginButton = new Button("Sign In");
    private final Button testButton = new Button("Test");

    public LoginView(ClientSession session, Runnable onLoginSuccess) {
        this.session = session;
        this.onLoginSuccess = onLoginSuccess;
        this.root = buildLayout();
        checkConnection();
    }

    public Parent getRoot() {
        return root;
    }

    private StackPane buildLayout() {
        StackPane wrapper = new StackPane();
        wrapper.getStyleClass().add("login-root");
        wrapper.setPadding(new Insets(36));

        HBox shell = new HBox();
        shell.getStyleClass().add("login-shell");
        shell.setMaxWidth(920);
        shell.setMaxHeight(570);

        VBox brandPanel = buildBrandPanel();
        brandPanel.setPrefWidth(390);
        VBox formPanel = buildFormPanel();
        HBox.setHgrow(formPanel, Priority.ALWAYS);

        shell.getChildren().addAll(brandPanel, formPanel);
        wrapper.getChildren().add(shell);
        return wrapper;
    }

    private VBox buildBrandPanel() {
        VBox panel = new VBox(18);
        panel.getStyleClass().add("login-brand-panel");
        panel.setAlignment(Pos.TOP_LEFT);

        // Simple geometric Equb circle logo
        StackPane logoBadge = new StackPane();
        Circle outer = new Circle(26, Color.web("#2563EB"));
        Circle inner = new Circle(16, Color.web("#60A5FA", 0.35));
        Label logoText = new Label("EC");
        logoText.setStyle("-fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold;");
        logoBadge.getChildren().addAll(outer, inner, logoText);

        Label title = new Label("EqubConnect");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 30px; -fx-font-weight: bold;");

        Label tagline = new Label("Ethiopian Equb Contribution &\nPayout Rotation Management System");
        tagline.setStyle("-fx-text-fill: #BFDBFE; -fx-font-size: 14px; -fx-line-spacing: 3;");
        tagline.setWrapText(true);

        Label uniTag = new Label("Addis Ababa University • OOP Course Project");
        uniTag.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11.5px;");

        VBox featureList = new VBox(8);
        featureList.getChildren().addAll(
                createBullet("Simple TCP Socket Client-Server Architecture"),
                createBullet("PBKDF2 Password Hashing & SHA-256 Audit Chain"),
                createBullet("Fair Draws with Java SecureRandom"),
                createBullet("Payment Proof Upload & Treasurer Review")
        );

        VBox demoBox = new VBox(5);
        demoBox.getStyleClass().add("demo-box");
        Label demoTitle = new Label("DEMONSTRATION ACCOUNTS");
        demoTitle.setStyle("-fx-text-fill: #93C5FD; -fx-font-size: 10.5px; -fx-font-weight: bold;");
        Label demo1 = new Label("Admin:      admin  /  Admin@123");
        Label demo2 = new Label("Treasurer:  treasurer  /  Treasurer@123");
        Label demo3 = new Label("Member:     member5  /  Member@123");
        for (Label l : new Label[]{demo1, demo2, demo3}) {
            l.setStyle("-fx-text-fill: #E2E8F0; -fx-font-size: 11.5px; -fx-font-family: monospace;");
        }
        demoBox.getChildren().addAll(demoTitle, demo1, demo2, demo3);

        VBox spacer = new VBox();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        panel.getChildren().addAll(logoBadge, title, tagline, uniTag, featureList, spacer, demoBox);
        return panel;
    }

    private Label createBullet(String text) {
        Label label = new Label("•  " + text);
        label.setStyle("-fx-text-fill: #E2E8F0; -fx-font-size: 12.5px;");
        label.setWrapText(true);
        return label;
    }

    private VBox buildFormPanel() {
        VBox panel = new VBox(16);
        panel.getStyleClass().add("login-form-panel");
        panel.setAlignment(Pos.CENTER_LEFT);

        HBox headerRow = new HBox(10);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        VBox titleGroup = new VBox(3);
        Label welcome = new Label("Welcome back");
        welcome.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");
        Label subtitle = new Label("Connect to the central server and sign in to continue.");
        subtitle.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #64748B;");
        titleGroup.getChildren().addAll(welcome, subtitle);

        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        connectionPill.getStyleClass().addAll("badge", "badge-slate");
        headerRow.getChildren().addAll(titleGroup, spacer, connectionPill);

        // Server connection row
        Label serverLabel = new Label("SERVER ENDPOINT (TCP)");
        serverLabel.getStyleClass().add("field-label");
        hostField.setText(session.getClient().getHost());
        hostField.setPromptText("Server IP (e.g., 127.0.0.1)");
        HBox.setHgrow(hostField, Priority.ALWAYS);

        portField.setText(String.valueOf(session.getClient().getPort()));
        portField.setPromptText("Port");
        portField.setPrefWidth(82);

        testButton.getStyleClass().add("btn-secondary");
        testButton.setOnAction(e -> checkConnection());
        HBox serverRow = new HBox(8, hostField, portField, testButton);
        serverRow.setAlignment(Pos.CENTER_LEFT);

        // Credentials
        Label userLabel = new Label("USERNAME");
        userLabel.getStyleClass().add("field-label");
        usernameField.setPromptText("e.g., admin, treasurer, or member5");

        Label passLabel = new Label("PASSWORD");
        passLabel.getStyleClass().add("field-label");
        passwordField.setPromptText("Enter your password");
        passwordField.setOnAction(e -> performLogin());

        errorLabel.getStyleClass().add("error-box");
        errorLabel.setWrapText(true);
        errorLabel.setMaxWidth(Double.MAX_VALUE);
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        loginButton.getStyleClass().add("btn-primary");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setDefaultButton(true);
        loginButton.setStyle("-fx-font-size: 14px; -fx-padding: 12 20 12 20;");
        loginButton.setOnAction(e -> performLogin());

        Label footerHint = new Label("Passwords are verified on the server using PBKDF2WithHmacSHA256.");
        footerHint.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 11px;");

        panel.getChildren().addAll(
                headerRow,
                new VBox(6, serverLabel, serverRow),
                new VBox(6, userLabel, usernameField),
                new VBox(6, passLabel, passwordField),
                errorLabel,
                loginButton,
                footerHint
        );
        return panel;
    }

    private boolean applyEndpointSettings() {
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        if (host.isEmpty()) {
            showError("Server IP address cannot be empty.");
            return false;
        }
        try {
            int port = Integer.parseInt(portText);
            if (port < 1 || port > 65535) {
                showError("Port must be between 1 and 65535.");
                return false;
            }
            session.getClient().updateServerEndpoint(host, port);
            return true;
        } catch (NumberFormatException ex) {
            showError("Port must be a valid number (default: 5050).");
            return false;
        }
    }

    private void checkConnection() {
        if (!applyEndpointSettings()) {
            return;
        }
        setBadge("Connecting...", "badge-slate");
        testButton.setDisable(true);
        session.sendAsync("PING", new JsonObject(),
                res -> {
                    testButton.setDisable(false);
                    String status = res.getData().has("integrityStatus")
                            ? res.getData().get("integrityStatus").getAsString()
                            : "ONLINE";
                    if ("INTEGRITY WARNING".equals(status)) {
                        setBadge("Online (Warning)", "badge-amber");
                    } else {
                        setBadge("Connected", "badge-green");
                    }
                    hideError();
                },
                err -> {
                    testButton.setDisable(false);
                    setBadge("Disconnected", "badge-red");
                });
    }

    private void performLogin() {
        hideError();
        if (!applyEndpointSettings()) {
            return;
        }
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        if (username.isEmpty() || password.isEmpty()) {
            showError("Please enter both your username and password.");
            return;
        }

        loginButton.setDisable(true);
        loginButton.setText("Signing in...");

        JsonObject payload = new JsonObject();
        payload.addProperty("username", username);
        payload.addProperty("password", password);

        session.sendAsync("LOGIN", payload,
                res -> {
                    loginButton.setDisable(false);
                    loginButton.setText("Sign In");
                    JsonObject data = res.getData();
                    session.setAuthenticatedUser(
                            data.get("token").getAsString(),
                            data.get("username").getAsString(),
                            data.get("role").getAsString(),
                            data.get("personId").getAsString(),
                            data.get("fullName").getAsString()
                    );
                    setBadge("Connected", "badge-green");
                    onLoginSuccess.run();
                },
                err -> {
                    loginButton.setDisable(false);
                    loginButton.setText("Sign In");
                    showError(err);
                });
    }

    private void setBadge(String text, String styleClass) {
        connectionPill.setText(text);
        connectionPill.getStyleClass().setAll("badge", styleClass);
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }
}
