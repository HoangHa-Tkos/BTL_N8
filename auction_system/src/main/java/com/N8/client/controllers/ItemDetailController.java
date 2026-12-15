package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.*;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;

public class ItemDetailController extends Screen {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML private Button returnButton, primaryAction, reject;
    @FXML private StackPane photo;
    @FXML private ImageView productImage;
    @FXML private Label imageHint, name, seller, status, description;
    @FXML private Label priceCaption, price, startingPrice, deposit, createdAt, startsAt, endsAt;
    @FXML private Label category, firstKey, first, secondKey, second;

    private String itemId;
    private Item item;
    private Auction pendingOrder;
    private Auction listing;

    @FXML private void initialize() {
        productImage.fitWidthProperty().bind(photo.widthProperty());
        productImage.fitHeightProperty().bind(photo.heightProperty());
        Ui.visible(primaryAction, false);
        Ui.visible(reject, false);
    }

    @Override void enter(Object selection) {
        if (selection instanceof Auction order) {
            pendingOrder = order;
            itemId = order.getItem().getId();
            returnButton.setText("←  Quay lại đơn chờ thanh toán");
        } else {
            itemId = (String) selection;
        }
        reload();
    }

    @FXML private void reload() {
        Ui.visible(primaryAction, false);
        Ui.visible(reject, false);
        run(() -> data(socket.getItemDetail(itemId), Item.class), result -> {
            render(result);
            // The item alone does not carry the live price or the auction schedule.
            if (result.getStatus() == ItemStatus.IN_AUCTION) {
                run(() -> list(socket.getAuctions(), Auction.class).stream()
                        .filter(a -> itemId.equals(a.getItem().getId()))
                        .filter(a -> a.getAucionStatus() == AuctionStatus.OPEN
                                || a.getAucionStatus() == AuctionStatus.RUNNING)
                        .max(Comparator.comparing(Auction::getStartTime)), match -> {
                    if (match.isPresent()) renderAuction(match.get());
                    else message("Chưa có thông tin phiên đấu giá cho sản phẩm này.");
                });
            }
        });
    }

    private void render(Item result) {
        item = result;
        listing = null;
        Ui.loadPhoto(productImage, imageHint, item.getImageURL(), 1200, 680);
        name.setText(item.getName());
        seller.setText(Ui.displayName(item.getSeller()));
        status.setText(Ui.status(item.getStatus()));
        description.setText(item.getDescription() == null || item.getDescription().isBlank()
                ? "Chưa có mô tả." : item.getDescription());
        priceCaption.setText(switch (item.getStatus()) {
            case AVAILABLE -> "Giá sản phẩm";
            case IN_AUCTION -> "Giá hiện tại";
            case PENDING_PAYMENT -> "Giá trúng đấu giá";
            case SOLD -> "Giá bán";
        });
        price.setText(item.getStatus() == ItemStatus.IN_AUCTION ? "—" : Ui.money(item.getFinalPrice()));
        startingPrice.setText("Giá khởi điểm: " + Ui.money(item.getStartingPrice()));
        deposit.setText("Tiền cọc: " + Ui.money(item.getItemDeposit()));
        createdAt.setText("Ngày tạo: " + format(item.getCreatetime()));
        Ui.visible(startsAt, false);
        Ui.visible(endsAt, false);
        switch (item) {
            case Electronics e -> attributes("Điện tử", "Thương hiệu", e.getBrand(), "Mẫu", e.getModel());
            case Art a -> attributes("Nghệ thuật", "Tác giả", a.getArtist(), "Chất liệu", a.getMaterial());
            case Vehicle v -> attributes("Xe", "Nhà sản xuất", v.getManufacturer(), "Mẫu", v.getModel());
            default -> attributes("Khác", "Thuộc tính", "—", "Chi tiết", "—");
        }
        if (canSettle()) {
            renderAuction(pendingOrder);
            enableAction("Thanh toán");
            reject.setDisable(false);
            Ui.visible(reject, true);
        } else if (canList()) {
            enableAction("Tạo phiên đấu giá");
        }
    }

    private void renderAuction(Auction auction) {
        startsAt.setText("Bắt đầu: " + format(auction.getStartTime()));
        endsAt.setText("Kết thúc: " + format(auction.getEndTime()));
        Ui.visible(startsAt, true);
        Ui.visible(endsAt, true);
        if (item.getStatus() == ItemStatus.IN_AUCTION) {
            listing = auction;
            price.setText(Ui.money(auction.getCurrentPrice()));
            if (Ui.running(auction, LocalDateTime.now())) enableAction("Xem phòng đấu giá");
        }
    }

    private static String format(LocalDateTime value) {
        return value == null ? "—" : TIME.format(value);
    }

    private void attributes(String type, String key1, String value1, String key2, String value2) {
        category.setText(type);
        firstKey.setText(key1);
        first.setText(value1);
        secondKey.setText(key2);
        second.setText(value2);
    }

    private boolean canList() {
        return ClientSessionContext.isSeller() && item.getStatus() == ItemStatus.AVAILABLE
                && ClientSessionContext.user().getId().equals(item.getSeller().getId());
    }

    private boolean canSettle() {
        return pendingOrder != null && ClientSessionContext.isBidder()
                && item.getStatus() == ItemStatus.PENDING_PAYMENT
                && pendingOrder.getItem().getId().equals(item.getId());
    }

    private void enableAction(String text) {
        primaryAction.setText(text);
        primaryAction.setDisable(false);
        Ui.visible(primaryAction, true);
    }

    @FXML private void act() {
        if (canList()) show("createauction", item);
        else if (canSettle()) settle(true);
        else if (listing != null && Ui.running(listing, LocalDateTime.now())) show("auctionroom", listing);
        else reload();
    }

    @FXML private void rejectPayment() { settle(false); }

    private void settle(boolean accept) {
        if (canSettle()) PendingItemsController.settle(this, pendingOrder.getId(), item, accept, this::back);
    }

    @FXML private void back() { show(pendingOrder != null ? "pendingitems" : "myitems"); }
}
