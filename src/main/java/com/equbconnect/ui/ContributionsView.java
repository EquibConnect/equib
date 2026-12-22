package com.equbconnect.ui;

import com.equbconnect.model.Contribution;
import com.equbconnect.model.PaymentProof;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Contributions & Payment Proof screen.
 * - Members upload JPG/JPEG/PNG/PDF receipts via FileChooser.
 * - Treasurer previews uploaded receipts and manually approves or rejects them.
 */
public class ContributionsView {

    private static final long MAX_CLIENT_BYTES = 5L * 1024L * 1024L;

    private final ClientSession session;
    private final Gson gson = new Gson();
    private final VBox root = new VBox(16);

    private final ObservableList<Contribution> contributionList = FXCollections.observableArrayList();
    private final TableView<Contribution> table = new TableView<>(contributionList);

    private final Label summaryLabel = new Label("Loading round summary...");
    private final Label errorLabel = new Label();
    private final Label infoLabel = new Label();
    private final Label noteDetailLabel = new Label("Select a contribution row to view proof metadata.");

    private int currentRound = 1;
    private Button uploadBtn;
    private Button previewBtn;
    private Button approveBtn;
    private Button rejectBtn;

    public ContributionsView(ClientSession session) {
        this.session = session;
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

        // Summary strip
        HBox strip = new HBox(14);
        strip.getStyleClass().add("highlight-card");
        strip.setAlignment(Pos.CENTER_LEFT);
        summaryLabel.setStyle("-fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: #1E3A8A;");
        strip.getChildren().add(summaryLabel);

        // Action Toolbar
        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);

        previewBtn = new Button("Preview Proof");
        previewBtn.getStyleClass().add("btn-secondary");
        previewBtn.setDisable(true);
        previewBtn.setOnAction(e -> previewSelectedProof());

        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        if (session.isMember()) {
            uploadBtn = new Button("Upload Payment Proof (JPG/PNG/PDF)");
            uploadBtn.getStyleClass().add("btn-primary");
            uploadBtn.setOnAction(e -> uploadProofForCurrentRound());
            actions.getChildren().addAll(previewBtn, spacer, uploadBtn);
        } else if (session.isTreasurer()) {
            approveBtn = new Button("Approve Payment");
            approveBtn.getStyleClass().add("btn-success");
            approveBtn.setDisable(true);
            approveBtn.setOnAction(e -> reviewSelectedProof(true));

            rejectBtn = new Button("Reject Proof");
            rejectBtn.getStyleClass().add("btn-danger");
            rejectBtn.setDisable(true);
            rejectBtn.setOnAction(e -> reviewSelectedProof(false));

            actions.getChildren().addAll(previewBtn, spacer, rejectBtn, approveBtn);
        } else {
            actions.getChildren().addAll(previewBtn, spacer,
                    new Label("Note: Only the Treasurer can approve or reject payment proofs."));
        }

        // Table card
        VBox tableCard = new VBox(10);
        tableCard.getStyleClass().add("card");
        VBox.setVgrow(tableCard, Priority.ALWAYS);
        configureTable();
        VBox.setVgrow(table, Priority.ALWAYS);
        tableCard.getChildren().add(table);

        // Proof Details card
        VBox proofCard = new VBox(6);
        proofCard.getStyleClass().add("card");
        Label cardTitle = new Label("Proof & Verification Details");
        cardTitle.getStyleClass().add("card-title");
        noteDetailLabel.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #334155;");
        noteDetailLabel.setWrapText(true);
        Label disclaimer = new Label("Important: Uploading payment proof does NOT automatically mark a payment as PAID. " +
                "The Treasurer manually verifies the receipt first.");
        disclaimer.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #64748B;");
        proofCard.getChildren().addAll(cardTitle, noteDetailLabel, disclaimer);

