package com.equbconnect.ui;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Main application shell using a BorderPane layout:
 * - Left: Dark navy navigation sidebar
 * - Top: Clean white header bar with title, role badge, and integrity pill
 * - Center: Active screen content inside a scrollable light canvas
 */
public class AppShell {

    private final ClientSession session;
    private final Runnable onLogout;
    private final BorderPane root = new BorderPane();
    private final StackPane contentContainer = new StackPane();

    private final Label pageTitleLabel = new Label("Dashboard");
    private final Label pageSubtitleLabel = new Label("Overview of your Ethiopian Equb group");
    private final Label integrityPill = new Label("Connected");

    private final Map<String, Button> navButtons = new LinkedHashMap<>();

    private final DashboardView dashboardView;
    private final MembersView membersView;
    private final ContributionsView contributionsView;
    private final RotationView rotationView;
    private final AuditSecurityView auditSecurityView;

    private String currentKey = "DASHBOARD";

    public AppShell(ClientSession session, Runnable onLogout) {
        this.session = session;
        this.onLogout = onLogout;

        this.dashboardView = new DashboardView(session, this::updateIntegrityBadge);
        this.membersView = new MembersView(session);
        this.contributionsView = new ContributionsView(session);
        this.rotationView = new RotationView(session);
        this.auditSecurityView = new AuditSecurityView(session, this::updateIntegrityBadge);

        root.setLeft(buildSidebar());
        root.setTop(buildTopBar());

        ScrollPane scrollPane = new ScrollPane(contentContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);
        contentContainer.getStyleClass().add("content-area");
        root.setCenter(scrollPane);

        switchScreen("DASHBOARD");
    }

    public Parent getRoot() {
        return root;
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(6);
        sidebar.getStyleClass().add("sidebar");

        // Branding header
        HBox brandRow = new HBox(11);
        brandRow.setAlignment(Pos.CENTER_LEFT);
        StackPane badge = new StackPane();
        badge.getStyleClass().add("brand-badge");
        Label badgeTxt = new Label("EC");
        badgeTxt.getStyleClass().add("brand-badge-text");
        badge.getChildren().add(badgeTxt);

        VBox brandLabels = new VBox(1);
        Label title = new Label("EqubConnect");
        title.getStyleClass().add("brand-title");
        Label sub = new Label("AAU OOP Edition");
        sub.getStyleClass().add("brand-subtitle");
        brandLabels.getChildren().addAll(title, sub);
        brandRow.getChildren().addAll(badge, brandLabels);

        Label menuLabel = new Label("NAVIGATION");
        menuLabel.getStyleClass().add("nav-section-label");

        addNavButton(sidebar, "DASHBOARD", "Dashboard");
        addNavButton(sidebar, "MEMBERS", session.isMember() ? "My Profile" : "Members");
        addNavButton(sidebar, "CONTRIBUTIONS", "Contributions");
        addNavButton(sidebar, "ROTATION", "Rotation & Payouts");

        if (session.isAdmin() || session.isTreasurer()) {
            Label securityLabel = new Label("ADMINISTRATION");
            securityLabel.getStyleClass().add("nav-section-label");
            sidebar.getChildren().add(securityLabel);
            addNavButton(sidebar, "SECURITY", "Audit & Security");
        }

        VBox spacer = new VBox();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        // User info card at bottom of sidebar
        VBox footer = new VBox(6);
        footer.getStyleClass().add("sidebar-footer");
        Label userName = new Label(session.getFullName());
        userName.getStyleClass().add("sidebar-footer-title");
        Label userMeta = new Label(session.getUsername() + " • " + session.getPersonId());
        userMeta.getStyleClass().add("sidebar-footer-sub");

        Label rolePill = new Label(session.getRole());
        String roleStyle = session.isAdmin() ? "badge-blue"
                : session.isTreasurer() ? "badge-amber" : "badge-green";
        rolePill.getStyleClass().addAll("badge", roleStyle);

        Button logoutBtn = new Button("Sign Out");
        logoutBtn.getStyleClass().add("btn-logout");
        logoutBtn.setMaxWidth(Double.MAX_VALUE);
        logoutBtn.setOnAction(e -> performLogout());

        footer.getChildren().addAll(userName, userMeta, rolePill, logoutBtn);

        sidebar.getChildren().add(0, brandRow);
        sidebar.getChildren().add(1, menuLabel);
        sidebar.getChildren().addAll(spacer, footer);
        return sidebar;
    }

