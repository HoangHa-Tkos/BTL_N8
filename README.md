# 8XBID - Hệ Thống Đấu Giá Trực Tuyến (`BTL_N8`) (42.5/50)

## 1. Mô tả ngắn gọn bài toán và phạm vi hệ thống

### Bài toán
**8XBID** là ứng dụng đấu giá trực tuyến xây dựng theo kiến trúc **Client–Server** qua TCP Socket, giải quyết bài toán tổ chức các phiên đấu giá theo thời gian thực giữa nhiều người bán và người mua. Hệ thống đảm bảo tính đồng bộ dữ liệu tập trung trên Server, tự động điều phối trạng thái phiên đấu giá theo lịch hẹn, quản lý số dư/tiền tạm giữ khi đặt giá và lưu trữ dữ liệu bền vững bằng cơ sở dữ liệu SQLite.

### Phạm vi hệ thống
- **Mô hình giao tiếp**: Ứng dụng desktop kết nối mạng TCP (`localhost:8080`), Server xử lý đa luồng tối đa `10` kết nối đồng thời mặc định (`MAX_CLIENTS = 10`) và đẩy sự kiện cập nhật thời gian thực (`ServerEvent`) tới các Client đang theo dõi phiên đấu giá.
- **Đối tượng sử dụng** (3 vai trò):
  - **Bidder (Người đấu giá)**: Nạp/rút tiền, xem danh sách phiên đấu giá, đặt giá thủ công hoặc cấu hình đặt giá tự động (Auto-Bid), thanh toán hoặc từ chối thanh toán sản phẩm thắng đấu giá.
  - **Seller (Người bán)**: Quản lý kho sản phẩm, tạo phiên đấu giá với thời gian bắt đầu/kết thúc và bước giá, theo dõi phiên và rút tiền thu được.
  - **Admin (Quản trị viên)**: Giám sát toàn bộ người dùng, theo dõi danh sách người dùng đang trực tuyến, khóa tài khoản vi phạm (`BAN_USER`) và xem danh sách các phiên đấu giá.
- **Danh mục sản phẩm**: Hỗ trợ 3 loại sản phẩm (`ItemType`) gồm **Nghệ thuật (`ART`)**, **Điện tử (`ELECTRONICS`)** và **Xe (`VEHICLE`)**.
- **Giới hạn phạm vi**: Giao dịch nạp/rút tiền được mô phỏng trực tiếp trên ví nội bộ của hệ thống (chưa tích hợp cổng thanh toán ngân hàng bên ngoài); tài khoản `ADMIN` được khởi tạo từ phía Server thay vì đăng ký trên giao diện Client.

---

## 2. Công nghệ sử dụng, môi trường chạy và yêu cầu cài đặt

### Công nghệ sử dụng
- **Ngôn ngữ**: Java `21` (`UTF-8`)
- **Build & Quản lý thư viện**: Apache Maven (`pom.xml`)
- **Giao diện người dùng (Client)**: JavaFX `24` (`javafx-controls`, `javafx-fxml`) kết hợp FXML và CSS (`theme.css`)
- **Mạng (Network)**: Java TCP Socket (`java.net.ServerSocket`, `java.net.Socket`) + `ObjectInputStream`/`ObjectOutputStream`
- **Cơ sở dữ liệu (Server)**: SQLite thông qua JDBC driver `org.xerial:sqlite-jdbc` (`3.54.1.0`), bật chế độ `WAL` (`journal_mode = WAL`) và kiểm tra khóa ngoại (`foreign_keys = ON`)
- **Kiểm thử**: JUnit 5 (`junit-jupiter` `5.10.2`)

### Môi trường chạy & Yêu cầu cài đặt
1. **Java Development Kit (JDK) 21**: Cần cài đặt JDK 21 và thiết lập biến môi trường `JAVA_HOME` (CI sử dụng `temurin` 21).
2. **Apache Maven (3.8+)**: Cần cài đặt Maven và cấu hình `PATH` (hoặc sử dụng Maven tích hợp trong IDE như IntelliJ IDEA).
3. **Kết nối Internet (lần đầu)**: Để Maven tải về các thư viện `javafx`, `sqlite-jdbc`, `junit-jupiter` và các plugin (`javafx-maven-plugin:0.0.8`, `exec-maven-plugin:3.5.0`).
4. **Cổng mạng**: Cổng TCP `8080` trên máy chạy Server phải khả dụng (chưa bị tiến trình khác chiếm dụng).

---

## 3. Cấu trúc thư mục và các module chính

