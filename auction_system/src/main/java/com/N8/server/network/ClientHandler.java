package com.N8.server.network;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Admin;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.User;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.factory.ArtFactory;
import com.N8.domain.factory.ElectronicsFactory;
import com.N8.domain.factory.ItemFactory;
import com.N8.domain.factory.VehicleFactory;
import com.N8.domain.request.*;
import com.N8.domain.result.AuctionResult;
import com.N8.domain.result.UserInfo;
import com.N8.server.services.AuctionManager;
import com.N8.server.services.AuthenticationService;
import com.N8.server.services.ItemService;
import java.sql.SQLException;
import com.N8.server.services.AuctionPersistenceService;


import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final AuctionManager auctionManager = AuctionManager.getInstance();
    private final AuthenticationService authenticationService = new AuthenticationService();
    private User currentUser;
    private ObjectInputStream input;
    private ObjectOutputStream output;
    private final ItemService itemService;
    private final AuctionPersistenceService auctionPersistenceService;

    public ClientHandler(
            Socket socket,
            ItemService itemService,
            AuctionPersistenceService auctionPersistenceService
    ) {
        if (socket == null || itemService == null
                || auctionPersistenceService == null) {

            throw new IllegalArgumentException(
                    "Thông tin khởi tạo ClientHandler không hợp lệ."
            );
        }

        this.socket = socket;
        this.itemService = itemService;
        this.auctionPersistenceService = auctionPersistenceService;
    }

    @Override
    public void run() {
        try {
            // Khởi tạo luồng gửi
            output = new ObjectOutputStream(socket.getOutputStream());
            output.flush();
            // Khởi tạo luồng nhận
            input = new ObjectInputStream(socket.getInputStream());

            // Vòng lặp nhận yêu cầu
            while (true) {
                // kiểm tra và nhận yêu cầu
                Object object = input.readObject();
                if (!(object instanceof AuctionRequest)) {
                    sendResult(new AuctionResult(false, "Invalid request", null));
                    continue;
                }
                AuctionRequest request = (AuctionRequest) object;
                if (request.getType() == null){
                    sendResult(new AuctionResult(false,"Invalid request type", null));
                    continue;
                }

                //Xử lý các loại yêu cầu từ Auction Request
                switch (request.getType()){
                    case LOGIN: {
                        LoginRequest loginRequest = (LoginRequest) request.getData();
                        // kiểm tra tài khoản đã tồn tại chưa
                        AuctionResult auctionResult = authenticationService.login(loginRequest.getUserName(), loginRequest.getPassword());

                        if (auctionResult.isSuccess()) {
                            if (!(auctionResult.getData() instanceof User)) {
                                auctionResult = new AuctionResult(false, "Invalid authentication result", null);
                                break;
                            }

                            User loggedInUser = (User) auctionResult.getData();
                            if (auctionManager.signIn(loggedInUser.getId(), this)) {
                                currentUser = loggedInUser;
                            } else {
                                auctionResult = new AuctionResult(false, "This account is already logged in", null);
                            }
                        }
                        sendResult(auctionResult);
                        break;
                    }
                    case REGISTER: {
                        RegisterRequest registerRequest = (RegisterRequest) request.getData();
                        AuctionResult auctionResult = authenticationService.register(
                                registerRequest.getUserName(),
                                registerRequest.getEmail(),
                                registerRequest.getPassword(),
                                registerRequest.getPhoneNumber(),
                                registerRequest.getAddress(),
                                registerRequest.getBirthDate(),
                                registerRequest.getRole());

                        sendResult(auctionResult);
                        break;
                    }
                    case LOGOUT:{
                        if (currentUser == null) {
                            AuctionResult auctionResult = new AuctionResult(false, "You are not logged in", null);
                            sendResult(auctionResult);
                            break;
                        }

                        String userId = currentUser.getId();
                        if (auctionManager.removeUser(userId)){
                            currentUser = null;
                            AuctionResult auctionResult = new AuctionResult(true, "Logout successful", null);
                            sendResult(auctionResult);
                        }else {
                            AuctionResult auctionResult = new AuctionResult(false, "Logout failure", null);
                            sendResult(auctionResult);
                        }
                        break;
                    }
                    case DISCONNECT:{
                        if (currentUser != null) {
                            authenticationService.logout(currentUser.getId());
                            currentUser = null;
                        }
                        closeConnection();
                        return; // thoát khỏi vòng lặp while
                    }
                    case GET_ITEMS:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }
                        List<Item> items = new ArrayList<>();

                        if (currentUser instanceof Seller) {
                            Seller seller = (Seller) currentUser;
                            items.addAll(seller.getItemSellerHave().values());

                        } else if (currentUser instanceof Bidder) {
                            Bidder bidder = (Bidder) currentUser;

                            items.addAll(bidder.getItemBidderHave().values());
                        }

                        sendResult(new AuctionResult(true, "Get items successful", items));
                        break;
                    }
                    case GET_ITEM_DETAIL:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }
                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid item ID", null));
                            break;
                        }

                        String itemId = (String) request.getData();

                        Item item = findOwnedItem(itemId);
                        if (item == null) {
                            sendResult(new AuctionResult(false, "Item not found or you do not own this item", null));
                            break;
                        }
                        sendResult(new AuctionResult(true, "Get item detail successful", item));

                        break;
                    }
                    case GET_PENDING_PAYMENT_ITEMS:{
                        if (!(currentUser instanceof Bidder)) {
                            sendResult(new AuctionResult(false, "Only Bidder can view pending payment items", null));
                            break;
                        }

                        Bidder bidder = (Bidder) currentUser;
                        List<Auction> pendingPayments = new ArrayList<>(bidder.getItemsPendingPayment().values());
                        sendResult(new AuctionResult(true, "Get pending payment items successful", pendingPayments));

                        break;
                    }
                    case CREATE_ITEM:{
                        if (!(currentUser instanceof Seller)) {
                            sendResult(new AuctionResult(false, "Only Seller can create items", null));
                            break;
                        }

                        if (!(request.getData() instanceof CreateItemRequest)) {
                            sendResult(new AuctionResult(false, "Invalid item data", null));
                            break;
                        }

                        CreateItemRequest itemRequest = (CreateItemRequest) request.getData();
                        Seller seller = (Seller) currentUser;

                        try {
                            ItemFactory factory = null;

                            // Chọn Factory theo loại sản phẩm.
                            switch (itemRequest.getItemType().toUpperCase()) {
                                case "ART":
                                    factory = new ArtFactory();
                                    break;

                                case "ELECTRONICS":
                                    factory = new ElectronicsFactory();
                                    break;

                                case "VEHICLE":
                                    factory = new VehicleFactory();
                                    break;

                                default:
                                    sendResult(new AuctionResult(
                                            false,
                                            "Unsupported item type",
                                            null
                                    ));
                                    break;
                            }

                            if (factory == null) {
                                break;
                            }

                            Item item = factory.createItem(
                                    seller,
                                    itemRequest.getName(),
                                    itemRequest.getDescription(),
                                    itemRequest.getStartingPrice(),
                                    itemRequest.getItemDeposit(),
                                    itemRequest.getSpecificAttribute1(),
                                    itemRequest.getSpecificAttribute2()
                            );

                            item.setImageURL(itemRequest.getImageURL());

                            // Service lưu Database trước rồi mới cập nhật danh sách Seller.
                            itemService.createItem(seller, item);

                            sendResult(new AuctionResult(
                                    true,
                                    "Create item successful",
                                    item
                            ));

                        } catch (IllegalArgumentException e) {

                            sendResult(new AuctionResult(
                                    false,
                                    e.getMessage(),
                                    null
                            ));

                        } catch (SQLException e) {

                            System.err.println(
                                    "Cannot save Item to Database: " + e.getMessage()
                            );

                            sendResult(new AuctionResult(
                                    false,
                                    "Cannot save item to database",
                                    null
                            ));
                        }

                        break;

                    }

                    case DELETE_ITEM: {
                        if (!(currentUser instanceof Seller)) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Chỉ người bán mới được phép xóa sản phẩm.",
                                    null
                            ));
                            break;
                        }

                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Mã sản phẩm không hợp lệ.",
                                    null
                            ));
                            break;
                        }

                        String itemId = (String) request.getData();

                        Seller seller = (Seller) currentUser;
                        Item item = seller.getItemSellerHave().get(itemId);

                        if (item == null) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Không tìm thấy sản phẩm.",
                                    null
                            ));
                            break;
                        }

                        if (item.getStatus() != ItemStatus.AVAILABLE) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Chỉ được xóa sản phẩm chưa tham gia phiên đấu giá.",
                                    null
                            ));
                            break;
                        }

                        try {
                            // Bước 1: Xóa sản phẩm trong Database.
                            // Service xóa Database trước rồi mới cập nhật danh sách Seller.
                            boolean deleted = itemService.deleteItem(seller, item);

                            if (!deleted) {
                                sendResult(new AuctionResult(
                                        false,
                                        "Sản phẩm không còn tồn tại hoặc không ở trạng thái có thể xóa.",
                                        null
                                ));
                                break;
                            }

                            // Bước 2: Chỉ xóa khỏi bộ nhớ sau khi Database xóa thành công.

                            sendResult(new AuctionResult(
                                    true,
                                    "Xóa sản phẩm thành công.",
                                    null
                            ));

                        } catch (SQLException e) {
                            System.err.println(
                                    "Không thể xóa sản phẩm khỏi Database: " + e.getMessage()
                            );

                            sendResult(new AuctionResult(
                                    false,
                                    "Không thể xóa sản phẩm khỏi cơ sở dữ liệu.",
                                    null
                            ));
                        }

                        break;
                    }

                    case DEPOSIT:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }
                        try {
                            MoneyRequest moneyRequest = (MoneyRequest) request.getData();
                            if (moneyRequest == null) {
                                throw new IllegalArgumentException("Invalid deposit request");
                            }

                            long newBalance = auctionManager.depositMoney(currentUser, moneyRequest.getAmount());
                            sendResult(new AuctionResult(true, "Deposit successful", newBalance));

                        } catch (IllegalArgumentException | IllegalStateException e) {
                            sendResult(new AuctionResult(false, e.getMessage(), null));
                        }

                        break;
                    }
                    case WITHDRAW: {
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }

                        try {
                            MoneyRequest moneyRequest = (MoneyRequest) request.getData();
                            if (moneyRequest == null) {
                                throw new IllegalArgumentException("Invalid withdrawal request");
                            }
                            long newBalance = auctionManager.withdrawMoney(currentUser, moneyRequest.getAmount());
                            sendResult(new AuctionResult(true, "Withdrawal successful", newBalance));

                        } catch (IllegalArgumentException | IllegalStateException e) {
                            sendResult(new AuctionResult(false, e.getMessage(), null));
                        }

                        break;
                    }
                    case GET_AUCTIONS:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }
                        List<Auction> auctions = auctionManager.getAllAuctions();
                        sendResult(new AuctionResult(true, "Get auctions successful", auctions));

                        break;
                    }
                    case GET_AUCTION_DETAIL:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }

                        String auctionId = (String) request.getData();
                        Auction auction = auctionManager.getAuction(auctionId);

                        if (auction == null) {
                            sendResult(new AuctionResult(false, "Auction not found", null));
                            break;
                        }
                        sendResult(new AuctionResult(true, "Get auction detail successful", auction));

                        break;
                    }

                    case CREATE_AUCTION: {
                        if (!(currentUser instanceof Seller)) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Chỉ người bán mới được phép tạo phiên đấu giá.",
                                    null
                            ));
                            break;
                        }

                        if (!(request.getData() instanceof CreateAuctionRequest)) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Thông tin yêu cầu tạo phiên đấu giá không hợp lệ.",
                                    null
                            ));
                            break;
                        }

                        CreateAuctionRequest createRequest =
                                (CreateAuctionRequest) request.getData();

                        Seller seller = (Seller) currentUser;

                        Item item = seller.getItemSellerHave().get(
                                createRequest.getItemId()
                        );

                        if (item == null) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Không tìm thấy sản phẩm trong danh sách của bạn.",
                                    null
                            ));
                            break;
                        }

                        if (item.getStatus() != ItemStatus.AVAILABLE) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Sản phẩm hiện không ở trạng thái có thể đấu giá.",
                                    null
                            ));
                            break;
                        }

                        LocalDateTime startTime = createRequest.getStartTime();
                        LocalDateTime endTime = createRequest.getEndTime();

                        if (startTime == null
                                || endTime == null
                                || !startTime.isAfter(LocalDateTime.now())
                                || !endTime.isAfter(startTime)) {

                            sendResult(new AuctionResult(
                                    false,
                                    "Thời gian bắt đầu hoặc kết thúc phiên đấu giá không hợp lệ.",
                                    null
                            ));
                            break;
                        }

                        try {
                            // AuctionManager tự lưu Database trước khi đăng ký Auction.
                            Auction auction = auctionManager.createAuction(
                                    seller,
                                    item,
                                    createRequest.getBidIncrement(),
                                    startTime,
                                    endTime
                            );

                            sendResult(new AuctionResult(
                                    true,
                                    "Tạo phiên đấu giá thành công.",
                                    auction
                            ));

                        } catch (SQLException e) {

                            System.err.println(
                                    "Không thể lưu Auction vào Database: " + e.getMessage()
                            );

                            sendResult(new AuctionResult(
                                    false,
                                    "Không thể tạo phiên đấu giá do lỗi Database.",
                                    null
                            ));

                        } catch (IllegalArgumentException | IllegalStateException e) {

                            sendResult(new AuctionResult(
                                    false,
                                    e.getMessage(),
                                    null
                            ));
                        }

                        break;
                    }
                    case JOIN_AUCTION:{
                        if (currentUser == null) {sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }
                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid auction ID", null));
                            break;
                        }

                        String auctionId = (String) request.getData();
                        Auction auction = auctionManager.getAuction(auctionId);
                        if (auction == null) {
                            sendResult(new AuctionResult(false, "Auction not found", null));
                            break;
                        }

                        AuctionStatus status = auction.getStatus();
                        if (status != AuctionStatus.OPEN && status != AuctionStatus.RUNNING) {
                            sendResult(new AuctionResult(false, "Auction is not available for joining", null));
                            break;
                        }

                        auctionManager.subscribeAuction(auctionId, this);
                        sendResult(new AuctionResult(true, "Join auction successful", auctionId));

                        break;
                    }
                    case LEAVE_AUCTION:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }

                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid auction ID", null));
                            break;
                        }

                        String auctionId = (String) request.getData();
                        Auction auction = auctionManager.getAuction(auctionId);

                        if (auction == null) {
                            sendResult(new AuctionResult(false, "Auction not found", null));
                            break;
                        }

                        auctionManager.unsubscribeAuction(auctionId, this);

                        sendResult(new AuctionResult(true, "Leave auction successful", auctionId));

                        break;
                    }
                    case PLACE_BID: {
                        if (!(currentUser instanceof Bidder)) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Only Bidder can place bid",
                                    null
                            ));
                            break;
                        }

                        if (!(request.getData() instanceof PlaceBidRequest)) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Invalid place bid request",
                                    null
                            ));
                            break;
                        }

                        PlaceBidRequest bidRequest = (PlaceBidRequest) request.getData();

                        Auction auction = auctionManager.getAuction(
                                bidRequest.getAuctionId()
                        );

                        if (auction == null) {
                            sendResult(new AuctionResult(
                                    false,
                                    "Auction not found",
                                    null
                            ));
                            break;
                        }

                        try {
                            Bid bid;
                            String persistenceError = null;

                            // Giữ khóa Auction xuyên suốt quá trình đặt giá và lưu DB.
                            synchronized (auction) {

                                bid = auctionManager.placeBid(
                                        bidRequest.getAuctionId(),
                                        (Bidder) currentUser,
                                        bidRequest.getAmount()
                                );

                                try {
                                    auctionPersistenceService.saveSuccessfulBid(
                                            auction,
                                            bid
                                    );

                                } catch (SQLException
                                         | IllegalArgumentException
                                         | IllegalStateException e) {

                                    persistenceError = e.getMessage();

                                    System.err.println(
                                            "Không thể lưu Bid vào Database: "
                                                    + persistenceError
                                    );
                                }
                            }

                            if (persistenceError == null) {

                                sendResult(new AuctionResult(
                                        true,
                                        "Place bid successful",
                                        bid
                                ));

                            } else {

                                // Bid đã được chấp nhận trong RAM.
                                // Không báo thất bại để tránh Client gửi lại cùng thao tác.
                                sendResult(new AuctionResult(
                                        true,
                                        "Đặt giá đã được chấp nhận nhưng Database "
                                                + "chưa đồng bộ. Hệ thống sẽ lưu bổ sung "
                                                + "khi phiên đấu giá kết thúc.",
                                        bid
                                ));
                            }

                        } catch (IllegalArgumentException | IllegalStateException e) {

                            sendResult(new AuctionResult(
                                    false,
                                    e.getMessage(),
                                    null
                            ));
                        }

                        break;
                    }

                    case GET_BID_HISTORY:{
                        if (currentUser == null) {
                            sendResult(new AuctionResult(false, "You must login first", null));
                            break;
                        }
                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid auction ID", null));
                            break;
                        }

                        String auctionId = (String) request.getData();
                        Auction auction = auctionManager.getAuction(auctionId);

                        if (auction == null) {
                            sendResult(new AuctionResult(false, "Auction not found", null));
                            break;
                        }
                        List<Bid> bidHistory = auction.getBids();
                        sendResult(new AuctionResult(true, "Get bid history successful", bidHistory));

                        break;
                    }
                    case ACCEPT_AUCTION_RESULT:{
                        if (!(currentUser instanceof Bidder)) {
                            sendResult(new AuctionResult(false, "Only Bidder can accept auction result", null));
                            break;
                        }
                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid auction ID", null));
                            break;
                        }
                        String auctionId = (String) request.getData();

                        try {
                            auctionManager.acceptAuctionResult(auctionId, (Bidder) currentUser);

                            Auction auction = auctionManager.getAuction(auctionId);

                            if (auction.getStatus() == AuctionStatus.PAID) {
                                sendResult(new AuctionResult(true, "Payment successful", null));
                            } else if (auction.getStatus() == AuctionStatus.CANCELED) {
                                sendResult(new AuctionResult(false, "Payment failed", null));
                            } else if (auction.getStatus() == AuctionStatus.FINISHED) {
                                sendResult(new AuctionResult(false, "Payment has not been completed", null));
                            } else {
                                sendResult(new AuctionResult(false, "Unexpected auction status", null));
                            }

                        } catch (IllegalArgumentException | IllegalStateException e) {
                            sendResult(new AuctionResult(false, e.getMessage(), null));
                        }

                        break;
                    }
                    case REJECT_AUCTION_RESULT:{
                        if (!(currentUser instanceof Bidder)) {
                            sendResult(new AuctionResult(false, "Only Bidder can reject auction result", null));
                            break;
                        }
                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid auction ID", null));
                            break;
                        }
                        String auctionId = (String) request.getData();

                        try {
                            auctionManager.rejectAuctionResult(auctionId, (Bidder) currentUser);
                            sendResult(new AuctionResult(true, "Auction result rejected", null));

                        } catch (IllegalArgumentException | IllegalStateException e) {
                            sendResult(new AuctionResult(false, e.getMessage(), null));
                        }

                        break;
                    }
                    case GET_USERS:{
                        if (!(currentUser instanceof Admin)) {
                            sendResult(new AuctionResult(false, "Only Admin can view all users", null));
                            break;
                        }

                        List<User> users = authenticationService.getAllUsers();

                        List<UserInfo> userInfos = new ArrayList<>();
                        for (User user : users) {
                            userInfos.add(new UserInfo(user));
                        }

                        sendResult(new AuctionResult(true, "Get users successful", userInfos));
                        break;
                    }
                    case GET_ONLINE_USERS:{
                        if (!(currentUser instanceof Admin)) {
                            sendResult(new AuctionResult(false, "Only Admin can view online users", null));
                            break;
                        }
                        List<User> onlineUsers = auctionManager.getOnlineUsers();

                        List<UserInfo> userInfos = new ArrayList<>();

                        for (User user : onlineUsers) {
                            userInfos.add(new UserInfo(user));
                        }
                        sendResult(new AuctionResult(true, "Get online users successful", userInfos));

                        break;
                    }
                    case BAN_USER:{
                        if (!(currentUser instanceof Admin)) {
                            sendResult(new AuctionResult(false, "Only Admin can ban users", null));
                            break;
                        }

                        if (!(request.getData() instanceof String)) {
                            sendResult(new AuctionResult(false, "Invalid user ID", null));
                            break;
                        }

                        String userId = (String) request.getData();

                        // Tìm tài khoản trong hệ thống
                        User targetUser = authenticationService.getUserById(userId);

                        if (targetUser == null) {
                            sendResult(new AuctionResult(false, "User not found", null));
                            break;
                        }

                        try {
                            Admin admin = (Admin) currentUser;
                            admin.banUser(targetUser);
                            // Ngắt kết nối nếu tài khoản đang online
                            auctionManager.disconnectUser(userId);

                            sendResult(new AuctionResult(true, "Ban user successful", userId));

                        } catch (IllegalArgumentException e) {
                            sendResult(new AuctionResult(false, e.getMessage(), null));
                        }
                        break;
                    }
                    case SET_AUTO_BID:{
                        if (!(currentUser instanceof Bidder)) {
                            sendResult(new AuctionResult(false, "Only Bidder can enable auto bid", null));
                            break;
                        }
                        if (!(request.getData() instanceof AutoBidRequest)) {
                            sendResult(new AuctionResult(false, "Invalid auto bid request", null));
                            break;
                        }

                        AutoBidRequest autoBidRequest = (AutoBidRequest) request.getData();
                        String auctionId = autoBidRequest.getAuctionId();
                        long maxAmount = autoBidRequest.getMaxAmount();

                        Auction auction = auctionManager.getAuction(auctionId);

                        if (auction == null) {
                            sendResult(new AuctionResult(false, "Auction not found", null));
                            break;
                        }

                        try {
                            auctionManager.registerAutoBid(auction, (Bidder) currentUser, maxAmount);
                            sendResult(new AuctionResult(true, "Auto bid enabled successfully", null));
                        } catch (IllegalArgumentException e) {
                            sendResult(new AuctionResult(false, e.getMessage(), null));
                        }

                        break;

                    }
                    case DISABLE_AUTO_BID:{
                        if (!(currentUser instanceof Bidder)) {
                            sendResult(new AuctionResult(false, "Only Bidder can disable auto bid", null));
                            break;
                        }

                        if (!(request.getData() instanceof AutoBidRequest)) {
                            sendResult(new AuctionResult(false, "Invalid auto bid request", null));
                            break;
                        }

                        AutoBidRequest autoBidRequest = (AutoBidRequest) request.getData();
                        String auctionId = autoBidRequest.getAuctionId();

                        if (auctionId == null || auctionId.trim().isEmpty()) {
                            sendResult(new AuctionResult(false, "Invalid auction ID", null));
                            break;
                        }

                        boolean disabled = auctionManager.disableAutoBid(auctionId, currentUser.getId());

                        if (disabled) {
                            sendResult(new AuctionResult(true, "Auto bid disabled successfully", null));
                        } else {
                            sendResult(new AuctionResult(false, "No active auto bid found", null));
                        }

                        break;
                    }
                    case UPDATE_AUTO_BID_SETTING: {
                        AutoBidSettingRequest data = (AutoBidSettingRequest) request.getData();
                        AuctionResult result = auctionManager.updateAutoBidSetting(
                                (Bidder) currentUser,
                                data.isEnabled(),
                                data.getMaxBidLimit()
                        );

                        sendResult(result);
                        break;
                    }
                    default: {
                        sendResult(new AuctionResult(false, "Unsupported request type", null));
                        break;
                    }
                }
            }


        }catch (EOFException e) {
            System.out.println("Client disconnected: " + socket.getInetAddress());
        }catch (IOException | ClassNotFoundException e) {
            System.err.println("Client connection error: " + e.getMessage());
        }finally{
            if (currentUser != null) {
                authenticationService.logout(currentUser.getId());
                currentUser = null;
            }
            auctionManager.removeClient(this);
            closeConnection();

        }
    }

    // tìm kiếm item mà user sở hữu, chờ thanh toán
    private Item findOwnedItem(String itemId) {
        if (itemId == null || currentUser == null) {
            return null;
        }

        if (currentUser instanceof Seller) {
            Seller seller = (Seller) currentUser;
            return seller.getItemSellerHave().get(itemId);
        }

        if (currentUser instanceof Bidder) {
            Bidder bidder = (Bidder) currentUser;
            Item item = bidder.getItemBidderHave().get(itemId);
            if (item != null) {
                return item;
            }
            for (Auction auction : bidder.getItemsPendingPayment().values()) {
                if (auction.getItem().getId().equals(itemId)) {
                    return auction.getItem();
                }
            }
        }

        return null;
    }

    // Gửi dữ liệu đến Client
    public synchronized void sendResult(AuctionResult result) throws IOException {
        if (socket.isClosed() || output == null) {
            throw new IOException("Client is not connected");
        }
        try {
            output.writeObject(result);
            output.flush();
            output.reset(); // Xóa tham chiếu cũ trong bộ nhớ đệm serialization
        }catch (IOException e){
            closeConnection();
        }
    }


    // Gửi Event chủ động từ Server đến Client
    public synchronized void sendEvent(ServerEvent event) throws IOException {
        if (socket.isClosed() || output == null) {
            throw new IOException("Client is not connected");
        }
        try {
            output.writeObject(event);
            output.flush();
            output.reset();
        } catch (IOException e) {
            closeConnection();
            throw e;
        }
    }


    // Đóng kết nối
    public void closeConnection() {
        try {
            if (socket != null && !socket.isClosed()){
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing connection: " + e.getMessage());
        }
    }

    public User getCurrentUser() {
        return currentUser;
    }
}