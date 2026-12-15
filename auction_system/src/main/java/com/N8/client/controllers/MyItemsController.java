package com.N8.client.controllers;

import com.N8.domain.entity.item.Item;
import com.N8.domain.enums.ItemStatus;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Locale;

public class MyItemsController extends Screen {
    @FXML private Label heading;
    @FXML private Button create;
    @FXML private TextField search;
    @FXML private VBox items;
    private List<Item> inventory = List.of();

    @Override void enter(Object selection) {
        boolean seller = ClientSessionContext.isSeller();
        Ui.visible(create, seller);
        heading.setText(seller ? "Sản phẩm của tôi" : "Sản phẩm đã sở hữu");
        search.textProperty().addListener((observable, old, value) -> render());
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
            HBox row = Ui.itemRow(item, item.getFinalPrice(), () -> show("itemdetail", item.getId()));
            if (ClientSessionContext.isSeller()) {
                Button list = Ui.button("Đăng bán", "primary", () -> show("createauction", item));
                Button remove = Ui.button("Xóa", "danger", () -> delete(item));
                list.setDisable(item.getStatus() != ItemStatus.AVAILABLE);
                remove.setDisable(item.getStatus() != ItemStatus.AVAILABLE);
                row.getChildren().addAll(list, remove);
            }
            items.getChildren().add(row);
        }
        if (items.getChildren().isEmpty()) items.getChildren().add(Ui.label("Không tìm thấy sản phẩm.", "muted"));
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
