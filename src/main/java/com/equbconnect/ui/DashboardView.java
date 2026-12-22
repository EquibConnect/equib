package com.equbconnect.ui;

import com.equbconnect.model.AuditEntry;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Main Dashboard view displaying KPI summary cards, pool progress bar,
 * personal status banner (for members), and recent server activities.
 */
public class DashboardView {

    private final ClientSession session;
    private final Consumer<String> onIntegrityStatus;
    private final Gson gson = new Gson();
    private final VBox root = new VBox(18);

    private final Label groupTitleLabel = new Label("Loading Equb group...");
    private final Label groupMetaLabel = new Label("");
    private final Label errorLabel = new Label();

    private final Label totalMembersValue = new Label("—");
    private final Label activeMembersValue = new Label("—");
    private final Label contributionValue = new Label("—");
    private final Label expectedPoolValue = new Label("—");
    private final Label collectedValue = new Label("—");
    private final Label outstandingValue = new Label("—");
    private final Label currentRoundValue = new Label("—");
    private final Label nextRecipientValue = new Label("—");

    private final ProgressBar poolProgressBar = new ProgressBar(0);
    private final Label poolProgressLabel = new Label("0% collected");

    private final VBox memberStatusBanner = new VBox(4);
    private final Label memberStatusTitle = new Label();
    private final Label memberStatusDetail = new Label();

    private final ObservableList<String> activityItems = FXCollections.observableArrayList();

    public DashboardView(ClientSession session, Consumer<String> onIntegrityStatus) {
        this.session = session;
        this.onIntegrityStatus = onIntegrityStatus;
        buildLayout();
    }

    public Parent getRoot() {
        return root;
    }

    private void buildLayout() {
        // Error box (hidden unless needed)
        errorLabel.getStyleClass().add("error-box");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        errorLabel.setMaxWidth(Double.MAX_VALUE);

        // Group header strip
        HBox groupCard = new HBox(16);
        groupCard.getStyleClass().add("highlight-card");
        groupCard.setAlignment(Pos.CENTER_LEFT);
        VBox groupTexts = new VBox(3);
        groupTitleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1E3A8A;");
        groupMetaLabel.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #334155;");
        groupTexts.getChildren().addAll(groupTitleLabel, groupMetaLabel);
        groupCard.getChildren().add(groupTexts);

        // Personal Member Status Banner (visible only for MEMBER role)
        memberStatusBanner.getStyleClass().add("banner-info");
        memberStatusTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 13.5px; -fx-text-fill: #0F172A;");
        memberStatusDetail.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #334155;");
        memberStatusDetail.setWrapText(true);
        memberStatusBanner.getChildren().addAll(memberStatusTitle, memberStatusDetail);
        memberStatusBanner.setVisible(false);
        memberStatusBanner.setManaged(false);

        // 4x2 KPI Grid
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(14);
        for (int i = 0; i < 4; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(25);
            grid.getColumnConstraints().add(col);
        }

        grid.add(createKpiCard("TOTAL MEMBERS", totalMembersValue, "Registered in group"), 0, 0);
        grid.add(createKpiCard("ACTIVE MEMBERS", activeMembersValue, "Included in pool calculation"), 1, 0);
        grid.add(createKpiCard("CONTRIBUTION", contributionValue, "Required per member / round"), 2, 0);
        grid.add(createKpiCard("EXPECTED POOL", expectedPoolValue, "Contribution × Active members"), 3, 0);

        grid.add(createKpiCard("COLLECTED (PAID)", collectedValue, "Approved by treasurer"), 0, 1);
        grid.add(createKpiCard("OUTSTANDING", outstandingValue, "Remaining for this round"), 1, 1);
        grid.add(createKpiCard("CURRENT ROUND", currentRoundValue, "Active rotation step"), 2, 1);
        grid.add(createKpiCard("PAYOUT STATUS", nextRecipientValue, "Current / latest recipient"), 3, 1);

        // Bottom row: Pool Progress + Recent Activities
        HBox bottomRow = new HBox(16);
        VBox progressCard = new VBox(12);
        progressCard.getStyleClass().add("card");
        progressCard.setPrefWidth(360);
        Label progressTitle = new Label("Round Collection Progress");
        progressTitle.getStyleClass().add("card-title");
        poolProgressBar.setMaxWidth(Double.MAX_VALUE);
        poolProgressLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #2563EB;");
        Label formulaNote = new Label("Formula: Expected Pool = Contribution Amount × Active Members.\n" +
                "Only contributions manually approved by the Treasurer count as Collected.");
        formulaNote.setStyle("-fx-font-size: 12px; -fx-text-fill: #64748B;");
        formulaNote.setWrapText(true);
        progressCard.getChildren().addAll(progressTitle, poolProgressBar, poolProgressLabel, formulaNote);

        VBox activityCard = new VBox(10);
        activityCard.getStyleClass().add("card");
        HBox.setHgrow(activityCard, Priority.ALWAYS);
        Label activityTitle = new Label("Recent Activities (Audit Log)");
        activityTitle.getStyleClass().add("card-title");
        ListView<String> activityList = new ListView<>(activityItems);
        activityList.setPrefHeight(220);
        activityCard.getChildren().addAll(activityTitle, activityList);

        bottomRow.getChildren().addAll(progressCard, activityCard);

        root.getChildren().addAll(errorLabel, groupCard, memberStatusBanner, grid, bottomRow);
    }

