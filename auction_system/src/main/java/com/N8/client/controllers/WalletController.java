package com.N8.client.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

public class WalletController extends Screen {
    @FXML private Label available, locked;
    @FXML private VBox lockedPanel, depositForm;
    @FXML private TextField depositAmount, withdrawAmount, owner;
    @FXML private FlowPane quickAmounts;

    @Override void enter(Object selection) {
        boolean bidder = ClientSessionContext.isBidder();
        Ui.visible(lockedPanel, bidder);
        Ui.visible(depositForm, bidder);
        Ui.visible(owner, ClientSessionContext.isSeller());
        for (long value : new long[]{500_000, 1_000_000, 2_000_000, 5_000_000, 10_000_000, 20_000_000}) {
            quickAmounts.getChildren().add(Ui.button(Ui.money(value), "secondary",
                    () -> depositAmount.setText(String.valueOf(value))));
        }
        render();
    }

    private void render() {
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
            ClientSessionContext.updateBalance(balance);
            render();
            field.clear();
            message((deposit ? "Đã nạp " : "Đã rút ") + Ui.money(value));
        });
    }
}
