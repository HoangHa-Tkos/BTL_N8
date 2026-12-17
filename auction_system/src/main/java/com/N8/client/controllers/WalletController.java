package com.N8.client.controllers;

import com.N8.client.controllers.ClientSessionContext.Transfer;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class WalletController extends Screen {
    @FXML private Label available, locked, summary, availabilityNote;
    @FXML private VBox lockedPanel, depositForm;
    @FXML private TextField depositAmount, withdrawAmount, owner;
    @FXML private GridPane quickAmounts;
    @FXML private TableView<Transfer> transfers;
    @FXML private TableColumn<Transfer, LocalDateTime> time;
    @FXML private TableColumn<Transfer, String> type;
    @FXML private TableColumn<Transfer, Long> amount, balance;

    @FXML private void initialize() {
        Ui.numeric(depositAmount);
        Ui.numeric(withdrawAmount);
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        transfers.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        time.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(row.getValue().time()));
        time.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(LocalDateTime value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : format.format(value));
            }
        });
        type.setCellValueFactory(row -> new ReadOnlyStringWrapper(row.getValue().amount() > 0 ? "Nạp tiền" : "Rút tiền"));
        amount.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(row.getValue().amount()));
        balance.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(row.getValue().balance()));
        amount.setCellFactory(column -> Ui.moneyCell());
        balance.setCellFactory(column -> Ui.moneyCell());
    }

    @Override void enter(Object selection) {
        boolean bidder = ClientSessionContext.isBidder();
        summary.setText(bidder ? "Quản lý số dư, tiền tạm giữ và giao dịch nạp rút."
                : "Theo dõi số dư từ các phiên đấu giá và rút tiền về ngân hàng.");
        availabilityNote.setText(bidder ? "Có thể dùng để đặt giá hoặc rút về ngân hàng."
                : "Số tiền có thể rút về ngân hàng.");
        Ui.visible(lockedPanel, bidder);
        Ui.visible(depositForm, bidder);
        Ui.visible(owner, ClientSessionContext.isSeller());
        for (long value : new long[]{500_000, 1_000_000, 2_000_000, 5_000_000, 10_000_000, 20_000_000}) {
            Button quick = Ui.button(Ui.money(value), "secondary", () -> depositAmount.setText(String.valueOf(value)));
            quick.setMaxWidth(Double.MAX_VALUE);
            int index = quickAmounts.getChildren().size();
            quickAmounts.add(quick, index % 3, index / 3);
        }
        render();
    }

    private void render() {
        transfers.getItems().setAll(ClientSessionContext.transfers());
        transfers.sort();
        available.setText(Ui.money(ClientSessionContext.available()));
        locked.setText(Ui.money(ClientSessionContext.locked()));
    }

    @FXML private void max() {
        withdrawAmount.setText(String.valueOf(ClientSessionContext.available()));
    }

    @FXML private void deposit() {
        if (ClientSessionContext.isBidder()) transfer(depositAmount, true);
    }

    @FXML private void withdraw() {
        if (!ClientSessionContext.isAdmin()) transfer(withdrawAmount, false);
    }

    private void transfer(TextField field, boolean deposit) {
        long value = Ui.amount(field);
        if (value <= 0) {
            error("Vui lòng nhập số tiền nguyên dương hợp lệ.");
            return;
        }
        run(() -> data(deposit ? socket.sendDeposit(value) : socket.withdraw(value), Long.class), balance -> {
            ClientSessionContext.recordTransfer(deposit ? value : -value, balance);
            render();
            field.clear();
            message((deposit ? "Đã nạp " : "Đã rút ") + Ui.money(value));
        });
    }
}