    private void addNavButton(VBox sidebar, String key, String label) {
        Button button = new Button(label);
        button.getStyleClass().add("nav-button");
        button.setOnAction(e -> switchScreen(key));
        navButtons.put(key, button);
        sidebar.getChildren().add(button);
    }

    private HBox buildTopBar() {
        HBox topbar = new HBox(14);
        topbar.getStyleClass().add("topbar");

        VBox titleBox = new VBox(2);
        pageTitleLabel.getStyleClass().add("page-title");
        pageSubtitleLabel.getStyleClass().add("page-subtitle");
        titleBox.getChildren().addAll(pageTitleLabel, pageSubtitleLabel);

        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        integrityPill.getStyleClass().addAll("badge", "badge-green");

        Button refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("btn-secondary");
        refreshBtn.setOnAction(e -> refreshCurrentScreen());

        topbar.getChildren().addAll(titleBox, spacer, integrityPill, refreshBtn);
        return topbar;
    }

    private void switchScreen(String key) {
        this.currentKey = key;
        for (Map.Entry<String, Button> entry : navButtons.entrySet()) {
            entry.getValue().getStyleClass().remove("nav-button-active");
            if (entry.getKey().equals(key)) {
                entry.getValue().getStyleClass().add("nav-button-active");
            }
        }

        switch (key) {
            case "DASHBOARD" -> {
                pageTitleLabel.setText("Dashboard");
                pageSubtitleLabel.setText("Live Equb pool status, cycle progress, and recent server activities");
                contentContainer.getChildren().setAll(dashboardView.getRoot());
                dashboardView.refresh();
            }
            case "MEMBERS" -> {
                pageTitleLabel.setText(session.isMember() ? "My Profile" : "Members Management");
                pageSubtitleLabel.setText(session.isMember()
                        ? "View your Equb membership and payout eligibility"
                        : "Search, register, and manage Equb participants and group settings");
                contentContainer.getChildren().setAll(membersView.getRoot());
                membersView.refresh();
            }
            case "CONTRIBUTIONS" -> {
                pageTitleLabel.setText("Contributions & Payment Proofs");
                pageSubtitleLabel.setText(session.isMember()
                        ? "Submit your bank or Telebirr receipt and track treasurer approval"
                        : "Review uploaded payment proofs and approve or reject submissions");
                contentContainer.getChildren().setAll(contributionsView.getRoot());
                contributionsView.refresh();
            }
            case "ROTATION" -> {
                pageTitleLabel.setText("Rotation & Payouts");
                pageSubtitleLabel.setText("Fair payout draws using PayoutPolicy (SecureRandom) and permanent history");
                contentContainer.getChildren().setAll(rotationView.getRoot());
                rotationView.refresh();
            }
            case "SECURITY" -> {
                pageTitleLabel.setText("Audit Log & Security");
                pageSubtitleLabel.setText("SHA-256 hash chain verification, file checksums, and server connection status");
                contentContainer.getChildren().setAll(auditSecurityView.getRoot());
                auditSecurityView.refresh(false);
            }
            default -> {
            }
        }
    }

    private void refreshCurrentScreen() {
        switchScreen(currentKey);
    }

    private void updateIntegrityBadge(String statusLabel) {
        if ("INTEGRITY WARNING".equalsIgnoreCase(statusLabel)) {
            integrityPill.setText("INTEGRITY WARNING");
            integrityPill.getStyleClass().setAll("badge", "badge-red");
        } else {
            integrityPill.setText("INTEGRITY VERIFIED");
            integrityPill.getStyleClass().setAll("badge", "badge-green");
        }
    }

    private void performLogout() {
        session.sendAsync("LOGOUT", new JsonObject(),
                res -> {
                    session.clear();
                    onLogout.run();
                },
                err -> {
                    session.clear();
                    onLogout.run();
                });
    }
}
