package com.N8.client.controllers;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;

public class HomeController implements Initializable {

    @FXML private ComboBox<String> categoryFilterBox;
    @FXML private TextField searchField;
    @FXML private Label balanceLabel;
    @FXML private Label userNameLabel;
    @FXML private FlowPane auctionGrid;

    private record MockItem(String name, String category, String detail, String price) {}
    private final List<MockItem> sampleItems = List.of(
        new MockItem("Đồng hồ Hublot Classic", "Electronics", "Hãng: Hublot | Model: Fusion", "2.450.000.000 đ"),
        new MockItem("Siêu xe Porsche 911", "Vehicle", "Hãng: Porsche | Mẫu: GT3 RS", "8.900.000.000 đ"),
        new MockItem("Tranh Đêm Đầy Sao", "Art", "Tác giả: Van Gogh | Sơn dầu", "15.000.000.000 đ"),
        new MockItem("iPhone 17 Pro Max Gold", "Electronics", "Hãng: Apple | Bản mạ vàng", "120.000.000 đ")
    );

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        categoryFilterBox.getItems().addAll("Tất cả", "Art", "Electronics", "Vehicle");
        categoryFilterBox.setValue("Tất cả");
        renderCards(sampleItems);
    }

    private void renderCards(List<MockItem> items) {
        auctionGrid.getChildren().clear();
        for (MockItem item : items) {
            VBox card = new VBox(10);
            card.setPrefWidth(260);
            card.setAlignment(Pos.CENTER);
            card.getStyleClass().add("product-card");

            Label badge = new Label(item.category.toUpperCase());
            badge.setStyle("-fx-text-fill: #B89B6A; -fx-font-size: 10px; -fx-font-weight: bold;");

            Label title = new Label(item.name);
            title.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 15px; -fx-font-weight: bold;");

            Label desc = new Label(item.detail);
            desc.setStyle("-fx-text-fill: #9BA0AA; -fx-font-size: 12px;");

            Label price = new Label(item.price);
            price.getStyleClass().add("price-text");

            Button bidBtn = new Button("ĐẤU GIÁ NGAY");
            bidBtn.setMaxWidth(Double.MAX_VALUE);
            bidBtn.getStyleClass().add("gold-button");
            bidBtn.setOnAction(e -> openAuctionRoom(e, item));

            card.getChildren().addAll(badge, title, desc, price, bidBtn);
            auctionGrid.getChildren().add(card);
        }
    }

    @FXML
    public void handleFilter(ActionEvent event) {
        String selected = categoryFilterBox.getValue();
        if (selected == null || selected.equals("Tất cả")) {
            renderCards(sampleItems);
        } else {
            renderCards(sampleItems.stream().filter(i -> i.category.equalsIgnoreCase(selected)).toList());
        }
    }

    @FXML
    public void handleSearch(KeyEvent event) {
        String kw = searchField.getText().toLowerCase().trim();
        renderCards(sampleItems.stream().filter(i -> i.name.toLowerCase().contains(kw)).toList());
    }

    private void openAuctionRoom(ActionEvent event, MockItem item) {
        System.out.println("Mở phòng đấu giá cho: " + item.name);
        // Sẽ chuyển sang Scene 3 (auction-room-view.fxml) ở bước tiếp theo
    }

    @FXML public void showExplore(ActionEvent e) { renderCards(sampleItems); }
    @FXML public void showCreateAuction(ActionEvent e) { System.out.println("Mở form tạo sản phẩm Seller"); }
    @FXML public void showWallet(ActionEvent e) { System.out.println("Mở ví cá nhân"); }
    @FXML public void showAdminPanel(ActionEvent e) { System.out.println("Mở duyệt phiên Admin"); }
    @FXML public void openFeaturedAuction(ActionEvent e) { openAuctionRoom(e, sampleItems.get(1)); }

    @FXML
    public void handleLogout(ActionEvent event) throws Exception {
        Parent root = FXMLLoader.load(getClass().getResource("/com/N8/views/login-view.fxml"));
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
    }
}