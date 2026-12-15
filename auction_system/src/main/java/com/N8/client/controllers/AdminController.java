package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.result.UserInfo;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Locale;

public class AdminController extends Screen {
    @FXML private Button all, online, auctions;
    @FXML private TextField search;
    @FXML private TableView<UserInfo> users;
    @FXML private TableColumn<UserInfo, String> username, role, email, status;
    @FXML private TableColumn<UserInfo, UserInfo> action;
    @FXML private VBox accounts, rooms;
    private List<UserInfo> entries = List.of();
    private boolean onlineOnly;

    @Override void enter(Object selection) {
        if (!ClientSessionContext.isAdmin()) {
            show("home");
            return;
        }
        allUsers();
    }

    @FXML private void initialize() {
        select(all);
        users.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        username.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().getUserName()));
        role.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().getRole()));
        email.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().getEmail()));
        email.setCellFactory(column -> wrappingCell());
        username.setCellFactory(column -> wrappingCell());
        status.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().isActive() ? "Hoạt động" : "Đã khóa"));
        action.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(row.getValue()));
        action.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(UserInfo user, boolean empty) {
                super.updateItem(user, empty);
                setGraphic(null);
                if (empty || user == null) return;
                Button button = Ui.button(user.isActive() ? "Khóa tài khoản" : "Mở khóa", "danger", () -> ban(user));
                button.setMinWidth(Region.USE_PREF_SIZE);
                button.setDisable(!user.isActive() || "ADMIN".equalsIgnoreCase(user.getRole()));
                setGraphic(button);
            }
        });
        search.textProperty().addListener((observable, old, value) -> filter());
    }

    private TableCell<UserInfo, String> wrappingCell() {
        return new TableCell<>() {
            private final Label value = wrappingLabel();

            private Label wrappingLabel() {
                Label label = new Label();
                label.setWrapText(true);
                label.prefWidthProperty().bind(widthProperty().subtract(20));
                label.setMinHeight(Region.USE_PREF_SIZE);
                return label;
            }

            @Override protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                value.setText(text);
                setGraphic(empty ? null : value);
            }
        };
    }

    @FXML private void allUsers() { loadUsers(false); }
    @FXML private void onlineUsers() { loadUsers(true); }

    private void select(Button current) {
        for (Button button : List.of(all, online, auctions)) {
            button.getStyleClass().setAll(button == current ? "primary" : "secondary");
        }
        Ui.visible(search.getParent(), current != auctions);
        Ui.visible(accounts, current != auctions);
        Ui.visible(rooms, current == auctions);
    }

    private void loadUsers(boolean onlyOnline) {
        run(() -> list(onlyOnline ? socket.getOnlineUsers() : socket.getUsers(), UserInfo.class), result -> {
            onlineOnly = onlyOnline;
            select(onlyOnline ? online : all);
            entries = result;
            filter();
        });
    }

    private void filter() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        users.getItems().setAll(entries.stream().filter(user ->
                (user.getUserName() + " " + user.getEmail() + " " + user.getRole())
                        .toLowerCase(Locale.ROOT).contains(query)).toList());
        users.sort();
    }

    private void ban(UserInfo user) {
        if (!ClientSessionContext.isAdmin() || !user.isActive() || "ADMIN".equalsIgnoreCase(user.getRole())) return;
        if (!Ui.confirm("Khóa tài khoản “" + user.getUserName() + "”?")) return;
        run(() -> requireSuccess(socket.sendBanUser(user.getId())), () -> loadUsers(onlineOnly));
    }

    @FXML private void listAuctions() {
        run(() -> list(socket.getAuctions(), Auction.class), this::renderAuctions);
    }

    private void renderAuctions(List<Auction> result) {
        select(auctions);
        rooms.getChildren().clear();
        for (Auction auction : result) {
            Label title = Ui.label(auction.getItem().getName(), "strong");
            title.setPrefWidth(0);
            title.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(title, Priority.ALWAYS);
            Button cancel = new Button("Hủy phiên");
            cancel.getStyleClass().add("danger");
            cancel.setMinWidth(Region.USE_PREF_SIZE);
            cancel.setDisable(true);
            Label state = Ui.label(switch (auction.getAucionStatus()) {
                case OPEN -> "Chưa bắt đầu";
                case RUNNING -> "Đang diễn ra";
                case FINISHED -> "Đã kết thúc";
                case PAID -> "Đã thanh toán";
                case CANCELED -> "Đã hủy";
            }, "badge");
            state.setMinWidth(Region.USE_PREF_SIZE);
            Label price = Ui.label(Ui.money(auction.getCurrentPrice()), "price");
            price.setMaxWidth(240);
            price.setMinWidth(Region.USE_PREF_SIZE);
            HBox row = new HBox(16, title, state, price, cancel);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("panel");
            rooms.getChildren().add(row);
        }
        if (result.isEmpty()) rooms.getChildren().add(Ui.label("Chưa có phiên đấu giá.", "muted"));
    }
}
