package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;

import com.N8.server.database.DatabaseConnection;
import com.N8.server.repositories.AuctionRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.BidRepository;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.BidderItemRepository;
import com.N8.server.repositories.SellerRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

// Service điều phối việc lưu trữ dữ liệu Auction
// và các thực thể liên quan.
// Repository thực hiện SQL, Service quản lý Transaction chung.
public class AuctionPersistenceService {

    // Instance Persistence Service dùng chung trong toàn bộ Server.
    private static volatile AuctionPersistenceService instance;

    private final BidRepository bidRepository;
    private final AuctionRepository auctionRepository;
    private final ItemRepository itemRepository;
    private final BidderItemRepository bidderItemRepository;

    public AuctionPersistenceService(
            BidRepository bidRepository,
            AuctionRepository auctionRepository,
            ItemRepository itemRepository,
            BidderItemRepository bidderItemRepository
    ) {
        if (bidRepository == null
                || auctionRepository == null
                || itemRepository == null
                || bidderItemRepository == null) {

            throw new IllegalArgumentException(
                    "Repository không được null."
            );
        }

        this.bidRepository = bidRepository;
        this.auctionRepository = auctionRepository;
        this.itemRepository = itemRepository;
        this.bidderItemRepository = bidderItemRepository;
    }

    /**
     * Đăng ký Persistence Service duy nhất cho Server.
     * DatabaseBootstrap gọi phương thức này sau khi khởi tạo Repository.
     */
    public static synchronized void initialize(
            AuctionPersistenceService service) {

        if (service == null) {
            throw new IllegalArgumentException(
                    "AuctionPersistenceService không được null."
            );
        }

        if (instance != null && instance != service) {
            throw new IllegalStateException(
                    "AuctionPersistenceService đã được khởi tạo."
            );
        }

        instance = service;
    }

    /**
     * Lấy Persistence Service dùng chung.
     */
    public static AuctionPersistenceService getInstance() {

        AuctionPersistenceService current = instance;

        if (current == null) {
            throw new IllegalStateException(
                    "AuctionPersistenceService chưa được khởi tạo."
            );
        }

        return current;
    }

    // Đảm bảo câu lệnh UPDATE thực sự thay đổi được bản ghi.
    // Nếu trạng thái trong Database không còn như mong đợi,
    // dừng transaction để tránh lưu dữ liệu không đồng nhất.
    private void requireUpdated(boolean updated, String errorMessage) {
        if (!updated) {
            throw new IllegalStateException(errorMessage);
        }
    }

    // Ghi nhận lỗi khi không thể đồng bộ dữ liệu xuống Database.
    private void logPersistenceError(String operation, SQLException e) {
        System.err.println(
                "Lỗi Database khi " + operation + ": " + e.getMessage()
        );

        e.printStackTrace();
    }

    private IllegalStateException persistenceFailure(String operation, SQLException e) {
        logPersistenceError(operation, e);

        return new IllegalStateException(
                "Không thể " + operation
                        + " trong Database. Thao tác chưa được xác nhận.",
                e
        );
    }

    // Đối chiếu chính xác lịch sử Bid trong RAM với dữ liệu đã lưu.
    // So sánh ID, người trả giá, số tiền và thời điểm tạo Bid.
    private boolean sameBidHistoryInDatabase(Auction auction)
            throws SQLException {

        List<Bid> expectedBids = auction.getBids();

        if (expectedBids == null) {
            return false;
        }

        // Truy vấn trực tiếp Database.
        List<Bid> storedBids =
                bidRepository.findByAuctionId(auction.getId());

        if (expectedBids.size() != storedBids.size()) {
            return false;
        }

        Map<String, Bid> storedBidsById = new HashMap<>();

        for (Bid storedBid : storedBids) {

            if (storedBid == null
                    || storedBid.getId() == null
                    || storedBid.getBidder() == null) {
                return false;
            }

            if (storedBidsById.put(storedBid.getId(), storedBid) != null) {
                return false;
            }
        }

        for (Bid expectedBid : expectedBids) {

            if (expectedBid == null
                    || expectedBid.getId() == null
                    || expectedBid.getBidder() == null) {
                return false;
            }

            Bid storedBid = storedBidsById.get(expectedBid.getId());

            if (storedBid == null
                    || storedBid.getAmount() != expectedBid.getAmount()
                    || !Objects.equals(
                    storedBid.getBidder().getId(),
                    expectedBid.getBidder().getId()
            )
                    || !Objects.equals(
                    storedBid.getCreatetime(),
                    expectedBid.getCreatetime()
            )) {

                return false;
            }
        }

        return true;
    }

