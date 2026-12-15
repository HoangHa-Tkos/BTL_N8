
package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.repositories.AuctionRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.BidRepository;

import java.sql.Connection;
import java.sql.SQLException;

// Service điều phối việc lưu dữ liệu của một lượt đặt giá.
// Các Repository chỉ thực hiện thao tác SQL,
// còn Service chịu trách nhiệm quản lý Transaction chung.
public class AuctionPersistenceService {

    private final BidRepository bidRepository;
    private final BidderRepository bidderRepository;
    private final AuctionRepository auctionRepository;

    public AuctionPersistenceService(BidRepository bidRepository, BidderRepository bidderRepository, AuctionRepository auctionRepository) {

        if (bidRepository == null || bidderRepository == null || auctionRepository == null) {
            throw new IllegalArgumentException("Repository không được null");
        }

        this.bidRepository = bidRepository;
        this.bidderRepository = bidderRepository;
        this.auctionRepository = auctionRepository;
    }


    // Lưu một lượt đặt giá đã được Auction chấp nhận.
    // Ba thay đổi trong Database được thực hiện bằng cùng một Connection.
    public void persistAcceptedBid(Auction auction, Bid bid) throws SQLException {

        if (auction == null || bid == null || bid.getBidder() == null || auction.getId() == null || bid.getId() == null) {
            throw new IllegalArgumentException("Auction hoặc Bid không hợp lệ");
        }

        // Chỉ lưu Bid đã thực sự được thêm vào Auction.
        // Điều này tránh lưu một Bid chưa qua kiểm tra nghiệp vụ.
        Bid highestBid = auction.getHighestBid();

        if (highestBid == null || !highestBid.getId().equals(bid.getId())) {
            throw new IllegalStateException("Bid chưa được Auction chấp nhận");
        }

        // Xác nhận Bid nằm trong danh sách lịch sử của Auction.
        boolean bidExistsInAuction = auction.getBids().stream().anyMatch(existing -> existing.getId().equals(bid.getId()));

        if (!bidExistsInAuction) {
            throw new IllegalStateException("Bid không thuộc phiên đấu giá này");
        }

        Bidder bidder = bid.getBidder();

        try (Connection connection = DatabaseConnection.getConnection()) {

            // Lưu chế độ Auto Commit ban đầu để khôi phục
            // sau khi transaction kết thúc.
            boolean oldAutoCommit = connection.getAutoCommit();

            // Tắt Auto Commit để tự quản lý transaction.
            connection.setAutoCommit(false);

            try {

                // Bước 1: Lưu lượt đặt giá mới.
                bidRepository.save(connection, auction.getId(), bid);

                // Bước 2: Cập nhật số dư và tiền đang khóa của Bidder.
                // Sử dụng API static nhưng vẫn truyền Connection hiện tại
                // để giữ nguyên transaction chung.
                boolean bidderUpdated = BidderRepository.update(connection, bidder);

                if (!bidderUpdated) {
                    throw new SQLException("Không thể cập nhật thông tin Bidder");
                }

                // Bước 3: Cập nhật giá hiện tại, thời gian kết thúc
                // và trạng thái của phiên đấu giá.
                boolean auctionUpdated = auctionRepository.update(connection, auction);

                if (!auctionUpdated) {
                    throw new SQLException("Không thể cập nhật thông tin Auction");
                }

                // Chỉ xác nhận khi cả ba thao tác đều thành công.
                connection.commit();

            } catch (SQLException | RuntimeException e) {

                // Nếu một thao tác thất bại thì hủy toàn bộ
                // những thay đổi thuộc transaction hiện tại.
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;

            } finally {
                // Khôi phục chế độ Auto Commit ban đầu.
                connection.setAutoCommit(oldAutoCommit);
            }
        }
    }
}
