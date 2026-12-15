package com.N8.client.controllers;

import com.N8.domain.entity.item.Item;
import com.N8.domain.enums.ItemStatus;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;

final class Ui {
    private static final NumberFormat VND = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));

    private Ui() {}

    static void visible(Node node, boolean show) {
        node.setManaged(show);
        node.setVisible(show);
    }

    static String money(long amount) {
        return VND.format(amount) + " ₫";
    }

    static void numeric(TextField field) {
        field.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().matches("[0-9]{0,19}") ? change : null));
    }

    static long amount(TextField field) {
        String input = field.getText().strip();
        if (!input.matches("[0-9]+")) return 0;
        try {
            return Long.parseLong(input);
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    static String remaining(LocalDateTime end) {
        Duration time = Duration.between(LocalDateTime.now(), end);
        if (time.isNegative() || time.isZero()) return "00g : 00p : 00s";
        return "%02dg : %02dp : %02ds".formatted(time.toHours(), time.toMinutesPart(), time.toSecondsPart());
    }

    static String status(ItemStatus state) {
        return switch (state) {
            case AVAILABLE -> "Sẵn sàng";
            case IN_AUCTION -> "Đang đấu giá";
            case PENDING_PAYMENT -> "Chờ thanh toán";
            case SOLD -> "Đã bán";
        };
    }

    static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    static Button button(String text, String style, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(style);
        button.setOnAction(event -> action.run());
        return button;
    }

    static boolean confirm(String question) {
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.CANCEL);
        dialog.setHeaderText(null);
        dialog.setTitle("Xác nhận");
        Stage stage = (Stage) dialog.getDialogPane().getScene().getWindow();
        stage.getIcons().setAll(new Image(Ui.class.getResource("/com/N8/views/images/LogoUET.png").toExternalForm()));
        return dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.YES;
    }

    static void photo(StackPane frame, Item item) {
        Label unavailable = label("Chưa có ảnh", "muted");
        frame.getChildren().setAll(unavailable);
        String url = item.getImageURL();
        if (url == null || url.isBlank()) return;
        try {
            Image image = new Image(url, 980, 720, true, true, true);
            ImageView view = new ImageView(image);
            view.setPreserveRatio(true);
            view.fitHeightProperty().bind(frame.heightProperty());
            view.fitWidthProperty().bind(frame.widthProperty());
            frame.getChildren().add(view);
            unavailable.visibleProperty().bind(image.errorProperty().or(image.progressProperty().lessThan(1)));
        } catch (IllegalArgumentException invalidUrl) {
            unavailable.setText("Ảnh không khả dụng");
        }
    }

    static HBox itemRow(Item item, long price, Runnable details) {
        StackPane image = new StackPane();
        image.getStyleClass().add("photo");
        image.setMinSize(100, 80);
        image.setPrefSize(100, 80);
        image.setMaxSize(100, 80);
        photo(image, item);
        Button title = button(item.getName(), "link", details);
        VBox info = new VBox(6, title, label(money(price), "price"), label(status(item.getStatus()), "muted"));
        info.setMinWidth(0);
        HBox.setHgrow(info, Priority.ALWAYS);
        HBox row = new HBox(16, image, info);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("panel");
        return row;
    }
}
