package com.N8.client.controllers;

import com.N8.client.UserSession;
import com.N8.client.controllers.ClientSessionContext.Transfer;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.enums.AuctionStatus;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;

public class WalletController extends Screen {
    @FXML private Label available, locked, summary, availabilityNote;
    @FXML private VBox lockedPanel, depositForm;
    @FXML private TextField depositAmount, withdrawAmount;
    @FXML private GridPane quickAmounts;
    @FXML private TableView<Transfer> transfers;
    @FXML private TableColumn<Transfer, LocalDateTime> time;
    @FXML private TableColumn<Transfer, String> type;
    @FXML private TableColumn<Transfer, Long> amount, balance;

    private final Deque<String> watched = new ArrayDeque<>();
    private final Timeline timer = new Timeline(new KeyFrame(Duration.seconds(8), event -> poll()));
    private boolean pollInProgress;
    private String pollError;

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
                : "Theo dõi số dư từ các phiên đấu giá và rút tiền.");
        availabilityNote.setText(bidder ? "Có thể dùng để đặt giá hoặc rút tiền."
                : "Số tiền có thể rút tiền.");
        Ui.visible(lockedPanel, bidder);
        Ui.visible(depositForm, bidder);
        for (long value : new long[]{500_000, 1_000_000, 2_000_000, 5_000_000, 10_000_000, 20_000_000}) {
            Button quick = Ui.button(Ui.money(value), "secondary", () -> depositAmount.setText(String.valueOf(value)));
            quick.setMaxWidth(Double.MAX_VALUE);
            int index = quickAmounts.getChildren().size();
            quickAmounts.add(quick, index % 3, index / 3);
        }
        timer.setCycleCount(Timeline.INDEFINITE);
        render();
        refresh();
    }

    private void refresh() {
        timer.stop();
        run(() -> list(socket.getAuctions(), Auction.class), auctions -> {
            watched.clear();
            for (Auction auction : auctions) {
                if (UserSession.sync(auction) && unsettled(auction)) watched.add(auction.getId());
            }
            render();
            if (!watched.isEmpty()) timer.playFromStart();
        });
    }

    private boolean unsettled(Auction auction) {
        AuctionStatus status = auction.getAucionStatus();
        return status != AuctionStatus.PAID && status != AuctionStatus.CANCELED;
    }

    private void poll() {
        if (watched.isEmpty() || pollInProgress || root.isDisabled() || socket.isAwaitingResponse()) return;
        pollInProgress = true;
        String id = watched.getFirst();
        async(() -> data(socket.getAuctionDetail(id), Auction.class), auction -> {
            pollInProgress = false;
            if (pollError != null && pollError.equals(feedback.getText())) message("");
            pollError = null;
            if (UserSession.sync(auction)) renderBalance();
            watched.removeFirst();
            if (unsettled(auction)) watched.addLast(id);
            if (watched.isEmpty()) timer.stop();
        }, reason -> {
            pollInProgress = false;
            pollError = reason;
            error(reason);
        });
    }

    @Override void leave() {
        timer.stop();
    }

    private void render() {
        transfers.getItems().setAll(ClientSessionContext.transfers());
        transfers.sort();
        renderBalance();
    }

    private void renderBalance() {
        available.setText(Ui.money(ClientSessionContext.available()));
        locked.setText(Ui.money(ClientSessionContext.locked()));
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
