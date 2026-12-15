package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;

public class PendingItemsController extends Screen {
    @FXML private TextField search;
    @FXML private VBox items;
    private List<Auction> pending = List.of();

    @Override void enter(Object selection) {
        if (!ClientSessionContext.isBidder()) return;
        search.textProperty().addListener((observable, old, value) -> render());

        run(() -> list(socket.getPendingPaymentItems(), Auction.class), auctions -> {
            pending = auctions;
            render();
        });
    }

    private void render() {
        items.getChildren().clear();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        for (Auction auction : pending) {
            Item item = auction.getItem();
            if (!item.getName().toLowerCase(Locale.ROOT).contains(query)) continue;
            HBox row = Ui.itemRow(item, item.getFinalPrice(), () -> show("itemdetail", auction));
            row.getChildren().addAll(Ui.button("Thanh toán", "primary", () -> settle(auction, true)),
                    Ui.button("Từ chối", "danger", () -> settle(auction, false)));
            items.getChildren().add(row);
        }
        if (items.getChildren().isEmpty()) {
            items.getChildren().add(Ui.label("Không có sản phẩm chờ thanh toán phù hợp.", "muted"));
        }
    }

    private void settle(Auction auction, boolean accept) {
        if (!ClientSessionContext.isBidder()) return;
        Item item = auction.getItem();
        long cost = accept ? item.getFinalPrice() : item.getItemDeposit();
        String question = accept ? "Thanh toán " + Ui.money(cost) + " cho " + item.getName() + "?"
                : "Từ chối thanh toán " + item.getName() + " và mất tiền cọc " + Ui.money(cost) + "?";
        if (!Ui.confirm(question)) return;
        String id = auction.getId();
        run(() -> requireSuccess(accept ? socket.sendAcceptAuctionResult(id) : socket.sendRejectAuctionResult(id)), result -> {
            ClientSessionContext.settled(item.getItemDeposit(), cost);
            pending = pending.stream().filter(other -> !other.getId().equals(id)).toList();
            render();
            message(accept ? "Đã thanh toán " + Ui.money(cost) : "Đã từ chối thanh toán.");
        });
    }
}