        root.getChildren().addAll(errorLabel, infoLabel, strip, actions, tableCard, proofCard);
    }

    private void configureTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No contributions found for this round."));
        table.setPrefHeight(360);

        TableColumn<Contribution, String> memberCol = new TableColumn<>("Member");
        memberCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getMemberId() + " — " + d.getValue().getMemberName()));
        memberCol.setPrefWidth(190);

        TableColumn<Contribution, String> roundCol = new TableColumn<>("Round");
        roundCol.setCellValueFactory(d -> new SimpleStringProperty(
                "C" + d.getValue().getCycleNumber() + " R" + d.getValue().getRoundNumber()));
        roundCol.setPrefWidth(75);

        TableColumn<Contribution, String> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(d -> new SimpleStringProperty(
                ClientSession.formatEtb(d.getValue().getExpectedAmount())));
        amountCol.setPrefWidth(120);

        TableColumn<Contribution, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatus()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            private final Label badge = new Label();

            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                    return;
                }
                badge.setText(status);
                String style = switch (status) {
                    case Contribution.STATUS_PAID -> "badge-green";
                    case Contribution.STATUS_PENDING -> "badge-amber";
                    case Contribution.STATUS_REJECTED -> "badge-red";
                    default -> "badge-slate";
                };
                badge.getStyleClass().setAll("badge", style);
                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        });
        statusCol.setPrefWidth(150);

        TableColumn<Contribution, String> proofCol = new TableColumn<>("Payment Proof");
        proofCol.setCellValueFactory(d -> {
            PaymentProof p = d.getValue().getPaymentProof();
            return new SimpleStringProperty(p == null ? "Not uploaded" : p.getFileName());
        });
        proofCol.setPrefWidth(175);

        TableColumn<Contribution, String> noteCol = new TableColumn<>("Treasurer Note");
        noteCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getReviewerNote()));
        noteCol.setPrefWidth(210);

        table.getColumns().setAll(memberCol, roundCol, amountCol, statusCol, proofCol, noteCol);

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) -> updateSelectionState(selected));
    }

    private void updateSelectionState(Contribution selected) {
        boolean hasProof = selected != null && selected.getPaymentProof() != null;
        boolean hasFileOnServer = hasProof
                && selected.getPaymentProof().getServerFilePath() != null
                && !selected.getPaymentProof().getServerFilePath().isEmpty();
        previewBtn.setDisable(!hasFileOnServer);

        if (approveBtn != null && rejectBtn != null) {
            boolean canReview = hasProof && !Contribution.STATUS_PAID.equals(selected.getStatus());
            approveBtn.setDisable(!canReview);
            rejectBtn.setDisable(!canReview);
        }

        if (selected == null) {
            noteDetailLabel.setText("Select a contribution row to view proof metadata.");
        } else if (!hasProof) {
            noteDetailLabel.setText(selected.getMemberName() + " has not uploaded payment proof for Round "
                    + selected.getRoundNumber() + " yet.");
        } else {
            PaymentProof p = selected.getPaymentProof();
            noteDetailLabel.setText(String.format(
                    "Proof ID: %s  |  File: %s (%d KB)  |  Submitted: %s  |  Verification: %s  |  Decision: %s",
                    p.getProofId(), p.getFileName(), Math.max(1, p.getFileSizeBytes() / 1024),
                    p.getSubmissionDate(), p.getVerificationStatus(), p.getTreasurerDecision()));
        }
    }

    public void refresh() {
        hideMessages();
        session.sendAsync("GET_CONTRIBUTIONS", new JsonObject(),
                res -> {
                    JsonObject data = res.getData();
                    JsonObject group = data.getAsJsonObject("group");
                    int cycle = group.get("currentCycle").getAsInt();
                    currentRound = group.get("currentRound").getAsInt();
                    double expectedPool = data.get("expectedPool").getAsDouble();
                    double collected = data.get("collectedAmount").getAsDouble();
                    double outstanding = data.get("outstandingAmount").getAsDouble();

                    summaryLabel.setText(String.format(
                            "Cycle %d, Round %d   •   Expected Pool: %s   •   Collected: %s   •   Outstanding: %s",
                            cycle, currentRound,
                            ClientSession.formatEtb(expectedPool),
                            ClientSession.formatEtb(collected),
                            ClientSession.formatEtb(outstanding)));

                    contributionList.clear();
                    for (JsonElement el : data.getAsJsonArray("contributions")) {
                        contributionList.add(gson.fromJson(el, Contribution.class));
                    }
                    if (!contributionList.isEmpty()) {
                        table.getSelectionModel().selectFirst();
                    }
                },
                this::showError);
    }

    private void uploadProofForCurrentRound() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Payment Proof (JPG, JPEG, PNG, or PDF)");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Payment Proof Files", "*.jpg", "*.jpeg", "*.png", "*.pdf"));

        File chosen = chooser.showOpenDialog(root.getScene().getWindow());
        if (chosen == null) {
            return;
        }
        if (chosen.length() > MAX_CLIENT_BYTES) {
            showError("Selected file exceeds the 5 MB limit. Please choose a smaller image or PDF.");
            return;
        }

        try {
            byte[] bytes = Files.readAllBytes(chosen.toPath());
            String base64 = Base64.getEncoder().encodeToString(bytes);

            JsonObject payload = new JsonObject();
            payload.addProperty("roundNumber", currentRound);
            payload.addProperty("fileName", chosen.getName());
            payload.addProperty("fileDataBase64", base64);

            uploadBtn.setDisable(true);
            showInfo("Uploading payment proof to server...");
            session.sendAsync("SUBMIT_PROOF", payload,
                    res -> {
                        uploadBtn.setDisable(false);
                        showInfo(res.getMessage());
                        refresh();
                    },
                    err -> {
                        uploadBtn.setDisable(false);
                        showError(err);
                    });
        } catch (IOException ex) {
            showError("Could not read selected file: " + ex.getMessage());
        }
    }

    private void previewSelectedProof() {
        Contribution selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || selected.getPaymentProof() == null) {
            return;
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("contributionId", selected.getContributionId());
        session.sendAsync("GET_PROOF_FILE", payload,
                res -> {
                    JsonObject data = res.getData();
                    String fileName = data.get("fileName").getAsString();
                    String ext = data.get("extension").getAsString();
                    byte[] bytes = Base64.getDecoder().decode(data.get("fileDataBase64").getAsString());

                    if ("pdf".equalsIgnoreCase(ext)) {
                        savePdfDialog(fileName, bytes);
                    } else {
                        showImagePreviewDialog(fileName, selected.getMemberName(), bytes);
                    }
                },
                this::showError);
    }

    private void showImagePreviewDialog(String fileName, String memberName, byte[] imageBytes) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle("Payment Proof — " + fileName);

        Image image = new Image(new ByteArrayInputStream(imageBytes));
        ImageView imageView = new ImageView(image);
        imageView.setPreserveRatio(true);
        imageView.setFitWidth(620);
        imageView.setFitHeight(460);

        Label header = new Label("Submitted by " + memberName + "  (" + fileName + ")");
        header.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        Button closeBtn = new Button("Close");
        closeBtn.getStyleClass().add("btn-secondary");
        closeBtn.setOnAction(e -> dialog.close());

        VBox box = new VBox(12, header, imageView, closeBtn);
        box.setPadding(new Insets(18));
        box.setAlignment(Pos.CENTER);
        dialog.setScene(new Scene(box));
        dialog.showAndWait();
    }

    private void savePdfDialog(String fileName, byte[] pdfBytes) {
        FileChooser saver = new FileChooser();
        saver.setTitle("Save PDF Proof to View");
        saver.setInitialFileName(fileName);
        saver.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf"));
        File target = saver.showSaveDialog(root.getScene().getWindow());
        if (target == null) {
            return;
        }
        try {
            Files.write(target.toPath(), pdfBytes);
            showInfo("Saved PDF proof to " + target.getAbsolutePath() + ". Open it with your PDF viewer to inspect.");
        } catch (IOException ex) {
            showError("Failed to save PDF: " + ex.getMessage());
        }
    }

    private void reviewSelectedProof(boolean approve) {
        Contribution selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        TextInputDialog dialog = new TextInputDialog(approve
                ? "Verified bank transfer receipt."
                : "Unclear receipt. Please upload a clearer image.");
        dialog.setTitle(approve ? "Approve Payment Proof" : "Reject Payment Proof");
        dialog.setHeaderText((approve ? "Approve" : "Reject") + " contribution for " + selected.getMemberName() + "?");
        dialog.setContentText("Treasurer note:");

        dialog.showAndWait().ifPresent(note -> {
            JsonObject payload = new JsonObject();
            payload.addProperty("contributionId", selected.getContributionId());
            payload.addProperty("approve", approve);
            payload.addProperty("note", note);

            session.sendAsync("REVIEW_PROOF", payload,
                    res -> {
                        showInfo(res.getMessage());
                        refresh();
                    },
                    this::showError);
        });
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
