package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.*;
import com.N8.domain.entity.user.User;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.enums.ItemType;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

final class Ui {
    private static final NumberFormat VND = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
    private static final StringConverter<LocalDate> DATE_CONVERTER = new StringConverter<>() {
        private final DateTimeFormatter display = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        private final DateTimeFormatter input = DateTimeFormatter.ofPattern("d/M/uuuu")
                .withResolverStyle(ResolverStyle.STRICT);

        @Override public String toString(LocalDate date) {
            return date == null ? "" : display.format(date);
        }

        @Override public LocalDate fromString(String text) {
            if (text == null || text.isBlank()) return null;
            String value = text.strip();
            if (!value.matches("\\d{1,2}/\\d{1,2}/\\d{4}")) return null;
            try {
                LocalDate date = LocalDate.parse(value, input);
                return date.getYear() > 0 ? date : null;
            } catch (DateTimeParseException invalid) {
                return null;
            }
        }
    };

    private Ui() {}

    static void visible(Node node, boolean show) {
        node.setManaged(show);
        node.setVisible(show);
    }

    static String money(long amount) {
        return VND.format(amount) + " ₫";
    }

    static <T> TableCell<T, Long> moneyCell() {
        return new TableCell<>() {
            @Override protected void updateItem(Long value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : money(value));
            }
        };
    }

    static void dateInput(DatePicker picker) {
        picker.setConverter(DATE_CONVERTER);
        TextField editor = picker.getEditor();
        editor.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused) commitDatePicker(picker);
        });

        // JavaFX can target either the editor or the picker. Leave calendar keys alone.
        EventHandler<KeyEvent> enter = event -> {
            if (event.getCode() == KeyCode.ENTER && !picker.isShowing()) {
                event.consume();
                commitDatePicker(picker);
            }
        };
        editor.addEventFilter(KeyEvent.KEY_PRESSED, enter);
        picker.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getTarget() == picker) enter.handle(event);
        });
    }

    static void commitDatePicker(DatePicker picker) {
        TextField editor = picker.getEditor();
        StringConverter<LocalDate> converter = picker.getConverter();
        String text = editor.getText();
        LocalDate parsed = converter.fromString(text == null ? "" : text.trim());
        picker.setValue(parsed);
        editor.setText(converter.toString(parsed));
        picker.commitValue();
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

    static String displayName(User user) {
        if (user == null || user.getUserName() == null || user.getUserName().isBlank()) return "—";
        return user.getUserName();
    }

    static boolean running(Auction auction, LocalDateTime now) {
        // getStatus() can change the status of the deserialized auction on the client.
        return auction.getAucionStatus() == AuctionStatus.RUNNING
                && !now.isBefore(auction.getStartTime()) && now.isBefore(auction.getEndTime());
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
        label.setWrapText(true);
        label.setMinWidth(0);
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

    static String defaultImage(ItemType type) {
        return "/com/N8/views/images/" + switch (type) {
            case ART -> "painting.jpg";
            case VEHICLE -> "porsche911.jpg";
            case ELECTRONICS -> "laptopasus.jpg";
        };
    }

    static void photo(StackPane frame, Item item) {
        Label unavailable = label("Chưa có ảnh", "muted");
        ImageView view = new ImageView();
        view.setPreserveRatio(true);
        view.fitHeightProperty().bind(frame.heightProperty());
        view.fitWidthProperty().bind(frame.widthProperty());
        frame.getChildren().setAll(view, unavailable);
        loadPhoto(view, unavailable, item, 980, 720);
    }

    static void loadPhoto(ImageView view, Label hint, Item item, int width, int height) {
        view.setImage(null);
        hint.setVisible(true);
        hint.setText("Chưa có ảnh");
        String path = item.getImageURL();
        if (path == null || path.isBlank()) {
            path = switch (item) {
                case Art art -> defaultImage(ItemType.ART);
                case Vehicle vehicle -> defaultImage(ItemType.VEHICLE);
                case Electronics electronics -> defaultImage(ItemType.ELECTRONICS);
                default -> null;
            };
        }
        if (path == null) return;
        String url = path.startsWith("/com/N8/views/images/") ? path.substring(1) : path;
        hint.setText("Đang tải ảnh…");
        try {
            Image image = new Image(url, width, height, true, true, true);
            view.setImage(image);
            Runnable finish = () -> {
                if (view.getImage() != image) return;
                if (!image.isError()) {
                    hint.setVisible(false);
                } else if (url.startsWith("file:/") && url.toLowerCase(Locale.ROOT).endsWith(".webp")) {
                    WebpPreview.load(url, width, height, preview -> {
                        if (view.getImage() != image) return;
                        if (preview == null) {
                            hint.setText("Không thể xem ảnh WebP trên máy này");
                        } else {
                            view.setImage(preview);
                            hint.setVisible(false);
                        }
                    });
                } else {
                    hint.setText("Ảnh không khả dụng");
                }
            };
            if (image.getProgress() == 1) finish.run();
            else image.progressProperty().addListener((observable, old, progress) -> {
                if (progress.doubleValue() == 1) finish.run();
            });
        } catch (IllegalArgumentException invalidUrl) {
            hint.setText("Ảnh không khả dụng");
        }
    }

    static void setupGrid(GridPane grid) {
        grid.widthProperty().addListener((observable, previous, width) -> {
            if (columns(width.doubleValue()) != grid.getColumnConstraints().size()) arrange(grid);
        });
    }

    private static int columns(double width) {
        return width >= 810 ? 3 : width >= 530 ? 2 : 1;
    }

    static void arrange(GridPane grid) {
        int count = columns(grid.getWidth());
        grid.getColumnConstraints().clear();
        for (int i = 0; i < count; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / count);
            grid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < grid.getChildren().size(); i++) {
            GridPane.setConstraints(grid.getChildren().get(i), i % count, i / count);
        }
        visible(grid, !grid.getChildren().isEmpty());
    }

    static VBox card(Item item, Runnable details, Node... fields) {
        // Let the grid measure a 4:3 frame before laying out the row.
        StackPane image = new StackPane() {
            @Override public Orientation getContentBias() { return Orientation.HORIZONTAL; }
            @Override protected double computePrefHeight(double width) {
                return width < 0 ? 180 : width * 0.75;
            }
        };
        image.getStyleClass().add("photo");
        image.setMinWidth(0);
        image.setPrefWidth(0);
        image.setMinHeight(Region.USE_PREF_SIZE);
        image.setMaxHeight(Region.USE_PREF_SIZE);
        photo(image, item);

        Button title = button(item.getName(), "link", details);
        title.getStyleClass().add("card-title");
        title.setOnMouseClicked(MouseEvent::consume);
        title.setWrapText(true);
        title.setMinWidth(0);
        title.setMaxWidth(Double.MAX_VALUE);
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox info = new VBox(7, title, spacer);
        info.getChildren().addAll(fields);
        info.getStyleClass().add("card-info");
        VBox.setVgrow(info, Priority.ALWAYS);
        VBox body = new VBox(image, info);
        body.setMinWidth(0);
        body.getStyleClass().add("product-card");
        body.setOnMouseClicked(event -> {
            if (event.isStillSincePress() && event.getButton() == MouseButton.PRIMARY) details.run();
        });
        return body;
    }

    static VBox itemCard(Item item, Runnable details, Button... actions) {
        boolean seller = ClientSessionContext.isSeller();
        Label status = label(status(item.getStatus()), "badge");
        Label caption = label(seller ? "Giá khởi điểm" : "Giá cuối cùng", "muted");
        Label amount = label(money(seller ? item.getStartingPrice() : item.getFinalPrice()), "price");
        Label sellerName = label("Người bán: " + displayName(item.getSeller()), "muted");
        VBox card = card(item, details, seller ? status : sellerName, new Separator(), caption, amount);
        if (!seller && item.getStatus() == ItemStatus.PENDING_PAYMENT) {
            VBox.setMargin(status, new Insets(0, 16, 10, 16));
            card.getChildren().add(status);
        }
        if (actions.length > 0) {
            HBox buttons = new HBox(8, actions);
            buttons.getStyleClass().add("card-actions");
            for (Button button : actions) {
                button.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(button, Priority.ALWAYS);
            }
            buttons.setOnMouseClicked(MouseEvent::consume);
            card.getChildren().add(buttons);
        }
        return card;
    }
}
