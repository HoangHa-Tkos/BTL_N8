package com.N8.client.controllers;

import com.N8.client.UserSession;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.stage.Stage;

import java.net.URL;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.ResourceBundle;

public class AdminController implements Initializable {

    @FXML private Label userBadgeLabel;
    @FXML private Label pendingCountLabel;
    @FXML private Label approvedCountLabel;
    @FXML private ListView<String> pendingListView;
    @FXML private Label adminFeedbackLabel;

    private static final NumberFormat vndFormat = NumberFormat.getInstance(Locale.of("vi", "VN"));
    private static final ObservableList<String> pendingItems = FXCollections.observableArrayList(
        "[PENDING] Đồng hồ Richard Mille RM 11-03 | Danh mục: Luxury Watch | Người đăng: MinhQuan_VIP | Khởi điểm: 6.200.000.000 đ",
        "[PENDING] Mercedes-AMG G63 Edition 1 | Danh mục: Vehicle | Người đăng: AutoLuxuryHN | Khởi điểm: 11.500.000.000 đ",
        "[PENDING] Tượng đồng cổ Thời Lý | Danh mục: Art | Người đăng: BaoTangTuNhan | Khởi điểm: 950.000.000 đ"
    );
    private static int approvedCount = 12;

    public static void addPendingItem(String name, String category, String seller, long startPrice) {
        pendingItems.add(0, "[PENDING] " + name + " | Danh mục: " + category + " | Người đăng: " + seller + " | Khởi điểm: " + vndFormat.format(startPrice) + " đ");
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        userBadgeLabel.setText(UserSession.getDisplayNameWithRole());
        pendingListView.setItems(pendingItems);
        updateCounters();
    }

    private void updateCounters() {
        pendingCountLabel.setText(String.valueOf(pendingItems.size()));
        approvedCountLabel.setText(String.valueOf(approvedCount));
    }

    @FXML
    public void handleApproveSelected() {
        int idx = pendingListView.getSelectionModel().getSelectedIndex();
        if (idx < 0) {
            adminFeedbackLabel.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px;");
            adminFeedbackLabel.setText("Vui lòng chọn một phiên trong danh sách trước khi duyệt.");
            return;
        }
        String item = pendingItems.remove(idx);
        approvedCount++;
        updateCounters();
        adminFeedbackLabel.setStyle("-fx-text-fill: #4ADE80; -fx-font-size: 12px;");
        adminFeedbackLabel.setText("Đã phê duyệt và mở sàn cho phiên: " + item.replace("[PENDING] ", ""));
    }

    @FXML
    public void handleRejectSelected() {
        int idx = pendingListView.getSelectionModel().getSelectedIndex();
        if (idx < 0) {
            adminFeedbackLabel.setStyle("-fx-text-fill: #F87171; -fx-font-size: 12px;");
            adminFeedbackLabel.setText("Vui lòng chọn một phiên trong danh sách để từ chối.");
            return;
        }
        String item = pendingItems.remove(idx);
        updateCounters();
        adminFeedbackLabel.setStyle("-fx-text-fill: #FBBF24; -fx-font-size: 12px;");
        adminFeedbackLabel.setText("Đã từ chối yêu cầu đăng phiên: " + item.replace("[PENDING] ", ""));
    }

    @FXML
    public void handleBackToHome(ActionEvent event) throws Exception {
        Parent root = FXMLLoader.load(getClass().getResource("/com/N8/views/homeview.fxml"));
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.centerOnScreen();
    }
}