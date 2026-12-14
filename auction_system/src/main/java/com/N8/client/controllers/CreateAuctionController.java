package com.N8.client.controllers;

import com.N8.client.UserSession;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.net.URL;
import java.util.ResourceBundle;

public class CreateAuctionController implements Initializable {

    @FXML private Label userBadgeLabel;
    @FXML private TextField itemNameField;
    @FXML private ComboBox<String> categoryBox;
    @FXML private ComboBox<String> durationBox;
    @FXML private TextField startPriceField;
    @FXML private TextField stepPriceField;
    @FXML private TextArea descriptionArea;
    @FXML private Label feedbackLabel;
    @FXML private Label imagePlaceholderLabel;
    @FXML private ImageView previewImageView;
    @FXML private Label imagePathLabel;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        userBadgeLabel.setText(UserSession.getDisplayNameWithRole());
        categoryBox.getItems().addAll("Electronics", "Vehicle", "Art", "Luxury Watch", "Real Estate");
        categoryBox.setValue("Electronics");

        durationBox.getItems().addAll("15 Phút (Đấu giá nhanh)", "1 Giờ", "24 Giờ", "3 Ngày");
        durationBox.setValue("1 Giờ");
    }

    @FXML
    public void handleChooseImage(ActionEvent event) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Chọn hình ảnh sản phẩm");
        chooser.getExtensionFilters().add(
            new FileChooser.ExtensionFilter("Hình ảnh (*.png, *.jpg, *.jpeg)", "*.png", "*.jpg", "*.jpeg")
        );
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        File file = chooser.showOpenDialog(stage);
        if (file != null) {
            previewImageView.setImage(new Image(file.toURI().toString()));
            imagePlaceholderLabel.setVisible(false);
            imagePathLabel.setText("Đã chọn: " + file.getName());
        }
    }

    @FXML
    public void handleSubmitAuction() {
        String name = itemNameField.getText().trim();
        String startRaw = startPriceField.getText().trim().replaceAll("[^0-9]", "");
        String stepRaw = stepPriceField.getText().trim().replaceAll("[^0-9]", "");

        if (name.isEmpty() || startRaw.isEmpty() || stepRaw.isEmpty()) {
            feedbackLabel.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px;");
            feedbackLabel.setText("Vui lòng điền đầy đủ Tên sản phẩm, Giá khởi điểm và Bước giá.");
            return;
        }

        // Đẩy vào danh sách chờ duyệt của AdminController
        AdminController.addPendingItem(
            name,
            categoryBox.getValue(),
            UserSession.getCurrentUsername(),
            Long.parseLong(startRaw)
        );

        feedbackLabel.setStyle("-fx-text-fill: #4ADE80; -fx-font-size: 12px;");
        feedbackLabel.setText("Đã gửi \"" + name + "\" sang hàng chờ Admin phê duyệt!");
        handleResetFieldsOnly();
    }

    @FXML
    public void handleResetForm() {
        handleResetFieldsOnly();
        feedbackLabel.setText("");
    }

    private void handleResetFieldsOnly() {
        itemNameField.clear();
        startPriceField.clear();
        stepPriceField.clear();
        descriptionArea.clear();
        previewImageView.setImage(null);
        imagePlaceholderLabel.setVisible(true);
        imagePathLabel.setText("Chưa có tệp nào được chọn");
    }

    @FXML
    public void handleBackToHome(ActionEvent event) throws Exception {
        Parent root = FXMLLoader.load(getClass().getResource("/com/N8/views/homeview.fxml"));
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.centerOnScreen();
    }
}