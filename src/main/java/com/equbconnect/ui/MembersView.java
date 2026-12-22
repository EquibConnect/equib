package com.equbconnect.ui;

import com.equbconnect.model.EqubGroup;
import com.equbconnect.model.Member;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Members Management screen (also serves as "My Profile" for members).
 * Uses ObservableList + FilteredList for instant search over the TableView.
 */
public class MembersView {

    private final ClientSession session;
    private final Gson gson = new Gson();
    private final VBox root = new VBox(16);

    private final ObservableList<Member> allMembers = FXCollections.observableArrayList();
    private final FilteredList<Member> filteredMembers = new FilteredList<>(allMembers, m -> true);
    private final TableView<Member> table = new TableView<>(filteredMembers);

    private final Label errorLabel = new Label();
    private final Label infoLabel = new Label();
    private final Label detailLabel = new Label("Select a member to inspect details.");
    private final TextField searchField = new TextField();

    private EqubGroup currentGroup;
    private Button toggleActiveBtn;

    public MembersView(ClientSession session) {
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

        // Toolbar
        HBox toolbar = new HBox(10);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        searchField.setPromptText("Search by ID, name, username, or email...");
        searchField.setPrefWidth(300);
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilter(newVal));

        HBox spacer = new HBox();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        toolbar.getChildren().addAll(searchField, spacer);

        if (session.isAdmin()) {
            Button editGroupBtn = new Button("Configure Equb Group");
            editGroupBtn.getStyleClass().add("btn-secondary");
            editGroupBtn.setOnAction(e -> showEditGroupDialog());

            toggleActiveBtn = new Button("Toggle Active");
            toggleActiveBtn.getStyleClass().add("btn-secondary");
            toggleActiveBtn.setDisable(true);
            toggleActiveBtn.setOnAction(e -> toggleSelectedMemberActive());

            Button addMemberBtn = new Button("+ Add Member");
            addMemberBtn.getStyleClass().add("btn-primary");
            addMemberBtn.setOnAction(e -> showAddMemberDialog());

            toolbar.getChildren().addAll(editGroupBtn, toggleActiveBtn, addMemberBtn);
        }

        // Table inside card
        VBox tableCard = new VBox(10);
        tableCard.getStyleClass().add("card");
        VBox.setVgrow(tableCard, Priority.ALWAYS);

        configureTable();
        VBox.setVgrow(table, Priority.ALWAYS);
        tableCard.getChildren().add(table);

        // Selected Member Details card
        VBox detailCard = new VBox(6);
        detailCard.getStyleClass().add("card");
        Label detailTitle = new Label("Member Details");
        detailTitle.getStyleClass().add("card-title");
        detailLabel.setStyle("-fx-text-fill: #334155; -fx-font-size: 13px;");
        detailLabel.setWrapText(true);
        detailCard.getChildren().addAll(detailTitle, detailLabel);