    private VBox createKpiCard(String label, Label valueLabel, String subtitle) {
        VBox card = new VBox(6);
        card.getStyleClass().add("kpi-card");
        Label titleLbl = new Label(label);
        titleLbl.getStyleClass().add("kpi-label");
        valueLabel.getStyleClass().add("kpi-value");
        valueLabel.setWrapText(true);
        valueLabel.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");
        Label subLbl = new Label(subtitle);
        subLbl.getStyleClass().add("kpi-sub");
        card.getChildren().addAll(titleLbl, valueLabel, subLbl);
        return card;
    }

    public void refresh() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        session.sendAsync("GET_DASHBOARD", new JsonObject(),
                res -> populateDashboard(res.getData()),
                err -> {
                    errorLabel.setText(err);
                    errorLabel.setVisible(true);
                    errorLabel.setManaged(true);
                });
    }

    private void populateDashboard(JsonObject data) {
        JsonObject group = data.getAsJsonObject("group");
        String groupName = group.get("groupName").getAsString();
        int cycle = group.get("currentCycle").getAsInt();
        int round = group.get("currentRound").getAsInt();
        String frequency = group.get("frequency").getAsString();
        boolean cycleComplete = group.get("cycleComplete").getAsBoolean();

        groupTitleLabel.setText(groupName);
        groupMetaLabel.setText(String.format("Cycle %d  •  Round %d (%s)  •  %d eligible member(s) left in this cycle",
                cycle, round, frequency, data.get("eligibleCount").getAsInt())
                + (cycleComplete ? "  •  CYCLE COMPLETE" : ""));

        int totalMembers = data.get("totalMembers").getAsInt();
        int activeMembers = data.get("activeMembers").getAsInt();
        double contrib = data.get("contributionAmount").getAsDouble();
        double expectedPool = data.get("expectedPool").getAsDouble();
        double collected = data.get("collectedAmount").getAsDouble();
        double outstanding = data.get("outstandingAmount").getAsDouble();

        totalMembersValue.setText(String.valueOf(totalMembers));
        activeMembersValue.setText(String.valueOf(activeMembers));
        contributionValue.setText(ClientSession.formatEtb(contrib));
        expectedPoolValue.setText(ClientSession.formatEtb(expectedPool));
        collectedValue.setText(ClientSession.formatEtb(collected));
        outstandingValue.setText(ClientSession.formatEtb(outstanding));
        currentRoundValue.setText("C" + cycle + " / R" + round);
        nextRecipientValue.setText(data.get("nextRecipientLabel").getAsString());
        nextRecipientValue.setStyle("-fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");

        double progress = expectedPool <= 0 ? 0 : Math.min(1.0, collected / expectedPool);
        poolProgressBar.setProgress(progress);
        poolProgressLabel.setText(String.format("%.0f%% collected  (%s of %s)",
                progress * 100, ClientSession.formatEtb(collected), ClientSession.formatEtb(expectedPool)));

        if (data.has("integrityStatus") && onIntegrityStatus != null) {
            onIntegrityStatus.accept(data.get("integrityStatus").getAsString());
        }

        // Personal member status card
        if (session.isMember() && data.has("currentMember")) {
            JsonObject m = data.getAsJsonObject("currentMember");
            boolean paidOut = m.get("hasReceivedPayoutInCycle").getAsBoolean();
            String payoutText = paidOut
                    ? "You have ALREADY received the payout during Cycle " + cycle + "."
                    : "You are still ELIGIBLE to receive the payout during Cycle " + cycle + ".";
            String contribText = "Current round contribution status: UNPAID.";
            if (data.has("myCurrentContribution")) {
                JsonObject c = data.getAsJsonObject("myCurrentContribution");
                contribText = "Current round (" + round + ") status: " + c.get("status").getAsString()
                        + " (" + ClientSession.formatEtb(c.get("expectedAmount").getAsDouble()) + ").";
            }
            memberStatusTitle.setText("My Equb Status — " + m.get("id").getAsString());
            memberStatusDetail.setText(contribText + "  •  " + payoutText);
            memberStatusBanner.setVisible(true);
            memberStatusBanner.setManaged(true);
        } else {
            memberStatusBanner.setVisible(false);
            memberStatusBanner.setManaged(false);
        }

        // Recent audit log list
        activityItems.clear();
        if (data.has("recentActivities")) {
            for (JsonElement el : data.getAsJsonArray("recentActivities")) {
                AuditEntry entry = gson.fromJson(el, AuditEntry.class);
                activityItems.add("[" + entry.getTimestamp() + "]  " + entry.getAction()
                        + "  —  " + entry.getDetails() + " (by " + entry.getUsername() + ")");
            }
        }
    }
}
