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
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.net.URL;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ResourceBundle;

public class WalletController implements Initializable {

    @FXML private Label userBadgeLabel;
    @FXML private Label availableBalanceLabel;
    @FXML private Label lockedBalanceLabel;
    @FXML private TextField amountField;
    @FXML private ComboBox<String> paymentMethodBox;
    @FXML private Label statusLabel;
    @FXML private ListView<String> transactionList;

    private final NumberFormat vndFormat = NumberFormat.getInstance(Locale.of("vi", "VN"));
    private final DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        userBadgeLabel.setText(UserSession.getDisplayNameWithRole());
        paymentMethodBox.getItems().addAll(
            "Chuyển khoản Ngân hàng (VietQR 24/7)",
            "Thẻ Tín dụng Quốc tế (Visa / Mastercard)",
            "Ví điện tử MoMo / VNPay"
        );
        paymentMethodBox.setValue("Chuyển khoản Ngân hàng (VietQR 24/7)");

        transactionList.getItems().addAll(
            "[09:15:00] +0 đ — Cấp hạn mức khởi tạo tài khoản VIP",
            "[10:20:14] +500.000.000 đ — Nạp qua VietQR (Thành công)",
            "[10:22:05] -500.000.000 đ — Hoàn tất thanh toán phiên #AUC-009"
        );
        refreshBalance();
    }

    private void refreshBalance() {
        availableBalanceLabel.setText(vndFormat.format(UserSession.getWalletBalance()) + " đ");
    }

    @FXML public void handleQuick100M() { amountField.setText("100000000"); }
    @FXML public void handleQuick500M() { amountField.setText("500000000"); }
    @FXML public void handleQuick1B()   { amountField.setText("1000000000"); }

    @FXML
    public void handleDeposit() {
        try {
            long amount = Long.parseLong(amountField.getText().trim().replaceAll("[^0-9]", ""));
            if (amount < 100_000L) {
                setStatus("Số tiền nạp tối thiểu là 100.000 đ.", true);
                return;
            }
            UserSession.deposit(amount);
            refreshBalance();
            String time = LocalTime.now().format(timeFmt);
            transactionList.getItems().add(0, "[" + time + "] +" + vndFormat.format(amount) + " đ — Nạp tiền qua " + paymentMethodBox.getValue());
            setStatus("Nạp thành công +" + vndFormat.format(amount) + " đ vào ví!", false);
            amountField.clear();
        } catch (NumberFormatException ex) {
            setStatus("Vui lòng nhập số tiền hợp lệ.", true);
        }
    }

    @FXML
    public void handleWithdraw() {
        try {
            long amount = Long.parseLong(amountField.getText().trim().replaceAll("[^0-9]", ""));
            if (amount <= 0) {
                setStatus("Vui lòng nhập số tiền cần rút.", true);
                return;
            }
            if (!UserSession.withdraw(amount)) {
                setStatus("Số dư khả dụng không đủ để thực hiện lệnh rút này.", true);
                return;
            }
            refreshBalance();
            String time = LocalTime.now().format(timeFmt);
            transactionList.getItems().add(0, "[" + time + "] -" + vndFormat.format(amount) + " đ — Rút tiền về tài khoản ngân hàng");
            setStatus("Đã gửi yêu cầu rút -" + vndFormat.format(amount) + " đ thành công.", false);
            amountField.clear();
        } catch (NumberFormatException ex) {
            setStatus("Vui lòng nhập số tiền hợp lệ.", true);
        }
    }

    private void setStatus(String msg, boolean isError) {
        statusLabel.setStyle(isError ? "-fx-text-fill: #F87171; -fx-font-size: 12px;" : "-fx-text-fill: #4ADE80; -fx-font-size: 12px;");
        statusLabel.setText(msg);
    }

    @FXML
    public void handleBackToHome(ActionEvent event) throws Exception {
        Parent root = FXMLLoader.load(getClass().getResource("/com/N8/views/homeview.fxml"));
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.centerOnScreen();
    }
}