package com.N8.client.controllers;

import com.N8.client.UserSession;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

import java.io.InputStream;
import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;

public class HomeController implements Initializable {

    @FXML private Label userNameLabel;
    @FXML private Label balanceLabel;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> categoryFilterBox;
    @FXML private FlowPane auctionGrid;

    private record MockItem(String name, String category, String price, String detail, String localImg, String fallbackUrl) {}

    private final List<MockItem> items = List.of(
        new MockItem("Đồng hồ Hublot Classic Fusion", "Electronics", "2.450.000.000 đ",
            "Phiên bản giới hạn vỏ Titanium đánh bóng, mặt số đen chải tia, bộ máy tự động HUB1110.",
            "/com/N8/images/hublot.jpg",
            "https://images.unsplash.com/photo-1523170335258-f5ed11844a49?w=600"),
        new MockItem("Porsche 911 GT3 RS", "Vehicle", "14.800.000.000 đ",
            "Động cơ Boxer 4.0L hút khí tự nhiên, gói nâng cấp Weissach Package chính hãng.",
            "/com/N8/images/porsche911.jpg",
            "https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=600"),
        new MockItem("Tranh sơn dầu Phố Cổ Hà Nội", "Art", "850.000.000 đ",
            "Tác phẩm độc bản sáng tác năm 1998, có giấy chứng nhận giám định mỹ thuật.",
            "/com/N8/images/painting.jpg",
            "https://images.unsplash.com/photo-1579783902614-a3fb3927b6a5?w=600"),
        new MockItem("Patek Philippe Nautilus 5711", "Electronics", "3.900.000.000 đ",
            "Vỏ thép không gỉ nguyên khối, mặt số xanh đặc trưng, đầy đủ hộp sổ thẻ.",
            "/com/N8/images/patek.jpg",
            "https://images.unsplash.com/photo-1547996160-81dfa63595aa?w=600")
    );

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        userNameLabel.setText(UserSession.getDisplayNameWithRole());
        if (balanceLabel != null) {
            balanceLabel.setText(java.text.NumberFormat.getInstance(java.util.Locale.of("vi", "VN"))
                    .format(UserSession.getWalletBalance()) + " đ");
        }
        categoryFilterBox.getItems().addAll("Tất cả danh mục", "Electronics", "Vehicle", "Art");
        categoryFilterBox.setValue("Tất cả danh mục");
        renderCards(items);
    }

    @FXML
    public void showCreateAuction(ActionEvent e) {
        switchScene(e, "/com/N8/views/createauctionview.fxml", "8BID - Đăng sản phẩm đấu giá mới");
    }

    @FXML
    public void showWallet(ActionEvent e) {
        switchScene(e, "/com/N8/views/walletview.fxml", "8BID - Ví cá nhân & Nạp tiền");
    }

    @FXML
    public void showAdminPanel(ActionEvent e) {
        switchScene(e, "/com/N8/views/adminview.fxml", "8BID - Trung tâm Kiểm duyệt Admin");
    }

    private void switchScene(ActionEvent event, String fxmlPath, String title) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxmlPath));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root));
            stage.setTitle(title);
            stage.centerOnScreen();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public static Image loadProductImage(String localPath, String fallbackUrl) {
        try {
            InputStream is = HomeController.class.getResourceAsStream(localPath);
            if (is != null) {
                return new Image(is);
            }
        } catch (Exception ignored) {}
        return new Image(fallbackUrl, true);
    }

    private void renderCards(List<MockItem> list) {
        auctionGrid.getChildren().clear();
        for (MockItem item : list) {
            VBox card = new VBox(10);
            card.setPrefWidth(270);
            card.getStyleClass().add("product-card");

            // Khung ảnh sản phẩm bo góc
            ImageView imageView = new ImageView(loadProductImage(item.localImg(), item.fallbackUrl()));
            imageView.setFitWidth(240);
            imageView.setFitHeight(140);
            imageView.setPreserveRatio(false);
            Rectangle clip = new Rectangle(240, 140);
            clip.setArcWidth(12);
            clip.setArcHeight(12);
            imageView.setClip(clip);

            StackPane imgBox = new StackPane(imageView);
            imgBox.setAlignment(Pos.CENTER);
            imgBox.setStyle("-fx-background-color: #090B10; -fx-background-radius: 8;");

            Label catLbl = new Label(item.category().toUpperCase());
            catLbl.setStyle("-fx-text-fill: #60A5FA; -fx-font-size: 11px; -fx-font-weight: bold;");

            Label nameLbl = new Label(item.name());
            nameLbl.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 15px; -fx-font-weight: bold;");
            nameLbl.setWrapText(true);

            Label priceLbl = new Label(item.price());
            priceLbl.getStyleClass().add("price-text");

            Button bidBtn = new Button("ĐẤU GIÁ NGAY");
            bidBtn.setMaxWidth(Double.MAX_VALUE);
            bidBtn.getStyleClass().add("primary-button");
            bidBtn.setOnAction(e -> openAuctionRoom(e, item));

            card.getChildren().addAll(imgBox, catLbl, nameLbl, priceLbl, bidBtn);
            auctionGrid.getChildren().add(card);
        }
    }

    @FXML
    public void openFeaturedAuction(ActionEvent event) {
        openAuctionRoom(event, items.get(1));
    }

    private void openAuctionRoom(ActionEvent event, MockItem item) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/N8/views/auctionroomview.fxml"));
            Parent roomRoot = loader.load();

            AuctionRoomController roomController = loader.getController();
            long numericPrice = Long.parseLong(item.price().replaceAll("[^0-9]", ""));
            roomController.setItemData(item.name(), item.category(), item.detail(), numericPrice, item.localImg(), item.fallbackUrl());

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(roomRoot));
            stage.setTitle("8BID - Phòng Đấu Giá Trực Tuyến");
            stage.centerOnScreen();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    @FXML
    public void handleSearch() {
        String kw = searchField.getText().trim().toLowerCase();
        renderCards(items.stream().filter(i -> i.name().toLowerCase().contains(kw)).toList());
    }

    @FXML
    public void handleFilter() {
        String selected = categoryFilterBox.getValue();
        if (selected == null || selected.equals("Tất cả danh mục")) {
            renderCards(items);
        } else {
            renderCards(items.stream().filter(i -> i.category().equalsIgnoreCase(selected)).toList());
        }
    }

    @FXML public void showExplore(ActionEvent e) { renderCards(items); }
    
    @FXML
    public void handleLogout(ActionEvent event) throws Exception {
        Parent loginRoot = FXMLLoader.load(getClass().getResource("/com/N8/views/loginview.fxml"));
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(loginRoot));
        stage.centerOnScreen();
    }
}