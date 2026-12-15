package com.N8.client.controllers;

import com.N8.domain.entity.user.*;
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
    @FXML private Label intro, heading, subtitle, hint;
    @FXML private Button submit, toggle;
    @FXML private VBox personal, registration;
    private boolean registering;

    @FXML private void initialize() {
        displayForm(false);
    }

    @FXML private void toggleForm() {
        displayForm(!registering);
    }

    private void displayForm(boolean register) {
        registering = register;
        Ui.visible(personal, register);
        Ui.visible(registration, register);
        password.clear();
        confirmPassword.clear();
        message("");
        intro.setText(register ? "Đăng ký để tham gia đấu giá hoặc mở phiên bán hàng trên 8XBID."
                : "Nền tảng đấu giá trực tuyến minh bạch, an toàn và bảo mật cho mọi phiên giao dịch.");
        heading.setText(register ? "Tạo tài khoản mới" : "Đăng nhập");
        subtitle.setText(register ? "Tên đăng nhập từ 7 đến 20 ký tự, không có khoảng trắng."
                : "Đăng nhập để truy cập hệ thống đấu giá 8XBID");
        password.setPromptText(register ? "7–15 ký tự, có chữ hoa và chữ thường" : "Nhập mật khẩu");
        submit.setText(register ? "Tạo tài khoản" : "Đăng nhập");
        hint.setText(register ? "Đã có tài khoản?" : "Bạn chưa có tài khoản?");
        toggle.setText(register ? "Đăng nhập" : "Đăng ký ngay");
    }

    @FXML private void submitForm() {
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
        LocalDate birth = dob.getValue();
        if (!name.matches("(?U)^\\S{7,20}$")) {
            error("Tên đăng nhập phải có 7–20 ký tự và không có khoảng trắng.");
        } else if (!secret.matches("^(?=.*[a-z])(?=.*[A-Z]).{7,15}$")) {
            error("Mật khẩu cần 7–15 ký tự, có cả chữ hoa và chữ thường.");
        } else if (!secret.equals(confirmPassword.getText())) {
            error("Mật khẩu xác nhận chưa khớp.");
        } else if (mail.isBlank() || location.isBlank() || !(bidder.isSelected() || seller.isSelected())) {
            error("Vui lòng điền email, địa chỉ và chọn vai trò.");
        } else if (!number.matches("^0\\d{9}$")) {
            error("Số điện thoại cần đúng 10 chữ số, bắt đầu bằng 0.");
        } else if (birth == null || Period.between(birth, LocalDate.now()).getYears() <= 16) {
            error("Người đăng ký phải trên 16 tuổi.");
        } else {
            String role = bidder.isSelected() ? "bidder" : "seller";
            run(() -> requireSuccess(socket.sendRegister(name, mail, secret, number, location, birth, role)), result -> {
                displayForm(false);
                message(result.getMessage());
                password.requestFocus();
            });
        }
    }
}
