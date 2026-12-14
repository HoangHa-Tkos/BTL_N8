
package com.N8.server.services;

import com.N8.domain.entity.user.User;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.result.AuctionResult;

import com.N8.server.repositories.UserRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.SellerRepository;

import java.io.Serializable;
import java.sql.SQLException;
import java.util.Objects;

public class AuthenticationService {

    private final UserRepository userRepository;
    private final BidderRepository bidderRepository;
    private final SellerRepository sellerRepository;
    private final AuctionManager auctionManager;

    // Nhận các Repository đã được khởi tạo từ bên ngoài.
    // Cách này giúp AuthenticationService sử dụng chung IdentityMap
    // với những thành phần khác của hệ thống.
    public AuthenticationService(UserRepository userRepository, BidderRepository bidderRepository, SellerRepository sellerRepository) {

        if (userRepository == null || bidderRepository == null || sellerRepository == null) {
            throw new IllegalArgumentException("Repository không được null");
        }

        this.userRepository = userRepository;
        this.bidderRepository = bidderRepository;
        this.sellerRepository = sellerRepository;

        // AuctionManager sử dụng Singleton nên toàn hệ thống
        // cùng truy cập một đối tượng quản lý Auction và User.
        this.auctionManager = AuctionManager.getInstance();
    }


    // DTO chứa thông tin tài khoản được trả về sau đăng nhập/đăng ký.
    // Không đưa mật khẩu vào dữ liệu trả về cho Client.
    public static class AccountInfo implements Serializable {

        private static final long serialVersionUID = 1L;

        private final String id;
        private final String username;
        private final String email;
        private final String role;

        public AccountInfo(String id, String username, String email, String role) {
            this.id = id;
            this.username = username;
            this.email = email;
            this.role = role;
        }

        public String getId() {
            return id;
        }

        public String getUsername() {
            return username;
        }

        public String getEmail() {
            return email;
        }

        public String getRole() {
            return role;
        }
    }


    // Kiểm tra một username hoặc email đã tồn tại trong Database chưa.
    public AuctionResult checkAccountExists(String usernameOrEmail) {

        if (usernameOrEmail == null || usernameOrEmail.isBlank()) {
            return new AuctionResult(false, "Username hoặc email không được để trống", null);
        }

        try {
            String value = usernameOrEmail.trim();

            // Sử dụng hai phương thức kiểm tra đã có trong UserRepository.
            boolean exists = userRepository.existsByUsername(value) || userRepository.existsByEmail(value);

            return new AuctionResult(true, exists ? "Tài khoản đã tồn tại" : "Tài khoản chưa tồn tại", exists);

        } catch (SQLException e) {

            // success = false vì thao tác kiểm tra Database thất bại.
            return new AuctionResult(false, "Không thể kiểm tra tài khoản", null);
        }
    }


