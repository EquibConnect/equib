package com.equbconnect.ui;

import com.equbconnect.model.AuditEntry;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Audit Log & Security screen displaying:
 * - Server connection status
 * - Integrity verification banner (INTEGRITY VERIFIED / INTEGRITY WARNING)
 * - Last verification timestamp and any detected tamper issues
 * - Hash-chained AuditEntry table
 */
public class AuditSecurityView {

    private final ClientSession session;
    private final Consumer<String> onIntegrityStatus;
    private final Gson gson = new Gson();
    private final VBox root = new VBox(16);

    private final HBox statusBanner = new HBox(16);
    private final Label statusTitle = new Label("Checking integrity...");
    private final Label statusMeta = new Label("");
    private final Label errorLabel = new Label();

    private final VBox issuesCard = new VBox(8);
    private final ObservableList<String> issueItems = FXCollections.observableArrayList();
    private final ObservableList<AuditEntry> auditEntries = FXCollections.observableArrayList();

    public AuditSecurityView(ClientSession session, Consumer<String> onIntegrityStatus) {
        this.session = session;
        this.onIntegrityStatus = onIntegrityStatus;
        buildLayout();
    }

    public Parent getRoot() {
        return root;
    }

    private void buildLayout() {
        errorLabel.getStyleClass().add("error-box");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        errorLabel.setMaxWidth(Double.MAX_VALUE);

        // Status banner
        statusBanner.getStyleClass().add("banner-verified");
        statusBanner.setAlignment(Pos.CENTER_LEFT);
        VBox bannerTexts = new VBox(4);
        statusTitle.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #166534;");
        statusMeta.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #1E293B;");
        bannerTexts.getChildren().addAll(statusTitle, statusMeta);

        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button verifyBtn = new Button("Re-verify Integrity Now");
        verifyBtn.getStyleClass().add("btn-primary");
        verifyBtn.setOnAction(e -> refresh(true));

        statusBanner.getChildren().addAll(bannerTexts, spacer, verifyBtn);

        // Warning list card (hidden when clean)
        issuesCard.getStyleClass().add("card");
        Label issuesTitle = new Label("Detected Integrity Warnings");
        issuesTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #991B1B;");
        ListView<String> issuesList = new ListView<>(issueItems);
        issuesList.setPrefHeight(110);
        issuesCard.getChildren().addAll(issuesTitle, issuesList);
        issuesCard.setVisible(false);
        issuesCard.setManaged(false);

        // Audit log TableView
        VBox auditCard = new VBox(10);
        auditCard.getStyleClass().add("card");
        VBox.setVgrow(auditCard, Priority.ALWAYS);
        Label auditTitle = new Label("Hash-Chained Audit Log (Newest First)");
        auditTitle.getStyleClass().add("card-title");

        TableView<AuditEntry> table = new TableView<>(auditEntries);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No audit entries available."));
        table.setPrefHeight(360);

        TableColumn<AuditEntry, String> timeCol = new TableColumn<>("Timestamp");
        timeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTimestamp()));
        timeCol.setPrefWidth(145);

        TableColumn<AuditEntry, String> userCol = new TableColumn<>("Username");
        userCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUsername()));
        userCol.setPrefWidth(95);

        TableColumn<AuditEntry, String> actionCol = new TableColumn<>("Action");
        actionCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAction()));
        actionCol.setPrefWidth(155);

        TableColumn<AuditEntry, String> recCol = new TableColumn<>("Record ID");
        recCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getRelatedRecordId()));
        recCol.setPrefWidth(110);

        TableColumn<AuditEntry, String> detailsCol = new TableColumn<>("Details");
        detailsCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDetails()));
        detailsCol.setPrefWidth(250);

        TableColumn<AuditEntry, String> hashCol = new TableColumn<>("Current Hash (SHA-256)");
        hashCol.setCellValueFactory(d -> new SimpleStringProperty(shortenHash(d.getValue().getCurrentHash())));
        hashCol.setPrefWidth(140);

        table.getColumns().setAll(timeCol, userCol, actionCol, recCol, detailsCol, hashCol);
        VBox.setVgrow(table, Priority.ALWAYS);
        auditCard.getChildren().addAll(auditTitle, table);

        // Academic disclaimer box
        Label disclaimer = new Label(
                "Academic Note: SHA-256 file checksums and the audit hash chain provide demonstration-level tamper detection. " +
                "They detect edits to protected JSON files or audit entries, but cannot stop someone with full server access " +
                "from rewriting both the data files and integrity.json together.");
        disclaimer.getStyleClass().add("banner-info");
        disclaimer.setWrapText(true);
        disclaimer.setMaxWidth(Double.MAX_VALUE);

        root.getChildren().addAll(errorLabel, statusBanner, issuesCard, auditCard, disclaimer);
    }

    public void refresh(boolean forceReverify) {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        String action = forceReverify ? "REVERIFY_INTEGRITY" : "GET_AUDIT_REPORT";

        session.sendAsync(action, new JsonObject(),
                res -> populateReport(res.getData()),
                err -> {
                    errorLabel.setText(err);
                    errorLabel.setVisible(true);
                    errorLabel.setManaged(true);
                });
    }

    private void populateReport(JsonObject data) {
        boolean verified = data.get("verified").getAsBoolean();
        String label = data.get("statusLabel").getAsString();
        String checkedAt = data.get("checkedAt").getAsString();
        int port = data.get("serverPort").getAsInt();

        statusTitle.setText(label);
        statusMeta.setText(String.format(
                "Server: %s:%d (Plain TCP)   •   Last Checked: %s",
                session.getClient().getHost(), port, checkedAt));

        if (verified) {
            statusBanner.getStyleClass().setAll("banner-verified");
            statusTitle.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #166534;");
        } else {
            statusBanner.getStyleClass().setAll("banner-warning");
            statusTitle.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #991B1B;");
        }

        if (onIntegrityStatus != null) {
            onIntegrityStatus.accept(label);
        }

        issueItems.clear();
        if (data.has("issues")) {
            for (JsonElement el : data.getAsJsonArray("issues")) {
                issueItems.add(el.getAsString());
            }
        }
        boolean hasIssues = !issueItems.isEmpty();
        issuesCard.setVisible(hasIssues);
        issuesCard.setManaged(hasIssues);

        auditEntries.clear();
        if (data.has("auditEntries")) {
            for (JsonElement el : data.getAsJsonArray("auditEntries")) {
                auditEntries.add(gson.fromJson(el, AuditEntry.class));
            }
        }
    }

    private String shortenHash(String hash) {
        if (hash == null || hash.length() <= 14) {
            return hash == null ? "" : hash;
        }
        return hash.substring(0, 12) + "...";
    }
}