    // Kiểm tra kết quả của giai đoạn kết thúc Auction đã được commit chưa.
    // Có xét trường hợp Auction đã chuyển tiếp sang PAID hoặc CANCELED
    // do xử lý thanh toán sau đó.
    private boolean auctionResultAlreadyPersisted(Auction auction)
            throws SQLException {

        if (auction == null
                || auction.getItem() == null
                || auction.getSeller() == null) {
            return false;
        }

        AuctionStatus memoryStatus = auction.getAucionStatus();

        if (memoryStatus != AuctionStatus.FINISHED
                && memoryStatus != AuctionStatus.CANCELED
                && memoryStatus != AuctionStatus.PAID) {
            return false;
        }

        if (!auctionRepository.existsInDatabase(
                auction.getId(),
                auction.getItem().getId(),
                auction.getSeller().getId()
        )) {
            return false;
        }

        AuctionStatus databaseStatus =
                auctionRepository.findStatusInDatabase(auction.getId());

        if (!sameBidHistoryInDatabase(auction)) {
            return false;
        }

        // Auction bị hủy do không có người trả giá.
        if (auction.getBids().isEmpty()) {
            return databaseStatus == AuctionStatus.CANCELED;
        }

        // Có Bid: giai đoạn lưu kết quả đã hoàn tất nếu Database
        // đã ghi nhận FINISHED hoặc đã chuyển sang trạng thái thanh toán.
        return databaseStatus == AuctionStatus.FINISHED
                || databaseStatus == AuctionStatus.PAID
                || databaseStatus == AuctionStatus.CANCELED;
    }

    /**
     * Lưu một phiên đấu giá mới và cập nhật trạng thái Item
     * trong cùng một Transaction.
     *
     * Item phải đang AVAILABLE trong Database.
     *
     * Nếu Transaction thất bại, trạng thái Item trong RAM
     * được khôi phục về AVAILABLE.
     *
     * Chỉ đưa Auction vào IdentityMap sau khi Commit thành công.
     *
     * @param auction Phiên đấu giá mới cần lưu
     * @throws SQLException nếu thao tác Database thất bại
     */
    public void saveNewAuction(Auction auction) throws SQLException {
        if (auction == null
                || auction.getId() == null
                || auction.getId().isBlank()
                || auction.getItem() == null
                || auction.getSeller() == null
                || auction.getSeller().getId() == null
                || auction.getSeller().getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Thông tin phiên đấu giá không hợp lệ."
            );
        }

        Item item = auction.getItem();

