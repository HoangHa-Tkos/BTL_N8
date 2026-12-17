package com.N8.client.controllers;

import com.N8.domain.entity.user.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.Period;

public class LoginController extends Screen {
    @FXML private TextField username, email, phone, address;
    @FXML private PasswordField password, confirmPassword;
    @FXML private DatePicker dob;
    @FXML private RadioButton bidder, seller;
    @FXML private Label heading, subtitle, hint;
    @FXML private Button submit, toggle;
    @FXML private VBox form, emailBox, confirmBox, personal, registration;
    private boolean registering;

    @FXML private void initialize() {
        Ui.dateInput(dob);
        feedback.textProperty().addListener((observable, previous, text) -> {
            if (text == null || text.isBlank()) return;
            Platform.runLater(() -> {
                if (feedback.isVisible() && root instanceof ScrollPane page) {
                    page.setVvalue(page.getVmax());
                }
            });
        });
        displayForm(false);
    }

    @Override void enter(Object selection) {
        if (selection instanceof String notice && !notice.isBlank()) {
            error(notice);
        }
    }

    @FXML private void toggleForm() {
        displayForm(!registering);
    }

    private void displayForm(boolean register) {
        registering = register;
        form.setSpacing(register ? 10 : 18);
        Ui.visible(emailBox, register);
        Ui.visible(confirmBox, register);
        Ui.visible(personal, register);
        Ui.visible(registration, register);
        password.clear();
        confirmPassword.clear();
        message("");
        heading.setText(register ? "Tạo tài khoản mới" : "Đăng nhập");
        subtitle.setText(register ? "Tên đăng nhập từ 7 đến 20 ký tự, không có khoảng trắng."
                : "Đăng nhập để truy cập hệ thống đấu giá 8XBID");
        password.setPromptText(register ? "7–15 ký tự, hoa và thường" : "Nhập mật khẩu");
        submit.setText(register ? "Tạo tài khoản" : "Đăng nhập");
        hint.setText(register ? "Đã có tài khoản?" : "Bạn chưa có tài khoản?");
        toggle.setText(register ? "Đăng nhập" : "Đăng ký ngay");
    }

    @FXML private void submitForm() {
        try {
            submitCredentials();
        } catch (Throwable t) {
            root.setDisable(false);
            t.printStackTrace();
            error("Không thể xử lý biểu mẫu. Vui lòng kiểm tra thông tin và thử lại.");
        }
    }

    private void submitCredentials() {
        String name = username.getText();
        String secret = password.getText();
        if (name.isBlank() || secret.isBlank()) {
            error("Vui lòng nhập tên đăng nhập và mật khẩu.");
            return;
        }
        if (!registering) {
            run(() -> data(socket.sendLogin(name, secret), User.class), user -> {
                if (!(user instanceof Bidder || user instanceof Seller || user instanceof Admin)) {
                    error("Vai trò tài khoản không hợp lệ.");
                    return;
                }
                ClientSessionContext.login(user);
                password.clear();
                show("home");
            });
            return;
        }

        String mail = email.getText().strip();
        String number = phone.getText();
        String location = address.getText().strip();
        Ui.commitDatePicker(dob);
        LocalDate birth = dob.getValue();
        if (!name.matches("(?U)^\\S{7,20}$")) {
            error("Tên đăng nhập phải có 7–20 ký tự và không có khoảng trắng.");
        } else if (!secret.matches("^(?=.*[a-z])(?=.*[A-Z]).{7,15}$")) {
            error("Mật khẩu cần 7–15 ký tự, có cả chữ hoa và chữ thường.");
        } else if (!secret.equals(confirmPassword.getText())) {
            error("Mật khẩu xác nhận chưa khớp.");
        } else if (!mail.matches("[^\\s@.]+(?:\\.[^\\s@.]+)*@[^\\s@.]+(?:\\.[^\\s@.]+)+")) {
            error("Email không hợp lệ. Hãy nhập địa chỉ dạng ten@example.com");
        } else if (location.isBlank() || !(bidder.isSelected() || seller.isSelected())) {
            error("Vui lòng nhập địa chỉ và chọn vai trò.");
        } else if (!number.matches("^0\\d{9}$")) {
            error("Số điện thoại cần đúng 10 chữ số, bắt đầu bằng 0.");
        } else if (birth == null) {
            error("Nhập ngày sinh hợp lệ theo định dạng dd/MM/yyyy.");
        } else if (Period.between(birth, LocalDate.now()).getYears() <= 16) {
            error("Người đăng ký phải trên 16 tuổi.");
        } else {
            String role = bidder.isSelected() ? "bidder" : "seller";
            run(() -> requireSuccess(socket.sendRegister(name, mail, secret, number, location, birth, role)), result -> {
                displayForm(false);
                String notice = result.getMessage();
                message(notice == null || notice.isBlank() ? "Tạo tài khoản thành công. Vui lòng đăng nhập." : notice);
                password.requestFocus();
            });
        }
    }
}
