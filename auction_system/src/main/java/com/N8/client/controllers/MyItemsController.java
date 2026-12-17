package com.N8.client.controllers;

import com.N8.domain.entity.item.Item;
import com.N8.domain.enums.ItemStatus;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Locale;

public class MyItemsController extends Screen {
    @FXML private Label heading, summary;
    @FXML private Button create;
    @FXML private TextField search;
    @FXML private GridPane items;
    private List<Item> inventory = List.of();

    @FXML private void initialize() {
        Ui.setupGrid(items);
        search.textProperty().addListener((observable, old, value) -> render());
        boolean seller = ClientSessionContext.isSeller();
        Ui.visible(create, seller);
        heading.setText(seller ? "Sản phẩm của tôi" : "Sản phẩm đã sở hữu");
        summary.setText(seller ? "Quản lý sản phẩm và đăng bán đấu giá."
                : "Các sản phẩm bạn đã thắng đấu giá và hoàn tất thanh toán.");
    }

    @Override void enter(Object selection) {
        run(() -> list(socket.getItems(), Item.class), data -> {
            inventory = data;
            render();
            if (selection instanceof String notice) message(notice);
        });
    }

    private void render() {
        items.getChildren().clear();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        for (Item item : inventory) {
            if (!item.getName().toLowerCase(Locale.ROOT).contains(query)) continue;
            Runnable details = () -> show("itemdetail", item.getId());
            if (ClientSessionContext.isSeller()) {
                Button list = Ui.button("Đăng bán", "primary", () -> show("createauction", item));
                Button remove = Ui.button("Xóa", "danger", () -> delete(item));
                list.setDisable(item.getStatus() != ItemStatus.AVAILABLE);
                remove.setDisable(item.getStatus() != ItemStatus.AVAILABLE);
                items.getChildren().add(Ui.itemCard(item, details, list, remove));
            } else {
                items.getChildren().add(Ui.itemCard(item, details));
            }
        }
        if (items.getChildren().isEmpty()) items.getChildren().add(Ui.label("Không tìm thấy sản phẩm.", "muted"));
        Ui.arrange(items);
    }

    private void delete(Item item) {
        if (!ClientSessionContext.isSeller() || item.getStatus() != ItemStatus.AVAILABLE) return;
        if (!Ui.confirm("Xóa sản phẩm “" + item.getName() + "” khỏi kho?")) return;
        run(() -> requireSuccess(socket.sendDeleteItem(item.getId())), () -> {
            inventory = inventory.stream().filter(other -> !other.getId().equals(item.getId())).toList();
            render();
            message("Đã xóa sản phẩm.");
        });
    }

    @FXML private void createItem() {
        if (ClientSessionContext.isSeller()) show("createauction");
    }
}