        if (item.getId() == null || item.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "ID sản phẩm không hợp lệ."
            );
        }

        // Nếu Auction đã được lưu từ lần gọi trước,
        // không thực hiện lại INSERT.
        if (auctionRepository.existsInDatabase(
                auction.getId(),
                item.getId(),
                auction.getSeller().getId()
        )) {
            auctionRepository.cacheAfterCommit(auction);
            return;
        }

        if (auction.getAucionStatus() != AuctionStatus.OPEN
                || item.getStatus() != ItemStatus.IN_AUCTION) {

            throw new IllegalStateException(
                    "Trạng thái phiên đấu giá hoặc sản phẩm không hợp lệ."
            );
        }

        boolean committed = false;

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // Bước 1: Chuyển Item từ AVAILABLE sang IN_AUCTION.
                // Chỉ cập nhật nếu trạng thái hiện tại trong Database
                // vẫn là AVAILABLE.
                requireUpdated(
                        itemRepository.updateIfStatus(
                                connection,
                                item,
                                ItemStatus.AVAILABLE
                        ),
                        "Không thể chuyển Item từ AVAILABLE sang IN_AUCTION."
                );

                // Bước 2: Lưu phiên đấu giá bằng cùng Connection.
                auctionRepository.save(connection, auction);

                // Bước 3: Xác nhận cả hai thao tác.
                connection.commit();
                committed = true;

            } catch (SQLException | RuntimeException e) {

                // Nếu một thao tác thất bại, hủy toàn bộ thay đổi.
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

            // Bước 4: Chỉ lưu Auction vào IdentityMap sau Commit.
            auctionRepository.cacheAfterCommit(auction);

        } catch (SQLException | RuntimeException e) {

            // Constructor Auction đã chuyển Item sang IN_AUCTION.
            // Nếu Database chưa Commit thành công, khôi phục trạng thái.
            if (!committed) {
                item.setStatus(ItemStatus.AVAILABLE);
            }

            throw e;
        }
    }

    /**
     * Lưu một lượt Bid vừa được chấp nhận cùng trạng thái Auction và Bidder.
     *
     * Các thao tác được thực hiện trong cùng một Transaction:
     * - Lưu Bid mới.
     * - Cập nhật giá và thời gian kết thúc Auction.
     * - Cập nhật số dư và tiền đang khóa của Bidder.
     */
    public void saveSuccessfulBid(Auction auction, Bid bid)
            throws SQLException {

        if (auction == null || auction.getId() == null
                || auction.getId().isBlank()
                || bid == null || bid.getId() == null
                || bid.getId().isBlank()
                || bid.getBidder() == null
                || bid.getBidder().getId() == null) {

            throw new IllegalArgumentException(
                    "Thông tin Auction hoặc Bid không hợp lệ."
            );
        }

        synchronized (auction) {

            // Đảm bảo Bid thực sự thuộc lịch sử của Auction.
            boolean bidBelongsToAuction = false;

            for (Bid currentBid : auction.getBids()) {

                if (currentBid != null
                        && bid.getId().equals(currentBid.getId())) {

                    bidBelongsToAuction = true;
                    break;
                }
            }

            if (!bidBelongsToAuction) {
                throw new IllegalArgumentException(
                        "Bid không thuộc lịch sử của Auction."
                );
            }

            try (Connection connection = DatabaseConnection.getConnection()) {

                connection.setAutoCommit(false);

                try {

                    // Bước 1: Chỉ INSERT nếu Bid chưa tồn tại.
                    if (!bidRepository.existsExact(
                            connection,
                            auction.getId(),
                            bid
                    )) {
                        bidRepository.save(
                                connection,
                                auction.getId(),
                                bid
                        );
                    }

                    // Bước 2: Cập nhật giá và thời gian kết thúc Auction.
                    requireUpdated(
                            auctionRepository.update(connection, auction),
                            "Không thể cập nhật Auction sau khi đặt giá."
                    );

                    // Bước 3: Cập nhật tài chính Bidder.
                    if (!BidderRepository.update(
                            connection,
                            bid.getBidder()
                    )) {
                        throw new SQLException(
                                "Không thể cập nhật thông tin Bidder: "
                                        + bid.getBidder().getId()
                        );
                    }

                    // Bước 4: Xác nhận toàn bộ Transaction.
                    connection.commit();

                } catch (SQLException | RuntimeException e) {

                    try {
                        connection.rollback();
                    } catch (SQLException rollbackException) {
                        e.addSuppressed(rollbackException);
                    }

                    throw e;
                }
            }
        }
    }

    /**
     * Lưu toàn bộ dữ liệu của Auction khi phiên đấu giá kết thúc.
     *
     * Các thao tác được thực hiện trong cùng một Transaction:
     * - Cập nhật trạng thái Auction.
     * - Lưu toàn bộ lịch sử Bid.
     * - Cập nhật thông tin tài chính của các Bidder.
     * - Cập nhật trạng thái và giá cuối cùng của Item.
     *
     * Mỗi Bidder chỉ được cập nhật một lần.
     *
     * @param auction Auction đã kết thúc
     * @throws SQLException nếu thao tác Database thất bại
     */
    public void persistAuctionAfterRunning(Auction auction) throws SQLException {
        if (auction == null
                || auction.getId() == null
                || auction.getId().isBlank()
                || auction.getItem() == null) {

            throw new IllegalArgumentException(
                    "Thông tin phiên đấu giá không hợp lệ."
            );
        }

        // Xác nhận giai đoạn kết thúc đã được lưu trước đó.
        if (auctionResultAlreadyPersisted(auction)) {
            return;
        }

        AuctionStatus finalStatus = auction.getAucionStatus();

        if (finalStatus != AuctionStatus.FINISHED
                && finalStatus != AuctionStatus.CANCELED) {

            throw new IllegalStateException(
                    "Phiên đấu giá chưa chuyển sang trạng thái kết thúc."
            );
        }

        Item item = auction.getItem();

        if (item.getId() == null || item.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "ID sản phẩm không hợp lệ."
            );
        }

        // Lấy bản sao danh sách Bid trong RAM.
        List<Bid> bids = auction.getBids();

        // Kiểm tra tính nhất quán giữa trạng thái Auction và lịch sử Bid.
        if (finalStatus == AuctionStatus.FINISHED
                && bids.isEmpty()) {

            throw new IllegalStateException(
                    "Phiên đấu giá đã kết thúc nhưng không có lịch sử trả giá."
            );
        }

        if (finalStatus == AuctionStatus.CANCELED
                && !bids.isEmpty()) {

            throw new IllegalStateException(
                    "Phiên đấu giá bị hủy nhưng vẫn có lịch sử trả giá."
            );
        }

        // Kiểm tra Bid và Bidder, đồng thời loại bỏ ID trùng.
        Set<String> bidIds = new HashSet<>();

        Bid highestBid = auction.getHighestBid();

        for (Bid bid : bids) {

            if (bid == null
                    || bid.getId() == null
                    || bid.getId().isBlank()
                    || bid.getBidder() == null
                    || bid.getBidder().getId() == null
                    || bid.getBidder().getId().isBlank()) {

                throw new IllegalArgumentException(
                        "Thông tin lượt trả giá không hợp lệ."
                );
            }

            if (!bidIds.add(bid.getId())) {
                throw new IllegalStateException(
                        "Lịch sử đấu giá chứa lượt trả giá bị trùng ID."
                );
            }
        }

        if (finalStatus == AuctionStatus.FINISHED) {

            if (highestBid == null
                    || !bidIds.contains(highestBid.getId())
                    || highestBid.getAmount() != auction.getCurrentPrice()) {

                throw new IllegalStateException(
                        "Thông tin người trả giá cao nhất không khớp lịch sử đấu giá."
                );
            }

            if (item.getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Sản phẩm chưa ở trạng thái chờ thanh toán."
                );
            }

            if (item.getFinalPrice() != auction.getCurrentPrice()) {
                throw new IllegalStateException(
                        "Giá cuối cùng của sản phẩm không khớp với giá kết thúc của phiên đấu giá."
                );
            }

        } else {

            // Theo Auction.finishAuction() hiện tại,
            // phiên bị CANCELED khi không có người tham gia trả giá.
            if (highestBid != null
                    || item.getStatus() != ItemStatus.AVAILABLE) {

                throw new IllegalStateException(
                        "Trạng thái sản phẩm của phiên đấu giá không hợp lệ."
                );
            }
        }

        // Lưu trạng thái Item ban đầu để khôi phục RAM nếu transaction lỗi.
        ItemStatus oldItemStatus = item.getStatus();

        // Auction kết thúc mà không có Bid:
        // sản phẩm được đưa trở lại trạng thái có thể đấu giá.
        if (finalStatus == AuctionStatus.CANCELED) {
            item.setStatus(ItemStatus.AVAILABLE);
        }

        boolean committed = false;

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // BƯỚC 1:
                // Cập nhật trạng thái Auction có điều kiện.
                requireUpdated(
                        auctionRepository.updateAfterRunning(connection, auction),
                        "Không thể cập nhật trạng thái kết thúc của Auction."
                );

                // BƯỚC 2:
                // Lưu những Bid chưa được ghi nhận trước đó.
                for (Bid bid : bids) {

                    if (!bidRepository.existsExact(
                            connection,
                            auction.getId(),
                            bid
                    )) {
                        bidRepository.save(
                                connection,
                                auction.getId(),
                                bid
                        );
                    }
                }

                // BƯỚC 3:
                // Cập nhật thông tin mỗi Bidder đúng một lần.
                // Một Bidder có thể xuất hiện trong nhiều lượt trả giá.
                Set<String> updatedBidderIds = new HashSet<>();

                for (Bid bid : bids) {

                    Bidder bidder = bid.getBidder();

                    if (updatedBidderIds.add(bidder.getId())) {

                        boolean bidderUpdated =
                                BidderRepository.update(
                                        connection,
                                        bidder
                                );

                        if (!bidderUpdated) {
                            throw new SQLException(
                                    "Không thể cập nhật thông tin Bidder: "
                                            + bidder.getId()
                            );
                        }
                    }
                }

                // BƯỚC 4:
                // Cập nhật trạng thái và giá cuối cùng của Item.
                requireUpdated(
                        itemRepository.updateIfStatus(
                                connection,
                                item,
                                ItemStatus.IN_AUCTION
                        ),
                        "Không thể cập nhật trạng thái Item sau khi Auction kết thúc."
                );

                // BƯỚC 5:
                // Chỉ xác nhận khi toàn bộ thao tác thành công.
                connection.commit();
                committed = true;

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

        } catch (SQLException | RuntimeException e) {

            // Nếu chưa Commit, khôi phục trạng thái Item trong RAM.
            if (!committed) {
                item.setStatus(oldItemStatus);
            }

            throw e;
        }
    }

    /**
     * Lưu kết quả thanh toán thành công trong một Transaction.
     *
     * Các thay đổi nghiệp vụ trên Bidder, Seller, Item và Auction
     * phải được thực hiện trước khi gọi phương thức này.
     *
     * Phương thức chỉ lưu dữ liệu, không thực hiện nghiệp vụ thanh toán.
     */
    public void saveSuccessfulPayment(
            Bidder bidder,
            Auction auction
    ) throws SQLException {

        if (bidder == null
                || bidder.getId() == null
                || bidder.getId().isBlank()
                || auction == null
                || auction.getId() == null
                || auction.getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Thông tin thanh toán không hợp lệ."
            );
        }

        Item item = auction.getItem();
        Seller seller = auction.getSeller();
        Bid highestBid = auction.getHighestBid();

        if (item == null
                || seller == null
                || highestBid == null
                || highestBid.getBidder() == null
                || highestBid.getBidder().getId() == null) {

            throw new IllegalStateException(
                    "Thông tin sản phẩm, người bán hoặc người thắng không hợp lệ."
            );
        }

        if (!highestBid.getBidder().getId().equals(bidder.getId())) {
            throw new IllegalStateException(
                    "Bidder không phải người thắng phiên đấu giá."
            );
        }

        // Auction PAID và quan hệ sở hữu cùng tồn tại chứng minh
        // transaction thanh toán thành công đã được commit.
        if (auctionRepository.findStatusInDatabase(auction.getId())
                == AuctionStatus.PAID
                && auctionRepository.existsInDatabase(
                auction.getId(),
                item.getId(),
                seller.getId()
        )
                && bidderItemRepository.existsInDatabase(
                auction.getId(),
                bidder.getId(),
                item.getId()
        )) {
            return;
        }

        if (auction.getAucionStatus() != AuctionStatus.PAID
                || item.getStatus() != ItemStatus.SOLD) {

            throw new IllegalStateException(
                    "Auction hoặc Item chưa hoàn tất thanh toán."
            );
        }

        if (item.getFinalPrice() != auction.getCurrentPrice()
                || highestBid.getAmount() != auction.getCurrentPrice()) {

            throw new IllegalStateException(
                    "Giá thanh toán không khớp với kết quả đấu giá."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // Bước 1: FINISHED -> PAID.
                requireUpdated(
                        auctionRepository.updateAfterPayment(connection, auction),
                        "Không thể cập nhật trạng thái Auction sau thanh toán."
                );

                // Bước 2: PENDING_PAYMENT -> SOLD.
                requireUpdated(
                        itemRepository.updateIfStatus(
                                connection,
                                item,
                                ItemStatus.PENDING_PAYMENT
                        ),
                        "Không thể chuyển Item từ PENDING_PAYMENT sang SOLD."
                );

                // Bước 3: Lưu số dư và tiền khóa của Bidder.
                if (!BidderRepository.update(connection, bidder)) {
                    throw new SQLException(
                            "Không thể cập nhật thông tin tài chính của Bidder."
                    );
                }

                // Bước 4: Lưu số dư Seller.
                if (!SellerRepository.update(connection, seller)) {
                    throw new SQLException(
                            "Không thể cập nhật số dư của Seller."
                    );
                }

                // Bước 5: Lưu quan hệ sở hữu sản phẩm.
                bidderItemRepository.save(
                        connection,
                        bidder,
                        item,
                        auction
                );

                // Bước 6: Xác nhận toàn bộ transaction.
                connection.commit();

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }

    /**
     * Lưu kết quả từ chối thanh toán trong một Transaction.
     *
     * Các thay đổi nghiệp vụ trong bộ nhớ phải được thực hiện
     * trước khi gọi phương thức này.
     */
    public void saveRejectedPayment(
            Bidder bidder,
            Auction auction
    ) throws SQLException {

        if (bidder == null
                || bidder.getId() == null
                || bidder.getId().isBlank()
                || auction == null
                || auction.getId() == null
                || auction.getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Thông tin thanh toán không hợp lệ."
            );
        }

        Item item = auction.getItem();
        Seller seller = auction.getSeller();
        Bid highestBid = auction.getHighestBid();

        if (item == null
                || seller == null
                || highestBid == null
                || highestBid.getBidder() == null
                || highestBid.getBidder().getId() == null) {

            throw new IllegalStateException(
                    "Thông tin sản phẩm, người bán hoặc người thắng không hợp lệ."
            );
        }

        if (!highestBid.getBidder().getId().equals(bidder.getId())) {
            throw new IllegalStateException(
                    "Bidder không phải người thắng phiên đấu giá."
            );
        }

        // Phân biệt phiên bị từ chối thanh toán với phiên bị hủy
        // do không có người tham gia trả giá bằng lịch sử Bid.
        if (auctionRepository.findStatusInDatabase(auction.getId())
                == AuctionStatus.CANCELED
                && !auction.getBids().isEmpty()
                && auctionRepository.existsInDatabase(
                auction.getId(),
                item.getId(),
                seller.getId()
        )
                && sameBidHistoryInDatabase(auction)
                && !bidderItemRepository.existsInDatabase(
                auction.getId(),
                bidder.getId(),
                item.getId()
        )) {
            return;
        }

        if (auction.getAucionStatus() != AuctionStatus.CANCELED
                || item.getStatus() != ItemStatus.AVAILABLE) {

            throw new IllegalStateException(
                    "Auction hoặc Item chưa ở trạng thái từ chối thanh toán."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // BƯỚC 1:
                // Chuyển Auction từ FINISHED sang CANCELED.
                requireUpdated(
                        auctionRepository.updateAfterPayment(connection, auction),
                        "Không thể cập nhật trạng thái Auction sau khi từ chối thanh toán."
                );

                // BƯỚC 2:
                // Chuyển Item từ PENDING_PAYMENT sang AVAILABLE.
                requireUpdated(
                        itemRepository.updateIfStatus(
                                connection,
                                item,
                                ItemStatus.PENDING_PAYMENT
                        ),
                        "Không thể chuyển Item từ PENDING_PAYMENT sang AVAILABLE."
                );

                // Bước 3: Cập nhật số dư và tiền khóa của Bidder.
                if (!BidderRepository.update(connection, bidder)) {
                    throw new SQLException(
                            "Không thể cập nhật thông tin tài chính của Bidder."
                    );
                }

                // Bước 4: Cập nhật số dư Seller.
                if (!SellerRepository.update(connection, seller)) {
                    throw new SQLException(
                            "Không thể cập nhật số dư của Seller."
                    );
                }

                // Bước 5: Xác nhận transaction.
                connection.commit();

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }

    // Các wrapper không nuốt lỗi Database.
// Nếu ghi thất bại, đẩy lỗi lên tầng gọi để không trả thành công giả.

    public void saveNewAuctionSafely(Auction auction) {
        try {
            saveNewAuction(auction);
        } catch (SQLException e) {
            throw persistenceFailure("lưu Auction mới", e);
        }
    }

    public void saveSuccessfulBidSafely(Auction auction, Bid bid) {
        try {
            saveSuccessfulBid(auction, bid);
        } catch (SQLException e) {
            throw persistenceFailure("lưu Bid thành công", e);
        }
    }

    public void persistAuctionAfterRunningSafely(Auction auction) {
        try {
            persistAuctionAfterRunning(auction);
        } catch (SQLException e) {
            throw persistenceFailure("lưu kết quả Auction", e);
        }
    }

    public void saveSuccessfulPaymentSafely(Bidder bidder, Auction auction) {
        try {
            saveSuccessfulPayment(bidder, auction);
        } catch (SQLException e) {
            throw persistenceFailure("lưu thanh toán thành công", e);
        }
    }

    public void saveRejectedPaymentSafely(Bidder bidder, Auction auction) {
        try {
            saveRejectedPayment(bidder, auction);
        } catch (SQLException e) {
            throw persistenceFailure("lưu từ chối thanh toán", e);
        }
    }

    public void updateBidderSafely(Bidder bidder) {
        if (bidder == null) {
            throw new IllegalArgumentException("Bidder không hợp lệ.");
        }

        try {
            if (!BidderRepository.update(bidder)) {
                throw persistenceFailure(
                        "cập nhật Bidder",
                        new SQLException(
                                "Không tìm thấy bản ghi Bidder: " + bidder.getId()
                        )
                );
            }
        } catch (SQLException e) {
            throw persistenceFailure("cập nhật Bidder", e);
        }
    }

    public void updateSellerSafely(Seller seller) {
        if (seller == null) {
            throw new IllegalArgumentException("Seller không hợp lệ.");
        }

        try {
            if (!SellerRepository.update(seller)) {
                throw persistenceFailure(
                        "cập nhật Seller",
                        new SQLException(
                                "Không tìm thấy bản ghi Seller: " + seller.getId()
                        )
                );
            }
        } catch (SQLException e) {
            throw persistenceFailure("cập nhật Seller", e);
        }
    }
}