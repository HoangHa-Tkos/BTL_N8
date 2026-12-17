package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.enums.RequestType;
import com.N8.domain.enums.ServerEventType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.request.AuctionRequest;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

public class AuctionRoomController extends Screen {
    @FXML private Label title, description, seller, initials, leader, state, price, terms, clock, bidMessage;
    @FXML private Label available;
    @FXML private StackPane photo;
    @FXML private VBox bidForm;
    @FXML private GridPane increments;
    @FXML private TextField amount, autoLimit;
    @FXML private Button enableAuto;
    @FXML private TableView<Receipt> history;
    @FXML private TableColumn<Receipt, String> bidderName, received;
    @FXML private TableColumn<Receipt, Long> bidPrice;
    @FXML private LineChart<Number, Number> chart;
    @FXML private NumberAxis timeAxis;

    private record Receipt(Bid bid, long milliseconds) {}
    private record Snapshot(Auction auction, List<Bid> bids) {}
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter PRECISE_TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
            .withZone(ZoneId.systemDefault());
    private final Map<String, Long> receipts = new HashMap<>();
    private final XYChart.Series<Number, Number> series = new XYChart.Series<>();
    private final Timeline timer = new Timeline(new KeyFrame(Duration.seconds(1), event -> tick()));
    private final Consumer<ServerEvent> listener = this::onEvent;
    private Auction auction;
    private boolean joined, loading, needsRefresh, expired, left;
    private long lastReceipt;

    @Override void enter(Object selection) {
        displayAuction((Auction) selection);
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
        String id = auction.getId();
        socket.addEventListener(listener);
        run(() -> requireSuccess(socket.sendJoinAuction(id)), result -> {
            if (left) return;
            joined = true;
            refresh();
        });
    }

    private void displayAuction(Auction selected) {
        auction = selected;
        bidMessage.managedProperty().bind(bidMessage.textProperty().isNotEmpty());
        setupHistory();
        Ui.numeric(amount);
        Ui.numeric(autoLimit);
        var item = auction.getItem();
        Ui.photo(photo, item);
        title.setText(item.getName());
        description.setText(item.getDescription());
        String name = Ui.displayName(auction.getSeller());
        seller.setText(name);
        initials.setText(name.substring(0, 1).toUpperCase(Locale.ROOT));
        terms.setText("Giá khởi điểm: " + Ui.money(item.getStartingPrice())
                + "\nBước giá: " + Ui.money(auction.getBidIncrement()));
        for (int multiplier : List.of(1, 2, 4)) {
            if (auction.getBidIncrement() > Long.MAX_VALUE / multiplier) break;
            long step = multiplier * auction.getBidIncrement();
            Button quick = Ui.button("+" + Ui.money(step), "secondary", () -> {
                if (auction.getCurrentPrice() <= Long.MAX_VALUE - step) {
                    amount.setText(String.valueOf(auction.getCurrentPrice() + step));
                } else error("Mức giá vượt giới hạn.");
            });
            quick.setMinWidth(0);
            quick.setMaxWidth(Double.MAX_VALUE);
            increments.add(quick, increments.getChildren().size(), 0);
        }
        if (ClientSessionContext.user() instanceof Bidder bidder) {
            renderBalance();
            enableAuto.setDisable(!bidder.getIsBidAuto());
            autoLimit.setDisable(!bidder.getIsBidAuto());
            autoLimit.setPromptText(bidder.getIsBidAuto() ? "Mức tối đa (VNĐ)" : "Bật trong Tài khoản");
        }
        renderPrice(auction.getHighestBid());
        tick();
    }

    private void onEvent(ServerEvent event) {
        if (left) return;
        if (event.getType() == ServerEventType.AUCTION_UPDATED) {
            Platform.runLater(() -> {
                if (!left && joined && auction.getId().equals(event.getData())) refresh();
            });
        } else if (event.getType() == ServerEventType.SERVER_SHUTDOWN
                || (event.getType() == ServerEventType.SERVER_ERROR && !socket.isConnected())) {
            Platform.runLater(() -> {
                if (left || root.getScene() == null) return;
                String notice = event.getType() == ServerEventType.SERVER_SHUTDOWN
                        ? "Máy chủ đã ngừng hoạt động. Vui lòng đăng nhập lại."
                        : "Mất kết nối máy chủ. Vui lòng đăng nhập lại.";
                ClientSessionContext.logout();
                socket.closeConnection();
                show("login", notice);
            });
        }
    }

    private void refresh() {
        if (left) return;
        if (loading) {
            needsRefresh = true;
            return;
        }
        if (!joined) return;
        loading = true;
        String id = auction.getId();
        async(() -> {
            Auction updated = data(socket.getAuctionDetail(id), Auction.class);
            return new Snapshot(updated, list(socket.getBidHistory(id), Bid.class));
        }, snapshot -> {
            if (left) return;
            auction = snapshot.auction();
            renderPrice(auction.getHighestBid());
            renderHistory(snapshot.bids());
            tick();
            Ui.visible(bidForm, canBid());
            finishRefresh(true);
        }, reason -> {
            if (left) return;
            error(reason);
            finishRefresh(false);
        });
    }

    private void finishRefresh(boolean retryIfNeeded) {
        loading = false;
        if (!left && retryIfNeeded && needsRefresh) {
            needsRefresh = false;
            refresh();
        } else {
            needsRefresh = false;
        }
    }

