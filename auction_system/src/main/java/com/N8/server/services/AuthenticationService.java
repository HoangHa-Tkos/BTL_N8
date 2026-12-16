
package com.N8.server.services;

import com.N8.domain.entity.user.User;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.result.AuctionResult;

import com.N8.server.repositories.UserRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.SellerRepository;


import java.sql.SQLException;
import java.util.Objects;
import java.time.LocalDate;

public class AuthenticationService {
    // Quản lý các tài khoản đang đăng nhập và hoạt động đấu giá.
    private final AuctionManager auctionManager;

    // Khởi tạo AuthenticationService.
    // AuctionManager sử dụng Singleton nên toàn hệ thống
    // cùng truy cập một đối tượng quản lý.
    public AuthenticationService() {
        this.auctionManager = AuctionManager.getInstance();
    }


    // Kiểm tra một username hoặc email đã tồn tại trong Database chưa.
    public AuctionResult checkAccountExists(String usernameOrEmail) {
        if (usernameOrEmail == null || usernameOrEmail.isBlank()) {
            return new AuctionResult(false, "Username hoặc email không được để trống", null);
        }

        try {
            String value = usernameOrEmail.trim();

            // Gọi trực tiếp các phương thức static của UserRepository.
            boolean exists = UserRepository.existsByUsername(value) || UserRepository.existsByEmail(value);

            return new AuctionResult(true, exists ? "Tài khoản đã tồn tại" : "Tài khoản chưa tồn tại", exists);

        } catch (SQLException e) {
            return new AuctionResult(false, "Không thể kiểm tra tài khoản", null);
        }
    }


    // Đăng ký tài khoản mới.
    // Chỉ cho phép đăng ký Bidder và Seller.
    public AuctionResult register(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate, String role) {

        // Kiểm tra các thông tin bắt buộc.
        if (userName == null || userName.isBlank() || email == null || email.isBlank() || password == null || password.isBlank() || birthDate == null) {
            return new AuctionResult(false, "Username, email, password và ngày sinh không được để trống", null);
        }

        // Không chấp nhận khoảng trắng ở đầu hoặc cuối username/email.
        if (!userName.equals(userName.trim()) || !email.equals(email.trim())) {
            return new AuctionResult(false, "Username và email không được có khoảng trắng ở đầu hoặc cuối", null);
        }

        // Chỉ chấp nhận BIDDER và SELLER.
        if (role == null || (!role.trim().equalsIgnoreCase("BIDDER") && !role.trim().equalsIgnoreCase("SELLER"))) {
            return new AuctionResult(false, "Loại tài khoản không được hỗ trợ đăng ký", null);
        }

        try {

            // Kiểm tra username đã tồn tại chưa.
            if (UserRepository.existsByUsername(userName)) {
                return new AuctionResult(false, "Username đã được sử dụng", null);
            }

            // Kiểm tra email đã tồn tại chưa.
            if (UserRepository.existsByEmail(email)) {
                return new AuctionResult(false, "Email đã được sử dụng", null);
            }

            // Tạo và lưu tài khoản theo role.
            if (role.trim().equalsIgnoreCase("BIDDER")) {

                Bidder bidder = new Bidder(userName, email, password, phoneNumber, address, birthDate);

                BidderRepository.save(bidder, password);

            } else {

                Seller seller = new Seller(userName, email, password, phoneNumber, address, birthDate);

                SellerRepository.save(seller, password);
            }

            // Đăng ký thành công không cần trả thông tin tài khoản.
            return new AuctionResult(true, "Đăng ký tài khoản thành công", null);

        } catch (SQLException e) {

            // Database vẫn có UNIQUE để xử lý trường hợp
            // hai yêu cầu đăng ký cùng username/email đồng thời.
            return new AuctionResult(false, "Không thể lưu tài khoản. Username hoặc email có thể đã tồn tại", null);

        } catch (IllegalArgumentException e) {

            // Bắt lỗi validation từ constructor User, Bidder và Seller.
            return new AuctionResult(false, "Thông tin đăng ký không hợp lệ: " + e.getMessage(), null);
        }
    }


    // Đăng nhập bằng username hoặc email và mật khẩu.
    public AuctionResult login(String usernameOrEmail, String password) {
        // Kiểm tra dữ liệu đầu vào.
        if (usernameOrEmail == null || usernameOrEmail.isBlank() || password == null || password.isEmpty()) {
            return new AuctionResult(false, "Vui lòng nhập đầy đủ thông tin đăng nhập", null);
        }

        try {

            // Lấy thông tin xác thực từ bảng users.
            UserRepository.LoginInfo account = UserRepository.findLoginInfoByUsernameOrEmail(usernameOrEmail.trim());

            // Không tiết lộ tài khoản có tồn tại hay không khi đăng nhập sai.
            if (account == null || !Objects.equals(password, account.getPassword())) {
                return new AuctionResult(false, "Username, email hoặc mật khẩu không chính xác", null);
            }

            // Kiểm tra trạng thái tài khoản sau khi xác thực mật khẩu.
            if (!account.isActive()) {
                return new AuctionResult(false, "Tài khoản đã bị khóa", null);
            }

            User user;

            // Khôi phục đúng loại User từ Database.
            switch (account.getRole()) {

                case "BIDDER":
                    user = BidderRepository.findById(account.getId());
                    break;

                case "SELLER":
                    user = SellerRepository.findById(account.getId());
                    break;

                default:
                    return new AuctionResult(false, "Loại tài khoản này chưa được hỗ trợ đăng nhập", null);
            }

            // Kiểm tra kết quả khôi phục.
            if (user == null) {
                return new AuctionResult(false, "Không thể khôi phục thông tin tài khoản", null);
            }

            // Thêm User vào danh sách đang đăng nhập.
            // Không cho phép ghi đè phiên đăng nhập đã tồn tại.
//            if (!auctionManager.addUser(user)) {
//                return new AuctionResult(false, "Tài khoản đang có phiên đăng nhập", null);
//            }

            // Trả trực tiếp đối tượng User vừa được khôi phục.
            return new AuctionResult(true, "Đăng nhập thành công", user);

        } catch (SQLException e) {

            return new AuctionResult(false, "Không thể truy xuất thông tin tài khoản", null);
        }
    }


    // Đăng xuất bằng cách xóa User khỏi AuctionManager.
    public void logout(String username) {
        auctionManager.removeUser(username);
    }
}
