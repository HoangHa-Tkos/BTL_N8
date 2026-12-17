package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.enums.ItemType;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class CreateAuctionController extends Screen {
    @FXML private Label heading, firstLabel, secondLabel, product, basePrice;
    @FXML private StackPane preview;
    @FXML private VBox itemForm, auctionForm;
    @FXML private ComboBox<ItemType> category;
    @FXML private TextField name, first, second, startingPrice, deposit, step, startTime, endTime;
    @FXML private TextArea description;
    @FXML private DatePicker startDay, endDay;
    @FXML private ImageView thumbnail;
    @FXML private Label imageName, imageHint;
    @FXML private Button clearImage;
    private File imageFile;
    private Item item;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);

    @FXML private void initialize() {
        Ui.dateInput(startDay);
        Ui.dateInput(endDay);
    }

    @Override void enter(Object selection) {
        if (!ClientSessionContext.isSeller()) {
            show("home");
            return;
        }
        item = (Item) selection;
        Ui.visible(itemForm, item == null);
        Ui.visible(auctionForm, item != null);
        if (item == null) {
            heading.setText("Thêm sản phẩm");
            category.getItems().setAll(ItemType.values());
            category.setOnAction(event -> attributes());
            category.getSelectionModel().selectFirst();
            attributes();
        } else {
            heading.setText("Tạo phiên đấu giá");
            Ui.photo(preview, item);
            product.setText(item.getName());
            basePrice.setText("Giá khởi điểm: " + Ui.money(item.getStartingPrice()));
            LocalDateTime start = LocalDateTime.now().plusMinutes(10);
            startDay.setValue(start.toLocalDate());
            startTime.setText(TIME.format(start));
            endDay.setValue(start.plusHours(1).toLocalDate());
            endTime.setText(TIME.format(start.plusHours(1)));
        }
    }

    private void attributes() {
        first.clear();
        second.clear();
        firstLabel.setText(switch (category.getValue()) {
            case ART -> "Tác giả";
            case VEHICLE -> "Nhà sản xuất";
            case ELECTRONICS -> "Thương hiệu";
        });
        secondLabel.setText(category.getValue() == ItemType.ART ? "Chất liệu" : "Mẫu");
    }

    @FXML private void chooseImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Chọn ảnh sản phẩm");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Ảnh (PNG, JPG, JPEG, WebP)", "*.png", "*.jpg", "*.jpeg", "*.webp",
                "*.PNG", "*.JPG", "*.JPEG", "*.WEBP"));
        File selected = chooser.showOpenDialog(root.getScene().getWindow());
        if (selected != null) selectImage(selected);
    }

    private void selectImage(File file) {
        if (!file.isFile() || !file.canRead() || !file.getName().matches("(?i).+\\.(png|jpe?g|webp)")) {
            error("Hãy chọn một tệp PNG, JPG, JPEG hoặc WebP có thể đọc được.");
            return;
        }
        message("");
        imageFile = file;
        imageName.setText(file.getName());
        clearImage.setDisable(false);
        Ui.loadPhoto(thumbnail, imageHint, file.toURI().toASCIIString(), 304, 216);
    }

    @FXML private void removeImage() {
        imageFile = null;
        imageName.setText("Chưa chọn tệp");
        clearImage.setDisable(true);
        thumbnail.setImage(null);
        imageHint.setText("Chưa có ảnh");
        imageHint.setVisible(true);
        message("");
    }

    @FXML private void createItem() {
        if (!ClientSessionContext.isSeller() || item != null) return;
        long price = Ui.amount(startingPrice);
        long hold = Ui.amount(deposit);
        String title = name.getText().strip();
        String details = description.getText().strip();
        String type = category.getValue().name();
        String one = first.getText().strip();
        String two = second.getText().strip();
        if (title.isEmpty() || details.isEmpty() || one.isEmpty() || two.isEmpty()) {
            error("Vui lòng điền tên, mô tả và các thuộc tính sản phẩm.");
        } else if (price <= 0 || hold > price || hold <= 0) {
            error("Tiền cọc phải lớn hơn 0 và không vượt quá giá khởi điểm.");
        } else if (imageFile != null && (!imageFile.isFile() || !imageFile.canRead())) {
            error("Không tìm thấy ảnh đã chọn. Vui lòng chọn lại hoặc bỏ ảnh.");
        } else {
            String url = imageFile == null ? "" : imageFile.toURI().toASCIIString();
            run(() -> data(socket.sendCreateItem(type, title, details, price, hold, url, one, two), Item.class),
                    added -> show("myitems", "Đã thêm " + added.getName() + " vào kho."));
        }
    }

    @FXML private void createAuction() {
        if (!ClientSessionContext.isSeller() || item == null || item.getStatus() != ItemStatus.AVAILABLE) return;
        Ui.commitDatePicker(startDay);
        Ui.commitDatePicker(endDay);
        if (startDay.getValue() == null || endDay.getValue() == null) {
            error("Nhập ngày bắt đầu và kết thúc hợp lệ theo định dạng dd/MM/yyyy.");
            return;
        }
        long increment = Ui.amount(step);
        if (increment <= 0) {
            error("Nhập bước giá nguyên dương.");
            return;
        }
        try {
            LocalDateTime start = startDay.getValue().atTime(LocalTime.parse(startTime.getText(), TIME));
            LocalDateTime end = endDay.getValue().atTime(LocalTime.parse(endTime.getText(), TIME));
            if (!start.isAfter(LocalDateTime.now()) || !end.isAfter(start)) {
                error("Chọn thời gian bắt đầu trong tương lai và kết thúc sau khi bắt đầu.");
                return;
            }
            run(() -> data(socket.sendCreateAuction(item.getId(), increment, start, end), Auction.class),
                    created -> show("myitems", "Đã tạo phiên cho " + created.getItem().getName()));
        } catch (DateTimeParseException ex) {
            error("Nhập giờ theo định dạng HH:mm, ví dụ 14:30.");
        }
    }

    @FXML private void back() { show("myitems"); }
}