```text
BTL_N8-feature-Fix-UI-and-logic/
├── README.md
├── UML_java.drawio                                  # Sơ đồ thiết kế UML của hệ thống
└── auction_system/                                  # Project Maven chính
    ├── pom.xml                                      # Cấu hình dependencies & plugins
    ├── data/                                        # Tự sinh khi chạy Server (chứa auction_system.db)
    └── src/
        ├── main/
        │   ├── java/com/N8/
        │   │   ├── domain/                          # Module dùng chung giữa Client và Server
        │   │   │   ├── contract/                    # Interface nghiệp vụ (Biddable, Payable...)
        │   │   │   ├── entity/                      # Thực thể (User/Bidder/Seller/Admin, Item/Art/Electronics/Vehicle, Auction, Bid)
        │   │   │   ├── enums/                       # Trạng thái & loại thông điệp (AuctionStatus, ItemStatus, ItemType, RequestType, ServerEventType)
        │   │   │   ├── event/                       # ServerEvent đẩy từ Server xuống Client
        │   │   │   ├── exceptions/                  # Các ngoại lệ nghiệp vụ (AccountBannedException, InvalidBidException...)
        │   │   │   ├── factory/                     # Factory tạo Item theo loại (ArtFactory, ElectronicsFactory, VehicleFactory)
        │   │   │   ├── observer/                    # Observer pattern theo dõi cập nhật đấu giá (AuctionObserver)
        │   │   │   ├── request/                     # Các DTO request gửi từ Client lên Server
        │   │   │   └── result/                      # AuctionResult & UserInfo trả về Client
        │   │   ├── server/                          # Module máy chủ (Server)
        │   │   │   ├── database/                    # Kết nối SQLite, tạo schema, bootstrap và khôi phục dữ liệu
        │   │   │   ├── network/                     # AuctionServer (port 8080), ClientHandler (xử lý request từng client)
        │   │   │   ├── repositories/                # IdentityMap & các Repository truy xuất SQLite
        │   │   │   ├── services/                    # AuctionManager, AuctionScheduler, AuctionRealtimeObserver, AuthenticationService, ItemService...
        │   │   │   └── utils/                       # CreateAdmin (tạo tài khoản Admin mặc định)
        │   │   ├── client/                          # Module giao diện người dùng (Client)
        │   │   │   ├── Launcher.java                # Entry point khởi chạy JavaFX (cấu hình trong javafx-maven-plugin)
        │   │   │   ├── MainClient.java              # Khởi tạo Stage, load loginview.fxml và theme.css
        │   │   │   ├── network/ClientSocket.java    # Kết nối TCP localhost:8080, gửi request & nhận ServerEvent
        │   │   │   └── controllers/                 # Controllers cho các màn hình FXML & ClientSessionContext
        │   │   └── images/                          # Ảnh mẫu sản phẩm
        │   └── resources/com/N8/
        │       ├── views/                           # Các file giao diện .fxml, theme.css và images/LogoUET.png
        │       └── css/                             # Stylesheet theme.css
        └── test/java/com/N8/domain/                 # Unit Test (JUnit 5) cho tầng domain
```

---

## 4. Hướng dẫn chạy Server/Client theo thứ tự cụ thể

> **Lưu ý quan trọng**: Luôn khởi động **Server trước**, sau đó mới khởi động **Client**. Toàn bộ lệnh Maven bên dưới thực hiện tại thư mục `auction_system`.

### Bước 1: Di chuyển vào thư mục Maven và biên dịch dự án
```bash
cd auction_system
mvn clean compile
```
*(Tùy chọn) Chạy bộ kiểm thử đơn vị để kiểm tra tầng domain:*
```bash
mvn test
```

### Bước 2: Khởi động Server (bắt buộc chạy trước)
Mở terminal tại thư mục `auction_system` và chạy:
```bash
mvn compile exec:java "-Dexec.mainClass=com.N8.server.network.AuctionServer"
```
Khi khởi động thành công, Server sẽ tự động thực hiện:
1. Tạo thư mục `data/` và tệp cơ sở dữ liệu SQLite `data/auction_system.db`.
2. Khởi tạo các bảng dữ liệu và khôi phục trạng thái người dùng, sản phẩm, phiên đấu giá từ cơ sở dữ liệu (`DatabaseBootstrap`).
3. Tạo sẵn tài khoản Admin mặc định (nếu chưa có) thông qua `CreateAdmin.ensureDefaultAdmin()`:
   - **Username**: `adminserver`
   - **Password**: `AdminServer1`
4. Mở ServerSocket lắng nghe tại cổng `8080` (`Auction Server started at port 8080`).

*(Ghi chú: Nếu chỉ muốn khởi tạo DB và tạo tài khoản Admin mà chưa bật Server, có thể chạy: `mvn exec:java -Dexec.mainClass=com.N8.server.utils.CreateAdmin`.)*

### Bước 3: Khởi động Client
Mở một terminal **mới** tại thư mục `auction_system` và chạy:
```bash
mvn javafx:run
```
- Có thể mở thêm nhiều cửa sổ Client bằng lệnh trên để mô phỏng nhiều tài khoản (Seller, nhiều Bidder, Admin) tương tác đồng thời.
- Mặc định `ClientSocket` kết nối tới `localhost:8080`.

### Bước 4: Đăng nhập hoặc đăng ký sử dụng
- Trên giao diện **8XBID**, chọn **Đăng ký ngay** để tạo tài khoản `Bidder` hoặc `Seller`:
  - Tên đăng nhập: `7–20` ký tự, không có khoảng trắng.
  - Mật khẩu: `7–15` ký tự, có cả chữ hoa và chữ thường.
  - Số điện thoại: `10` chữ số bắt đầu bằng `0`; ngày sinh định dạng `dd/MM/yyyy` (trên 16 tuổi).