    // Đăng ký tài khoản mới.
    // Hiện tại chỉ cho phép đăng ký Bidder và Seller.
    public AuctionResult register(User user) {

        if (user == null) {
            return new AuctionResult(false, "Thông tin tài khoản không hợp lệ", null);
        }

        String username = user.getUserName();
        String email = user.getEmail();
        String password = user.getpassword();

        // Chỉ chấp nhận hai loại tài khoản mà hệ thống hỗ trợ đăng ký.
        if (!(user instanceof Bidder) && !(user instanceof Seller)) {
            return new AuctionResult(false, "Loại tài khoản không được hỗ trợ đăng ký", null);
        }

        // Kiểm tra thông tin bắt buộc trước khi truy vấn Database.
        if (username == null || username.isBlank() || email == null || email.isBlank() || password == null || password.isBlank()) {
            return new AuctionResult(false, "Username, email và password không được để trống", null);
        }

        // Không chấp nhận khoảng trắng ở đầu hoặc cuối username/email,
        // tránh trường hợp lưu một giá trị nhưng đăng nhập bằng giá trị khác.
        if (!username.equals(username.trim()) || !email.equals(email.trim())) {
            return new AuctionResult(false, "Username và email không được có khoảng trắng ở đầu hoặc cuối", null);
        }

        try {

            // Kiểm tra username trước để tránh tạo tài khoản trùng.
            if (userRepository.existsByUsername(username)) {
                return new AuctionResult(false, "Username đã được sử dụng", null);
            }

            // Kiểm tra email có thuộc tài khoản khác hay không.
            if (userRepository.existsByEmail(email)) {
                return new AuctionResult(false, "Email đã được sử dụng", null);
            }

            // Gọi Repository tương ứng để lưu tài khoản.
            // Repository đã tự xử lý transaction giữa users và bảng riêng.
            // Tạm thời sử dụng mật khẩu hiện tại vì chưa triển khai PasswordHasher.
            String role;

            if (user instanceof Bidder bidder) {

                bidderRepository.save(bidder, password);
                role = "BIDDER";

            } else {

                Seller seller = (Seller) user;

                sellerRepository.save(seller, password);
                role = "SELLER";
            }

            // Chỉ tạo thông tin trả về sau khi lưu Database thành công.
            AccountInfo accountInfo = new AccountInfo(user.getId(), username, email, role);

            return new AuctionResult(true, "Đăng ký tài khoản thành công", accountInfo);

        } catch (SQLException e) {

            // Database có UNIQUE nên vẫn có thể từ chối bản ghi
            // nếu một tài khoản khác đăng ký cùng lúc.
            return new AuctionResult(false, "Không thể lưu tài khoản. Username hoặc email có thể đã tồn tại", null);

        } catch (IllegalArgumentException e) {

            return new AuctionResult(false, "Thông tin đăng ký không hợp lệ: " + e.getMessage(), null);
        }
    }


    // Đăng nhập bằng username hoặc email và mật khẩu.
    public AuctionResult login(String usernameOrEmail, String password) {

        if (usernameOrEmail == null || usernameOrEmail.isBlank() || password == null || password.isEmpty()) {
            return new AuctionResult(false, "Vui lòng nhập đầy đủ thông tin đăng nhập", null);
        }

        try {

            // Truy vấn thông tin xác thực từ bảng users.
            UserRepository.LoginInfo account = userRepository.findLoginInfoByUsernameOrEmail(usernameOrEmail.trim());

            // Không tiết lộ tài khoản có tồn tại hay không khi đăng nhập sai.
            if (account == null || !Objects.equals(password, account.getPassword())) {
                return new AuctionResult(false, "Username, email hoặc mật khẩu không chính xác", null);
            }

            // Chỉ kiểm tra trạng thái sau khi xác thực đúng mật khẩu.
            if (!account.isActive()) {
                return new AuctionResult(false, "Tài khoản đã bị khóa", null);
            }

            User user;

            // Khôi phục đúng loại đối tượng dựa vào role trong Database.
            // Mỗi Repository sẽ kiểm tra IdentityMap trước khi truy vấn.
            switch (account.getRole()) {

                case "BIDDER":
                    user = bidderRepository.findById(account.getId());
                    break;

                case "SELLER":
                    user = sellerRepository.findById(account.getId());
                    break;

                default:
                    return new AuctionResult(false, "Loại tài khoản này chưa được hỗ trợ đăng nhập", null);
            }

            if (user == null) {
                return new AuctionResult(false, "Không thể khôi phục thông tin tài khoản", null);
            }

            // Thêm User vào danh sách đang đăng nhập.
            // Không cho phép ghi đè nếu tài khoản đã đăng nhập.
            if (!auctionManager.addUser(user)) {
                return new AuctionResult(false, "Tài khoản đang có phiên đăng nhập", null);
            }

            AccountInfo accountInfo = new AccountInfo(user.getId(), user.getUserName(), user.getEmail(), account.getRole());

            return new AuctionResult(true, "Đăng nhập thành công", accountInfo);

        } catch (SQLException e) {

            return new AuctionResult(false, "Không thể truy xuất thông tin tài khoản", null);
        }
    }


    // Đăng xuất bằng cách xóa User khỏi AuctionManager.
    public void logout(String username) {
        auctionManager.removeUser(username);
    }
}