        root.getChildren().addAll(errorLabel, infoLabel, toolbar, tableCard, detailCard);
    }

    private void configureTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No members found."));
        table.setPrefHeight(360);

        TableColumn<Member, String> idCol = new TableColumn<>("Member ID");
        idCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getId()));
        idCol.setPrefWidth(100);

        TableColumn<Member, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFullName()));
        nameCol.setPrefWidth(175);

        TableColumn<Member, String> userCol = new TableColumn<>("Username");
        userCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUsername()));
        userCol.setPrefWidth(100);

        TableColumn<Member, String> phoneCol = new TableColumn<>("Phone");
        phoneCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPhoneNumber()));
        phoneCol.setPrefWidth(135);

        TableColumn<Member, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getEmail()));
        emailCol.setPrefWidth(175);

        TableColumn<Member, String> payoutCol = new TableColumn<>("Cycle Payout");
        payoutCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().isHasReceivedPayoutInCycle() ? "RECEIVED" : "ELIGIBLE"));
        payoutCol.setCellFactory(col -> createBadgeCell(true));
        payoutCol.setPrefWidth(115);

        TableColumn<Member, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().isActive() ? "ACTIVE" : "INACTIVE"));
        statusCol.setCellFactory(col -> createBadgeCell(false));
        statusCol.setPrefWidth(100);

        table.getColumns().setAll(idCol, nameCol, userCol, phoneCol, emailCol, payoutCol, statusCol);

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) -> {
            if (selected == null) {
                detailLabel.setText("Select a member to inspect details.");
                if (toggleActiveBtn != null) {
                    toggleActiveBtn.setDisable(true);
                }
            } else {
                detailLabel.setText(String.format(
                        "ID: %s   |   Name: %s   |   Username: %s   |   Phone: %s   |   Email: %s   |   Joined: %s   |   Payout in Current Cycle: %s",
                        selected.getId(), selected.getFullName(), selected.getUsername(),
                        selected.getPhoneNumber(), selected.getEmail(), selected.getJoinedDate(),
                        selected.isHasReceivedPayoutInCycle() ? "Already Received" : "Eligible"));
                if (toggleActiveBtn != null) {
                    toggleActiveBtn.setDisable(false);
                    toggleActiveBtn.setText(selected.isActive() ? "Deactivate" : "Activate");
                }
            }
        });
    }

    private TableCell<Member, String> createBadgeCell(boolean isPayoutCol) {
        return new TableCell<>() {
            private final Label badge = new Label();

            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setGraphic(null);
                    return;
                }
                badge.setText(value);
                String style;
                if (isPayoutCol) {
                    style = "RECEIVED".equals(value) ? "badge-blue" : "badge-amber";
                } else {
                    style = "ACTIVE".equals(value) ? "badge-green" : "badge-red";
                }
                badge.getStyleClass().setAll("badge", style);
                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        };
    }

    private void applyFilter(String query) {
        String lower = query == null ? "" : query.trim().toLowerCase();
        filteredMembers.setPredicate(member -> {
            if (lower.isEmpty()) {
                return true;
            }
            return member.getId().toLowerCase().contains(lower)
                    || member.getFullName().toLowerCase().contains(lower)
                    || member.getUsername().toLowerCase().contains(lower)
                    || member.getEmail().toLowerCase().contains(lower);
        });
    }

    public void refresh() {
        hideMessages();
        session.sendAsync("GET_MEMBERS", new JsonObject(),
                res -> {
                    JsonObject data = res.getData();
                    if (data.has("group")) {
                        currentGroup = gson.fromJson(data.get("group"), EqubGroup.class);
                    }
                    allMembers.clear();
                    for (JsonElement el : data.getAsJsonArray("members")) {
                        allMembers.add(gson.fromJson(el, Member.class));
                    }
                    if (!allMembers.isEmpty()) {
                        table.getSelectionModel().selectFirst();
                    }
                },
                this::showError);
    }

    private void showAddMemberDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Register New Equb Member");
        dialog.setHeaderText("Add a new participant (password will be PBKDF2-hashed on the server).");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField idField = new TextField();
        idField.setPromptText("e.g., EQB-011");
        TextField nameField = new TextField();
        nameField.setPromptText("e.g., Kidus Alemayehu");
        TextField phoneField = new TextField();
        phoneField.setPromptText("+251-911-200011");
        TextField emailField = new TextField();
        emailField.setPromptText("kidus@aau.edu.et");
        TextField userField = new TextField();
        userField.setPromptText("e.g., member11");
        PasswordField passField = new PasswordField();
        passField.setPromptText("Minimum 6 characters");

        grid.addRow(0, new Label("Member ID:"), idField);
        grid.addRow(1, new Label("Full Name:"), nameField);
        grid.addRow(2, new Label("Phone:"), phoneField);
        grid.addRow(3, new Label("Email:"), emailField);
        grid.addRow(4, new Label("Username:"), userField);
        grid.addRow(5, new Label("Initial Password:"), passField);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(button -> {
            if (button == ButtonType.OK) {
                JsonObject payload = new JsonObject();
                payload.addProperty("memberId", idField.getText().trim());
                payload.addProperty("fullName", nameField.getText().trim());
                payload.addProperty("phoneNumber", phoneField.getText().trim());
                payload.addProperty("email", emailField.getText().trim());
                payload.addProperty("username", userField.getText().trim());
                payload.addProperty("password", passField.getText());

                session.sendAsync("ADD_MEMBER", payload,
                        res -> {
                            showInfo(res.getMessage());
                            refresh();
                        },
                        this::showError);
            }
        });
    }

    private void showEditGroupDialog() {
        if (currentGroup == null) {
            showError("Group details are not loaded yet.");
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Configure Equb Group");
        dialog.setHeaderText("Update Equb group name, contribution amount (ETB), and frequency.");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField nameField = new TextField(currentGroup.getGroupName());
        TextField amountField = new TextField(String.valueOf(currentGroup.getContributionAmount()));
        ComboBox<String> freqBox = new ComboBox<>(FXCollections.observableArrayList(
                "Weekly", "Bi-Weekly", "Monthly"));
        freqBox.setValue(currentGroup.getFrequency());

        grid.addRow(0, new Label("Group Name:"), nameField);
        grid.addRow(1, new Label("Contribution (ETB):"), amountField);
        grid.addRow(2, new Label("Frequency:"), freqBox);
        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(button -> {
            if (button == ButtonType.OK) {
                try {
                    double amount = Double.parseDouble(amountField.getText().trim());
                    JsonObject payload = new JsonObject();
                    payload.addProperty("groupName", nameField.getText().trim());
                    payload.addProperty("contributionAmount", amount);
                    payload.addProperty("frequency", freqBox.getValue());

                    session.sendAsync("UPDATE_GROUP", payload,
                            res -> {
                                showInfo(res.getMessage());
                                refresh();
                            },
                            this::showError);
                } catch (NumberFormatException ex) {
                    showAlert("Invalid Amount", "Please enter a valid number for the contribution amount.");
                }
            }
        });
    }

    private void toggleSelectedMemberActive() {
        Member selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("memberId", selected.getId());
        payload.addProperty("active", !selected.isActive());

        session.sendAsync("SET_MEMBER_ACTIVE", payload,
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

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