- Hoặc đăng nhập với quyền quản trị bằng tài khoản Admin mặc định (`adminserver` / `AdminServer1`).

---

## 5. Danh sách chức năng đã hoàn thành

### Xác thực & Tài khoản
- [x] Đăng ký tài khoản mới (`REGISTER`) cho vai trò `BIDDER` và `SELLER` với đầy đủ kiểm tra hợp lệ.
- [x] Đăng nhập (`LOGIN`), đăng xuất (`LOGOUT`), ngắt kết nối an toàn (`DISCONNECT`).
- [x] Chặn đăng nhập trùng lặp một tài khoản trên nhiều phiên đồng thời và chặn tài khoản đã bị khóa (`AccountBannedException`).
- [x] Xem thông tin hồ sơ cá nhân (`AccountController`).

### Quản lý sản phẩm (Seller & Bidder)
- [x] Seller thêm sản phẩm mới (`CREATE_ITEM`) thuộc 3 loại `ART`, `ELECTRONICS`, `VEHICLE` kèm ảnh, giá khởi điểm và tiền cọc.
- [x] Seller xóa sản phẩm chưa tham gia đấu giá (`DELETE_ITEM` khi trạng thái `AVAILABLE`).
- [x] Xem danh sách sản phẩm thuộc sở hữu (`GET_ITEMS`) và chi tiết sản phẩm (`GET_ITEM_DETAIL`).

### Phiên đấu giá & Đặt giá thời gian thực
- [x] Seller tạo phiên đấu giá (`CREATE_AUCTION`) với bước giá, thời gian bắt đầu và thời gian kết thúc; Server tự động lập lịch chuyển trạng thái (`AuctionScheduler`: `OPEN` → `RUNNING` → `FINISHED`).
- [x] Xem và tìm kiếm các phiên đấu giá đang diễn ra kèm đồng hồ đếm ngược thời gian thực trên trang chủ (`GET_AUCTIONS`).
- [x] Tham gia/rời phòng đấu giá (`JOIN_AUCTION`, `LEAVE_AUCTION`), xem chi tiết phiên (`GET_AUCTION_DETAIL`), bảng lịch sử đặt giá (`GET_BID_HISTORY`) và biểu đồ biến động giá (`LineChart`).
- [x] Đặt giá thủ công (`PLACE_BID`) với các nút tăng giá nhanh (`+1x`, `+2x`, `+4x` bước giá) và đồng bộ cập nhật real-time tới tất cả Client trong phòng qua `ServerEvent.AUCTION_UPDATED`.

### Đấu giá tự động (Auto-Bid)
- [x] Bidder bật/tắt tính năng Auto-Bid và thiết lập hạn mức tối đa tổng (`UPDATE_AUTO_BID_SETTING`) trong màn hình Tài khoản.
- [x] Đăng ký/hủy Auto-Bid cho từng phiên đấu giá cụ thể (`SET_AUTO_BID`, `DISABLE_AUTO_BID`) để hệ thống tự động cạnh tranh giá theo bước giá tới mức trần đã đặt.

### Ví tiền & Thanh toán sau đấu giá
- [x] Bidder nạp tiền (`DEPOSIT`) với các mức chọn nhanh; Bidder và Seller rút tiền (`WITHDRAW`) từ số dư khả dụng.
- [x] Theo dõi số dư khả dụng, số dư đang bị tạm giữ (`lockBalance`) và lịch sử giao dịch trong phiên (`WalletController`).
- [x] Bidder xem danh sách sản phẩm thắng đấu giá đang chờ thanh toán (`GET_PENDING_PAYMENT_ITEMS`).
- [x] Bidder xác nhận thanh toán (`ACCEPT_AUCTION_RESULT`) để nhận sản phẩm hoặc từ chối thanh toán (`REJECT_AUCTION_RESULT` và mất tiền cọc).

### Quản trị hệ thống (Admin)
- [x] Xem danh sách tất cả người dùng (`GET_USERS`), lọc theo người dùng đang trực tuyến (`GET_ONLINE_USERS`) và tìm kiếm theo tên/email/vai trò.
- [x] Khóa tài khoản người dùng (`BAN_USER`) và ngắt kết nối ngay lập tức nếu tài khoản đó đang online.
- [x] Xem danh sách các phiên đấu giá và trạng thái hiện tại trên hệ thống (`AdminController`).

### Lưu trữ dữ liệu & Kiểm thử
- [x] Lưu trữ toàn bộ dữ liệu trên SQLite (`data/auction_system.db`) và tự động khôi phục trạng thái hệ thống khi Server khởi động lại (`DatabaseRestoreService`).
- [x] Bộ Unit Test bằng JUnit 5 kiểm thử các thực thể miền nghiệp vụ (`src/test/java/com/N8/domain/`).
