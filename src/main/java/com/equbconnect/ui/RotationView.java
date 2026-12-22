package com.equbconnect.ui;

import com.equbconnect.model.Member;
import com.equbconnect.model.Payout;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Rotation & Payouts screen.
 * Demonstrates PayoutPolicy polymorphism (RandomPayoutPolicy via SecureRandom
 * vs. SequentialPayoutPolicy) and enforces permanent, non-rerollable payout history.
 */
public class RotationView {

    private final ClientSession session;
    private final Gson gson = new Gson();
    private final VBox root = new VBox(16);

    private final Label errorLabel = new Label();
    private final Label infoLabel = new Label();

    private final Label roundBannerLabel = new Label("Cycle —, Round —");
    private final Label poolBannerLabel = new Label("Expected Pool: —");

    private final ObservableList<Member> eligibleList = FXCollections.observableArrayList();
    private final ObservableList<Payout> historyList = FXCollections.observableArrayList();

    private final Label selectedRecipientTitle = new Label("No draw started for this round yet");
    private final Label selectedRecipientMeta = new Label("The Treasurer can start a draw from the eligible members list.");
    private final ComboBox<String> policyCombo = new ComboBox<>(FXCollections.observableArrayList(
            "RandomPayoutPolicy (SecureRandom)",
            "SequentialPayoutPolicy (Member ID Order)"
    ));

    private Button startDrawBtn;
    private Button confirmBtn;
    private Button newCycleBtn;

