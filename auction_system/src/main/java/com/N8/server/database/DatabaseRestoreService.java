
package com.N8.server.database;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.server.repositories.AuctionRepository;
import com.N8.server.repositories.BidderItemRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.BidRepository;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.server.repositories.UserRepository;
import com.N8.server.services.AuctionManager;

import java.sql.SQLException;
import java.util.List;
import java.util.ArrayList;

public class DatabaseRestoreService {
    private final UserRepository userRepository;
    private final BidderRepository bidderRepository;
    private final SellerRepository sellerRepository;
    private final ItemRepository itemRepository;
    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final BidderItemRepository bidderItemRepository;

    private boolean restoreAttempted = false;

    public DatabaseRestoreService(UserRepository userRepository, BidderRepository bidderRepository, SellerRepository sellerRepository, ItemRepository itemRepository, AuctionRepository auctionRepository, BidRepository bidRepository, BidderItemRepository bidderItemRepository) {
        this.userRepository = userRepository;
        this.bidderRepository = bidderRepository;
        this.sellerRepository = sellerRepository;
        this.itemRepository = itemRepository;
        this.auctionRepository = auctionRepository;
        this.bidRepository = bidRepository;
        this.bidderItemRepository = bidderItemRepository;
    }

    // Khôi phục toàn bộ dữ liệu khi khởi động server
    public synchronized void restoreAll() throws SQLException {
        if (restoreAttempted) {
            throw new IllegalStateException("Quá trình khôi phục dữ liệu đã được thực hiện.");
        }

        restoreAttempted = true;

        // Bước 1: Khôi phục người dùng trước.
        restoreBidders();
        restoreSellers();

        // Bước 2: Khôi phục sản phẩm.
        restoreItems();

        // Bước 3: Khôi phục Auction nhưng chưa đăng ký vào AuctionManager.
        List<Auction> restoredAuctions = restoreAuctions();

        // Bước 4: Khôi phục lịch sử trả giá.
        restoreBids(restoredAuctions);

        // Bước 5: Khôi phục các phiên đang chờ thanh toán.
        restorePendingPayments(restoredAuctions);

        // Bước 6: Khôi phục quan hệ sở hữu Bidder - Item.
        bidderItemRepository.restoreAll();

        // Bước 7: Chỉ đăng ký Auction sau khi toàn bộ dữ liệu liên quan
        // đã được khôi phục hoàn chỉnh.
        for (Auction auction : restoredAuctions) {
            AuctionManager.getInstance().registerAuction(auction);
        }
    }

    // Khôi phục tất cả Bidder
    private void restoreBidders() throws SQLException {
        List<String> bidderIds = UserRepository.findIdsByRole("BIDDER");

        for (String bidderId : bidderIds) {
            Bidder bidder = BidderRepository.findById(bidderId);

            if (bidder == null) {
                throw new SQLException("Không thể khôi phục Bidder có ID: " + bidderId);
            }
        }
    }

    // Khôi phục tất cả Seller
    private void restoreSellers() throws SQLException {
        List<String> sellerIds = UserRepository.findIdsByRole("SELLER");

        for (String sellerId : sellerIds) {
            Seller seller = SellerRepository.findById(sellerId);

            if (seller == null) {
                throw new SQLException("Không thể khôi phục Seller có ID: " + sellerId);
            }
        }
    }

    // Khôi phục sản phẩm và danh sách sản phẩm của Seller
    private void restoreItems() throws SQLException {
        List<String> itemIds = itemRepository.findAllIds();

        for (String itemId : itemIds) {
            Item item = itemRepository.findById(itemId);

            if (item == null) {
                throw new SQLException("Không thể khôi phục Item có ID: " + itemId);
            }

            Seller seller = item.getSeller();

            if (seller == null) {
                throw new SQLException("Không tìm thấy Seller của Item: " + itemId);
            }

            if (item.getStatus() != ItemStatus.SOLD) {
                seller.restoreSellerItem(item);
            }
        }
    }

    // Khôi phục các phiên đấu giá

    /**
     * Khôi phục tất cả phiên đấu giá từ database.
     *
     * Mỗi Auction được truy xuất thông qua AuctionRepository.
     * Sau khi khôi phục thành công, Auction được đăng ký vào
     * AuctionManager để các thành phần khác của server có thể
     * truy cập phiên đấu giá thông qua Singleton.
     *
     * @throws SQLException nếu không thể khôi phục Auction
     */
    // Khôi phục tất cả phiên đấu giá từ database.
    private List<Auction> restoreAuctions() throws SQLException {
        List<Auction> restoredAuctions = new ArrayList<>();

        List<String> auctionIds = auctionRepository.findAllIds();

        for (String auctionId : auctionIds) {
            Auction auction = auctionRepository.findById(auctionId);

            if (auction == null) {
                throw new SQLException("Không thể khôi phục Auction có ID: " + auctionId);
            }

            restoredAuctions.add(auction);
        }

        return restoredAuctions;
    }


    // Khôi phục lịch sử đặt giá của từng phiên đấu giá.
    private void restoreBids(List<Auction> auctions) throws SQLException {
        for (Auction auction : auctions) {
            bidRepository.restoreBids(auction);
        }
    }

    // Khôi phục danh sách Auction đang chờ người thắng thanh toán.
    private void restorePendingPayments(List<Auction> auctions)
            throws SQLException {

        for (Auction auction : auctions) {

            if (auction.getAucionStatus() != AuctionStatus.FINISHED) {
                continue;
            }

            Bid highestBid = auction.getHighestBid();
            Item item = auction.getItem();

            // Auction FINISHED bắt buộc phải có người thắng.
            if (highestBid == null
                    || highestBid.getBidder() == null) {
                throw new SQLException(
                        "Auction đã kết thúc nhưng không có người thắng: "
                                + auction.getId()
                );
            }

            // Kiểm tra trạng thái sản phẩm đang chờ thanh toán.
            if (item == null
                    || item.getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new SQLException(
                        "Trạng thái Item không hợp lệ khi khôi phục thanh toán: "
                                + auction.getId()
                );
            }

            // Kiểm tra tính nhất quán về giá.
            if (highestBid.getAmount() != auction.getCurrentPrice()
                    || item.getFinalPrice() != auction.getCurrentPrice()) {
                throw new SQLException(
                        "Giá thanh toán không nhất quán: "
                                + auction.getId()
                );
            }

            // Đưa Auction vào danh sách chờ thanh toán của người thắng.
            Bidder winner = highestBid.getBidder();
            winner.restorePendingPaymentItem(auction);
        }
    }
}
