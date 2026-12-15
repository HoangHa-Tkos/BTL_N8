package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.util.List;
import java.util.Locale;

public class PendingItemsController extends Screen {
    @FXML private TextField search;
    @FXML private GridPane items;
    private List<Auction> pending = List.of();

    @FXML private void initialize() {
        Ui.setupGrid(items);
        search.textProperty().addListener((observable, old, value) -> render());
    }

    @Override void enter(Object selection) {
        if (!ClientSessionContext.isBidder()) return;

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
            items.getChildren().add(Ui.itemCard(item, () -> show("itemdetail", auction),
                    Ui.button("Thanh toán", "primary", () -> settle(auction, true)),
                    Ui.button("Từ chối", "danger", () -> settle(auction, false))));
        }
        if (items.getChildren().isEmpty()) {
            items.getChildren().add(Ui.label("Không có sản phẩm chờ thanh toán phù hợp.", "muted"));
        }
        Ui.arrange(items);
    }

    private void settle(Auction auction, boolean accept) {
        settle(this, auction.getId(), auction.getItem(), accept, () -> {
            pending = pending.stream().filter(other -> !other.getId().equals(auction.getId())).toList();
            render();
        });
    }

    static void settle(Screen page, String id, Item item, boolean accept, Runnable onSuccess) {
        if (!ClientSessionContext.isBidder()) return;
        long cost = accept ? item.getFinalPrice() : item.getItemDeposit();
        // A failed payment for insufficient funds forfeits the deposit on the server.
        if (accept && cost - item.getItemDeposit() > ClientSessionContext.available()) {
            page.error("Số dư khả dụng và tiền cọc chưa đủ để thanh toán. Vui lòng nạp thêm tiền.");
            return;
        }
        String question = accept ? "Thanh toán " + Ui.money(cost) + " cho " + item.getName() + "?"
                : "Từ chối thanh toán " + item.getName() + " và mất tiền cọc " + Ui.money(cost) + "?";
        if (!Ui.confirm(question)) return;
        page.run(() -> requireSuccess(accept ? page.socket.sendAcceptAuctionResult(id)
                : page.socket.sendRejectAuctionResult(id)), result -> {
            ClientSessionContext.settled(item.getItemDeposit(), cost);
            page.message(accept ? "Đã thanh toán " + Ui.money(cost) : "Đã từ chối thanh toán.");
            onSuccess.run();
        });
    }
}