    public RotationView(ClientSession session) {
        this.session = session;
        policyCombo.getSelectionModel().selectFirst();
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

        infoLabel.getStyleClass().add("banner-info");
        infoLabel.setVisible(false);
        infoLabel.setManaged(false);
        infoLabel.setMaxWidth(Double.MAX_VALUE);

        // Top summary banner
        HBox banner = new HBox(18);
        banner.getStyleClass().add("highlight-card");
        banner.setAlignment(Pos.CENTER_LEFT);
        roundBannerLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1E3A8A;");
        poolBannerLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");
        HBox bannerSpacer = new HBox();
        HBox.setHgrow(bannerSpacer, Priority.ALWAYS);
        banner.getChildren().addAll(roundBannerLabel, bannerSpacer, poolBannerLabel);

        // Middle two-column area: Eligible Members | Draw Control
        HBox middle = new HBox(16);

        VBox eligibleCard = new VBox(10);
        eligibleCard.getStyleClass().add("card");
        eligibleCard.setPrefWidth(360);
        Label eligibleTitle = new Label("Eligible Members (Current Cycle)");
        eligibleTitle.getStyleClass().add("card-title");
        Label eligibleNote = new Label("Members who have already received a payout this cycle are excluded automatically.");
        eligibleNote.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");
        eligibleNote.setWrapText(true);
        ListView<Member> eligibleView = new ListView<>(eligibleList);
        eligibleView.setPrefHeight(220);
        eligibleCard.getChildren().addAll(eligibleTitle, eligibleNote, eligibleView);

        VBox drawCard = new VBox(14);
        drawCard.getStyleClass().add("card");
        HBox.setHgrow(drawCard, Priority.ALWAYS);
        Label drawTitle = new Label("Payout Draw Console");
        drawTitle.getStyleClass().add("card-title");

        VBox selectedBox = new VBox(6);
        selectedBox.getStyleClass().add("highlight-card");
        selectedRecipientTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");
        selectedRecipientTitle.setWrapText(true);
        selectedRecipientMeta.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #334155;");
        selectedRecipientMeta.setWrapText(true);
        selectedBox.getChildren().addAll(selectedRecipientTitle, selectedRecipientMeta);

        Label policyLabel = new Label("PAYOUT POLICY (POLYMORPHISM DEMO)");
        policyLabel.getStyleClass().add("field-label");
        policyCombo.setMaxWidth(Double.MAX_VALUE);

        HBox drawButtons = new HBox(10);
        drawButtons.setAlignment(Pos.CENTER_LEFT);

        if (session.isTreasurer()) {
            startDrawBtn = new Button("Start Draw");
            startDrawBtn.getStyleClass().add("btn-primary");
            startDrawBtn.setOnAction(e -> startDraw());

            confirmBtn = new Button("Confirm Payout");
            confirmBtn.getStyleClass().add("btn-success");
            confirmBtn.setDisable(true);
            confirmBtn.setOnAction(e -> confirmPayout());

            newCycleBtn = new Button("Start New Cycle");
            newCycleBtn.getStyleClass().add("btn-secondary");
            newCycleBtn.setDisable(true);
            newCycleBtn.setOnAction(e -> startNewCycle());

            drawButtons.getChildren().addAll(startDrawBtn, confirmBtn, newCycleBtn);
        } else if (session.isAdmin()) {
            newCycleBtn = new Button("Start New Cycle");
            newCycleBtn.getStyleClass().add("btn-secondary");
            newCycleBtn.setDisable(true);
            newCycleBtn.setOnAction(e -> startNewCycle());
            drawButtons.getChildren().addAll(new Label("Treasurer runs draws & confirms payouts."), newCycleBtn);
        } else {
            Label viewOnly = new Label("View-only mode: only the Treasurer can run draws and confirm payouts.");
            viewOnly.setStyle("-fx-text-fill: #64748B; -fx-font-size: 12.5px;");
            drawButtons.getChildren().add(viewOnly);
            policyCombo.setDisable(true);
        }

        Label secureNote = new Label("RandomPayoutPolicy uses java.security.SecureRandom. Confirmed draws are saved permanently and can never be rerolled.");
        secureNote.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");
        secureNote.setWrapText(true);

        drawCard.getChildren().addAll(drawTitle, selectedBox, new VBox(5, policyLabel, policyCombo), drawButtons, secureNote);
        middle.getChildren().addAll(eligibleCard, drawCard);

        // Payout history table
        VBox historyCard = new VBox(10);
        historyCard.getStyleClass().add("card");
        VBox.setVgrow(historyCard, Priority.ALWAYS);
        Label historyTitle = new Label("Permanent Payout History");
        historyTitle.getStyleClass().add("card-title");

        TableView<Payout> table = new TableView<>(historyList);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No confirmed payouts recorded yet."));
        table.setPrefHeight(240);

        TableColumn<Payout, String> idCol = new TableColumn<>("Payout ID");
        idCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPayoutId()));

        TableColumn<Payout, String> roundCol = new TableColumn<>("Cycle / Round");
        roundCol.setCellValueFactory(d -> new SimpleStringProperty(
                "Cycle " + d.getValue().getCycleNumber() + ", Round " + d.getValue().getRoundNumber()));

        TableColumn<Payout, String> recCol = new TableColumn<>("Recipient");
        recCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getRecipientMemberId() + " — " + d.getValue().getRecipientMemberName()));

        TableColumn<Payout, String> amtCol = new TableColumn<>("Pool Amount");
        amtCol.setCellValueFactory(d -> new SimpleStringProperty(ClientSession.formatEtb(d.getValue().getAmount())));

        TableColumn<Payout, String> polCol = new TableColumn<>("Policy Used");
        polCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPolicyUsed()));

        TableColumn<Payout, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPayoutDate()));

        table.getColumns().setAll(idCol, roundCol, recCol, amtCol, polCol, dateCol);
        historyCard.getChildren().addAll(historyTitle, table);

        root.getChildren().addAll(errorLabel, infoLabel, banner, middle, historyCard);
    }

    public void refresh() {
        hideMessages();
        session.sendAsync("GET_ROTATION", new JsonObject(),
                res -> populateRotation(res.getData()),
                this::showError);
    }

    private void populateRotation(JsonObject data) {
        JsonObject group = data.getAsJsonObject("group");
        int cycle = group.get("currentCycle").getAsInt();
        int round = group.get("currentRound").getAsInt();
        boolean cycleComplete = group.get("cycleComplete").getAsBoolean();
        double expectedPool = data.get("expectedPool").getAsDouble();
        boolean roundConfirmed = data.get("roundAlreadyConfirmed").getAsBoolean();

        roundBannerLabel.setText(cycleComplete
                ? "Cycle " + cycle + " COMPLETE — Ready for Cycle " + (cycle + 1)
                : "Cycle " + cycle + "  •  Round " + round);
        poolBannerLabel.setText("Expected Pool: " + ClientSession.formatEtb(expectedPool));

        eligibleList.clear();
        for (JsonElement el : data.getAsJsonArray("eligibleMembers")) {
            eligibleList.add(gson.fromJson(el, Member.class));
        }

        historyList.clear();
        for (JsonElement el : data.getAsJsonArray("payoutHistory")) {
            historyList.add(gson.fromJson(el, Payout.class));
        }

        boolean hasPending = data.has("pendingDraw");
        if (hasPending) {
            Payout pending = gson.fromJson(data.get("pendingDraw"), Payout.class);
            selectedRecipientTitle.setText("Selected: " + pending.getRecipientMemberName()
                    + " (" + pending.getRecipientMemberId() + ")");
            selectedRecipientMeta.setText("Amount: " + ClientSession.formatEtb(pending.getAmount())
                    + "  •  Policy: " + pending.getPolicyUsed() + "  •  Awaiting treasurer confirmation.");
        } else if (cycleComplete) {
            selectedRecipientTitle.setText("Every member has received a payout in Cycle " + cycle + "!");
            selectedRecipientMeta.setText("Click 'Start New Cycle' to begin Cycle " + (cycle + 1)
                    + " and reset all members to eligible.");
        } else {
            selectedRecipientTitle.setText("Ready for Round " + round + " draw");
            selectedRecipientMeta.setText(eligibleList.size() + " eligible member(s) remaining in Cycle " + cycle + ".");
        }

        if (startDrawBtn != null) {
            startDrawBtn.setDisable(cycleComplete || roundConfirmed || eligibleList.isEmpty());
        }
        if (confirmBtn != null) {
            confirmBtn.setDisable(!hasPending);
        }
        if (newCycleBtn != null) {
            newCycleBtn.setDisable(!(cycleComplete || eligibleList.isEmpty()) || hasPending);
        }
    }

    private void startDraw() {
        hideMessages();
        String chosen = policyCombo.getValue();
        String policyKey = (chosen != null && chosen.startsWith("Sequential")) ? "SEQUENTIAL" : "RANDOM";

        JsonObject payload = new JsonObject();
        payload.addProperty("policy", policyKey);

        session.sendAsync("START_DRAW", payload,
                res -> {
                    showInfo(res.getMessage());
                    refresh();
                },
                this::showError);
    }

    private void confirmPayout() {
        hideMessages();
        session.sendAsync("CONFIRM_PAYOUT", new JsonObject(),
                res -> {
                    showInfo(res.getMessage());
                    refresh();
                },
                this::showError);
    }

    private void startNewCycle() {
        hideMessages();
        session.sendAsync("START_NEW_CYCLE", new JsonObject(),
                res -> {
                    showInfo(res.getMessage());
                    refresh();
                },
                this::showError);
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
        infoLabel.setVisible(false);
        infoLabel.setManaged(false);
    }

    private void showInfo(String msg) {
        infoLabel.setText(msg);
        infoLabel.setVisible(true);
        infoLabel.setManaged(true);
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void hideMessages() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        infoLabel.setVisible(false);
        infoLabel.setManaged(false);
    }
}