    private void tick() {
        clock.setText(Ui.remaining(auction.getEndTime()));
        boolean wasExpired = expired;
        expired = !Ui.running(auction, LocalDateTime.now());
        state.setText(expired ? "Đã kết thúc" : "Đang diễn ra");
        bidForm.setDisable(expired);
        if (expired && !wasExpired && joined) refresh();
    }

    private boolean canBid() {
        return joined && ClientSessionContext.isBidder()
                && !ClientSessionContext.user().getId().equals(auction.getSeller().getId())
                && Ui.running(auction, LocalDateTime.now());
    }

    private void renderBalance() {
        available.setText("Số dư khả dụng: " + Ui.money(ClientSessionContext.available()));
    }

    @FXML private void place() {
        if (!canBid()) return;
        bidMessage.setText("");
        long value = Ui.amount(amount);
        if (value <= 0) {
            error("Vui lòng nhập số tiền nguyên dương hợp lệ.");
            return;
        }
        if (value > ClientSessionContext.available()) {
            error("Số dư khả dụng không đủ. Bạn hiện có " + Ui.money(ClientSessionContext.available()) + ".");
            return;
        }
        long current = auction.getCurrentPrice();
        long increment = auction.getBidIncrement();
        if (current > Long.MAX_VALUE - increment) {
            error("Giá hiện tại đã đạt giới hạn của phiên.");
            return;
        }
        long minimum = auction.getHighestBid() == null ? current : current + increment;
        if (value < minimum) {
            error("Giá đặt tối thiểu là " + Ui.money(minimum) + ".");
            return;
        }
        String id = auction.getId();
        run(() -> data(socket.placeBid(id, value), Bid.class), bid -> {
            renderPrice(bid);
            ClientSessionContext.readWallet(bid.getBidder());
            renderBalance();
            amount.clear();
            bidMessage.setText("Đã đặt giá " + Ui.money(bid.getAmount()));
            refresh();
        }, reason -> {
            error(reason);
            refresh();
        });
    }

    @FXML private void enableAutoBid() {
        if (!canBid() || !(ClientSessionContext.user() instanceof Bidder bidder)) return;
        long limit = Ui.amount(autoLimit);
        if (!bidder.getIsBidAuto() || limit <= 0 || limit > bidder.getMaxBidLimit()) {
            error("Mức tự động phải lớn hơn 0 và trong giới hạn của tài khoản.");
            return;
        }
        String id = auction.getId();
        run(() -> requireSuccess(socket.sendSetAutoBid(id, limit)), result -> message(result.getMessage()));
    }

    @FXML private void disableAutoBid() {
        if (!canBid()) return;
        String id = auction.getId();
        run(() -> requireSuccess(socket.sendDisableAutoBid(id)), result -> {
            autoLimit.clear();
            message(result.getMessage());
        });
    }

    private void renderPrice(Bid bid) {
        leader.setText(bid == null ? "Chưa có lượt đặt giá" : Ui.displayName(bid.getBidder()));
        price.setText(Ui.money(bid == null ? auction.getCurrentPrice() : bid.getAmount()));
    }

    private void setupHistory() {
        history.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        bidderName.setCellValueFactory(row -> new ReadOnlyStringWrapper(Ui.displayName(row.getValue().bid().getBidder())));
        received.setCellValueFactory(row -> new ReadOnlyStringWrapper(TIME.format(Instant.ofEpochMilli(row.getValue().milliseconds()))));
        bidPrice.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(row.getValue().bid().getAmount()));
        bidPrice.setCellFactory(column -> Ui.moneyCell());
        chart.getData().add(series);
        timeAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number time) {
                DateTimeFormatter format = timeAxis.getTickUnit() < 1000 ? PRECISE_TIME : TIME;
                return format.format(Instant.ofEpochMilli(time.longValue()));
            }
            @Override public Number fromString(String input) {
                throw new UnsupportedOperationException();
            }
        });
    }

    private long recordTime(Bid bid) {
        // Preserve client receipt times across refreshes and order bids received in one batch.
        return receipts.computeIfAbsent(bid.getId(), id -> {
            lastReceipt = Math.max(System.currentTimeMillis(), lastReceipt + 1);
            return lastReceipt;
        });
    }

    private void renderHistory(List<Bid> bids) {
        List<Receipt> rows = new ArrayList<>();
        series.getData().clear();
        for (Bid bid : bids) {
            long time = recordTime(bid);
            rows.add(new Receipt(bid, time));
            series.getData().add(new XYChart.Data<>(time, bid.getAmount()));
        }
        if (!rows.isEmpty()) {
            long first = rows.getFirst().milliseconds();
            long last = rows.getLast().milliseconds();
            long step = Math.max(1, (last - first) / 5);
            timeAxis.setAutoRanging(false);
            timeAxis.setTickUnit(step);
            timeAxis.setLowerBound(first - step);
            timeAxis.setUpperBound(last + step);
        }
        history.getItems().setAll(rows.reversed());
        history.sort();
    }

    @FXML private void back() { show("home"); }

    @Override void leave() {
        left = true;
        loading = false;
        needsRefresh = false;
        timer.stop();
        socket.removeEventListener(listener);
        if (!joined) return;
        joined = false;
        String id = auction.getId();
        ClientSessionContext.network.execute(() -> {
            if (socket.isConnected()) {
                try {
                    // The client and dev branches spell the leave helper differently.
                    requireSuccess(socket.sendRequestAndWait(new AuctionRequest(RequestType.LEAVE_AUCTION, id)));
                } catch (java.io.IOException | IllegalStateException ex) {
                    System.err.println("Không thể rời phiên: " + ex.getMessage());
                }
            }
        });
    }
}
