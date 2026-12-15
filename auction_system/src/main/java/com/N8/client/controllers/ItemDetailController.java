package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public class ItemDetailController extends Screen {
    @FXML private Button returnButton;
    @FXML private GridPane details;
    @FXML private StackPane photo;
    @FXML private Label name, seller, price, startingPrice, status, description, category, first, second;
    private boolean pending;

    @Override void enter(Object selection) {
        pending = selection instanceof Auction;
        returnButton.setText(pending ? "←  Quay lại đơn chờ thanh toán" : "←  Quay lại kho đồ");
        String id = selection instanceof Auction auction ? auction.getItem().getId() : (String) selection;
        run(() -> data(socket.getItemDetail(id), Item.class), this::render);
    }

    private void render(Item item) {
        Ui.visible(details, true);
        Ui.photo(photo, item);
        name.setText(item.getName());
        seller.setText(Ui.displayName(item.getSeller()));
        price.setText(Ui.money(item.getFinalPrice()));
        startingPrice.setText("Giá khởi điểm: " + Ui.money(item.getStartingPrice()));
        status.setText(Ui.status(item.getStatus()));
        description.setText(item.getDescription());
        switch (item) {
            case Electronics e -> attributes("Điện tử", "Thương hiệu", e.getBrand(), "Mẫu", e.getModel());
            case Art a -> attributes("Nghệ thuật", "Tác giả", a.getArtist(), "Chất liệu", a.getMaterial());
            case Vehicle v -> attributes("Xe", "Nhà sản xuất", v.getManufacturer(), "Mẫu", v.getModel());
            default -> Ui.visible(category, false);
        }
    }

    private void attributes(String type, String key1, String value1, String key2, String value2) {
        category.setText("Danh mục: " + type);
        first.setText(key1 + ": " + value1);
        second.setText(key2 + ": " + value2);
    }

    @FXML private void back() { show(pending ? "pendingitems" : "myitems"); }
}
