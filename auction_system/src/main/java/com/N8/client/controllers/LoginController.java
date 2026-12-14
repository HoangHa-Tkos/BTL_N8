package com.N8.client.controllers;

import com.N8.client.UserSession;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.Map;

public class LoginController {

    @FXML private Button loginTabBtn;
    @FXML private Button registerTabBtn;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private HBox loginOptionsBox;
    @FXML private CheckBox rememberCheck;
    @FXML private Button submitBtn;
    @FXML private Label errorLabel;

    private boolean isRegisterMode = false;

    private static final Map<String, String> MOCK_USERS = new HashMap<>(Map.of(
        "khanh", "123456",
        "admin", "admin123",
        "seller", "123456"
    ));

    @FXML
    public void switchToLogin(ActionEvent event) {
        isRegisterMode = false;
        loginTabBtn.getStyleClass().setAll("tab-btn-active");
        registerTabBtn.getStyleClass().setAll("tab-btn-inactive");

        confirmPasswordField.setVisible(false);
        confirmPasswordField.setManaged(false);
        confirmPasswordField.clear();

        loginOptionsBox.setVisible(true);
        loginOptionsBox.setManaged(true);

        submitBtn.setText("ĐĂNG NHẬP");
    }

    @FXML
    public void switchToRegister(ActionEvent event) {
        isRegisterMode = true;
        registerTabBtn.getStyleClass().setAll("tab-btn-active");
        loginTabBtn.getStyleClass().setAll("tab-btn-inactive");

        confirmPasswordField.setVisible(true);
        confirmPasswordField.setManaged(true);

        loginOptionsBox.setVisible(false);
        loginOptionsBox.setManaged(false);

        submitBtn.setText("ĐĂNG KÝ");
        errorLabel.setText("");
    }

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = usernameField.getText().trim();
        String password = passwordField.getText().trim();

        if (username.isEmpty() || password.isEmpty()) {
            showFeedback("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!", true);
            return;
        }

        if (isRegisterMode) {
            String confirmPass = confirmPasswordField.getText().trim();
            if (confirmPass.isEmpty()) {
                showFeedback("Vui lòng nhập lại mật khẩu để xác nhận!", true);
                return;
            }
            if (!password.equals(confirmPass)) {
                showFeedback("Mật khẩu nhập lại không khớp!", true);
                return;
            }
            if (MOCK_USERS.containsKey(username.toLowerCase())) {
                showFeedback("Tên đăng nhập này đã tồn tại!", true);
                return;
            }

            MOCK_USERS.put(username.toLowerCase(), password);
            passwordField.clear();
            switchToLogin(event);
            showFeedback("Đăng ký thành công! Vui lòng đăng nhập tài khoản vừa tạo.", false);
            return;
        }

        String storedPass = MOCK_USERS.get(username.toLowerCase());
        if (storedPass == null || !storedPass.equals(password)) {
            showFeedback("Sai tên đăng nhập hoặc mật khẩu!", true);
            return;
        }

        UserSession.setCurrentUsername(username);

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/N8/views/homeview.fxml"));
            Parent homeRoot = loader.load();

            HomeController homeController = loader.getController();
            homeController.setCurrentUser(username);

            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(homeRoot));
            stage.setTitle("8BID PRESTIGE - Sàn Đấu Giá Trực Tuyến");
            stage.centerOnScreen();
        } catch (Exception e) {
            e.printStackTrace();
            showFeedback("Lỗi tải màn hình trang chủ (homeview.fxml)!", true);
        }
    }

    private void showFeedback(String message, boolean isError) {
        errorLabel.setStyle(isError
            ? "-fx-text-fill: #FF6B6B; -fx-font-size: 12px;"
            : "-fx-text-fill: #4ADE80; -fx-font-size: 12px;");
        errorLabel.setText(message);
    }
}