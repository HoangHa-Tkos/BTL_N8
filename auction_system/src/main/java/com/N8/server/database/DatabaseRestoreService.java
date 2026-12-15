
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

        restoreBidders();
        restoreSellers();
        restoreItems();
        restoreAuctions();
        restoreBids();
        restorePendingPayments();
        bidderItemRepository.restoreAll();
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
    private void restoreAuctions() throws SQLException {

        // Lấy danh sách ID của tất cả phiên đấu giá.
        List<String> auctionIds = auctionRepository.findAllIds();

        for (String auctionId : auctionIds) {

            // Khôi phục đối tượng Auction từ database.
            Auction auction = auctionRepository.findById(auctionId);

            // Dừng quá trình khôi phục nếu dữ liệu không hợp lệ.
            if (auction == null) {
                throw new SQLException("Không thể khôi phục Auction có ID: " + auctionId);
            }

            // Đăng ký Auction đã khôi phục vào bộ quản lý chung.
            AuctionManager.getInstance().registerAuction(auction);
        }
    }


    // Khôi phục lịch sử đặt giá của từng phiên đấu giá
    private void restoreBids() throws SQLException {
        List<String> auctionIds = auctionRepository.findAllIds();

        for (String auctionId : auctionIds) {
            Auction auction = auctionRepository.findById(auctionId);

            if (auction == null) {
                throw new SQLException("Không tìm thấy Auction có ID: " + auctionId);
            }

            bidRepository.restoreBids(auction);
        }
    }

    // Khôi phục danh sách phiên đấu giá đang chờ người thắng thanh toán
    private void restorePendingPayments() throws SQLException {
        List<String> auctionIds = auctionRepository.findAllIds();

        for (String auctionId : auctionIds) {
            Auction auction = auctionRepository.findById(auctionId);

            if (auction == null) {
                throw new SQLException("Không tìm thấy Auction có ID: " + auctionId);
            }

            if (auction.getAucionStatus() == AuctionStatus.FINISHED) {
                Bid highestBid = auction.getHighestBid();

                if (highestBid != null) {
                    Bidder winner = highestBid.getBidder();
                    winner.restorePendingPaymentItem(auction);
                }
            }
        }
    }
}
