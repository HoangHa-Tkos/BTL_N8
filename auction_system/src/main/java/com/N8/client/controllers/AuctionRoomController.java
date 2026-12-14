package com.N8.client.controllers;

import com.N8.client.UserSession;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.net.URL;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ResourceBundle;

public class AuctionRoomController implements Initializable {

    @FXML private Label roomHeaderLabel;
    @FXML private Label walletBalanceLabel;
    @FXML private Label categoryBadgeLabel;
    @FXML private Label sellerLabel;
    @FXML private ImageView itemImageView;
    @FXML private Label itemNameLabel;
    @FXML private Label itemDescLabel;
    @FXML private Label statusBadgeLabel;
    @FXML private Label countdownLabel;
    @FXML private Label currentPriceLabel;
    @FXML private Label highestBidderLabel;
    @FXML private TextField bidAmountField;
    @FXML private Button placeBidBtn;
    @FXML private CheckBox autoBidCheck;
    @FXML private TextField maxAutoBidField;
    @FXML private Label bidFeedbackLabel;
    @FXML private LineChart<String, Number> priceChart;
    @FXML private ListView<String> bidHistoryList;

    private long currentPrice = 2_450_000_000L;
    private final long minStep = 50_000_000L;
    private int remainingSeconds = 180;
    private Timeline timer;
    private final XYChart.Series<String, Number> priceSeries = new XYChart.Series<>();
    private final NumberFormat vndFormat = NumberFormat.getInstance(Locale.of("vi", "VN"));
    private final DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        if (walletBalanceLabel != null) {
            walletBalanceLabel.setText(formatVND(UserSession.getWalletBalance()));
        }

        priceChart.getData().add(priceSeries);
        addChartPoint("21:00:00", 2100);
        addChartPoint("21:05:12", 2250);
        addChartPoint("21:10:45", 2450);

        bidHistoryList.getItems().addAll(
            "[21:10:45] MinhAnh_HN — 2.450.000.000 đ",
            "[21:05:12] TuanKiet99 — 2.250.000.000 đ",
            "[21:00:00] GiaBao_SG — 2.100.000.000 đ"
        );
        updatePriceDisplay();
        startCountdown();
    }

    public void setItemData(String name, String category, String detail, long initialPrice, String localImg, String fallbackUrl) {
        itemNameLabel.setText(name);
        categoryBadgeLabel.setText(category.toUpperCase());
        itemDescLabel.setText(detail);
        this.currentPrice = initialPrice;
        updatePriceDisplay();
        if (itemImageView != null) {
            itemImageView.setImage(HomeController.loadProductImage(localImg, fallbackUrl));
        }
    }

    private void startCountdown() {
        timer = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (remainingSeconds > 0) {
                remainingSeconds--;
                int hrs = remainingSeconds / 3600;
                int mins = (remainingSeconds % 3600) / 60;
                int secs = remainingSeconds % 60;
                countdownLabel.setText(String.format("%02d:%02d:%02d", hrs, mins, secs));
            } else {
                timer.stop();
                statusBadgeLabel.setText("■ ĐÃ KẾT THÚC");
                placeBidBtn.setDisable(true);
                showBidFeedback("Phiên đấu giá đã đóng! Người thắng: " + highestBidderLabel.getText(), false);
            }
        }));
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
    }

    @FXML public void handleQuickBid50M(ActionEvent e)  { bidAmountField.setText(String.valueOf(currentPrice + 50_000_000L)); }
    @FXML public void handleQuickBid100M(ActionEvent e) { bidAmountField.setText(String.valueOf(currentPrice + 100_000_000L)); }
    @FXML public void handleQuickBid500M(ActionEvent e) { bidAmountField.setText(String.valueOf(currentPrice + 500_000_000L)); }

    @FXML
    public void handlePlaceBid() {
        String rawInput = bidAmountField.getText().trim().replaceAll("[^0-9]", "");
        if (rawInput.isEmpty()) {
            showBidFeedback("Vui lòng nhập mức giá muốn đặt.", true);
            return;
        }

        long bidAmount;
        try {
            bidAmount = Long.parseLong(rawInput);
        } catch (NumberFormatException ex) {
            showBidFeedback("Mức giá nhập vào không hợp lệ.", true);
            return;
        }

        long minValidBid = this.currentPrice + this.minStep;
        if (bidAmount < minValidBid) {
            showBidFeedback("Giá đặt phải lớn hơn hoặc bằng " + formatVND(minValidBid), true);
            return;
        }

        long currentBalance = UserSession.getWalletBalance();
        if (currentBalance < bidAmount) {
            showBidFeedback("Số dư ví không đủ (" + formatVND(currentBalance) + "). Vui lòng vào Ví để nạp thêm!", true);
            return;
        }

        applyNewBid(UserSession.getCurrentUsername(), bidAmount);
        bidAmountField.clear();
    }

    private void applyNewBid(String bidderName, long newAmount) {
        currentPrice = newAmount;
        highestBidderLabel.setText("Người dẫn đầu: " + bidderName);
        updatePriceDisplay();

        String now = LocalTime.now().format(timeFmt);
        bidHistoryList.getItems().add(0, "[" + now + "] " + bidderName + " — " + formatVND(newAmount));
        addChartPoint(now, newAmount / 1_000_000.0);

        if (remainingSeconds <= 15) {
            remainingSeconds += 30;
            showBidFeedback("Anti-sniping kích hoạt! Đã gia hạn thêm +30 giây.", false);
        } else {
            showBidFeedback("Đặt giá thành công: " + formatVND(newAmount) + "!", false);
        }
    }

    private void showBidFeedback(String message, boolean isError) {
        if (bidFeedbackLabel != null) {
            bidFeedbackLabel.setStyle(isError
                    ? "-fx-text-fill: #F87171; -fx-font-size: 12px; -fx-font-weight: bold;"
                    : "-fx-text-fill: #4ADE80; -fx-font-size: 12px; -fx-font-weight: bold;");
            bidFeedbackLabel.setText(message);
        }
    }

    private void addChartPoint(String time, double millions) {
        priceSeries.getData().add(new XYChart.Data<>(time, millions));
    }

    private void updatePriceDisplay() {
        currentPriceLabel.setText(formatVND(currentPrice));
    }

    private String formatVND(long amount) {
        return vndFormat.format(amount) + " đ";
    }

    @FXML
    public void handleBackToHome(ActionEvent event) throws Exception {
        if (timer != null) timer.stop();
        Parent homeRoot = FXMLLoader.load(getClass().getResource("/com/N8/views/homeview.fxml"));
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(homeRoot));
        stage.centerOnScreen();
    }
}