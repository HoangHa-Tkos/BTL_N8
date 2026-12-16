package com.N8.manual;

import com.N8.client.network.ClientSocket;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.result.AuctionResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Duration;

public class BidPersistenceManualTest {

    private static void checkSuccess(
            AuctionResult result,
            String operation
    ) {
        if (result == null) {
            throw new IllegalStateException(
                    operation + ": Server không trả kết quả."
            );
        }

        System.out.println(
                operation + ": " + result.isSuccess()
                        + " - " + result.getMessage()
        );

        if (!result.isSuccess()) {
            throw new IllegalStateException(
                    operation + " thất bại: " + result.getMessage()
            );
        }
    }

    private static <T> T getData(
            AuctionResult result,
            Class<T> type,
            String operation
    ) {
        checkSuccess(result, operation);

        if (!type.isInstance(result.getData())) {
            throw new IllegalStateException(
                    operation + ": Kiểu dữ liệu trả về không hợp lệ."
            );
        }

        return type.cast(result.getData());
    }

    public static void main(String[] args) {

        // Tạo tên tài khoản riêng cho mỗi lần kiểm thử.
        String suffix = String.valueOf(System.currentTimeMillis());

        String sellerName = "seller_" + suffix;
        String bidderName = "bidder_" + suffix;

        String sellerEmail = sellerName + "@example.com";
        String bidderEmail = bidderName + "@example.com";

        ClientSocket sellerClient = new ClientSocket();
        ClientSocket bidderClient = new ClientSocket();

        try {
            // =====================================
            // 1. ĐĂNG KÝ VÀ ĐĂNG NHẬP SELLER
            // =====================================

            sellerClient.connect();

            checkSuccess(
                    sellerClient.sendRegister(
                            sellerName,
                            sellerEmail,
                            "SellerPass1",
                            "0900000001",
                            "Ha Noi",
                            LocalDate.of(1995, 1, 1),
                            "SELLER"
                    ),
                    "Đăng ký Seller"
            );

            checkSuccess(
                    sellerClient.sendLogin(
                            sellerName,
                            "SellerPass1"
                    ),
                    "Đăng nhập Seller"
            );

            // =====================================
            // 2. TẠO ITEM
            // =====================================

            AuctionResult itemResult =
                    sellerClient.sendCreateItem(
                            "ART",
                            "Item kiem thu " + suffix,
                            "San pham dung de kiem thu luu Bid",
                            1000,
                            100,
                            "",
                            "Test Artist",
                            "Wood"
                    );

            Item item = getData(
                    itemResult,
                    Item.class,
                    "Tạo Item"
            );

            System.out.println("ITEM_ID = " + item.getId());

            // =====================================
            // 3. TẠO AUCTION
            // =====================================

            LocalDateTime startTime =
                    LocalDateTime.now().plusSeconds(40);

            LocalDateTime endTime =
                    startTime.plusMinutes(10);

            AuctionResult auctionResult =
                    sellerClient.sendCreateAuction(
                            item.getId(),
                            100,
                            startTime,
                            endTime
                    );

            Auction auction = getData(
                    auctionResult,
                    Auction.class,
                    "Tạo Auction"
            );

            String auctionId = auction.getId();

            System.out.println("AUCTION_ID = " + auctionId);
            System.out.println("Start time = " + startTime);
            System.out.println("End time = " + endTime);

            // =====================================
            // 4. ĐĂNG KÝ VÀ ĐĂNG NHẬP BIDDER
            // =====================================

            bidderClient.connect();

            checkSuccess(
                    bidderClient.sendRegister(
                            bidderName,
                            bidderEmail,
                            "BidderPass1",
                            "0900000002",
                            "Ha Noi",
                            LocalDate.of(1995, 1, 1),
                            "BIDDER"
                    ),
                    "Đăng ký Bidder"
            );

            AuctionResult loginResult =
                    bidderClient.sendLogin(
                            bidderName,
                            "BidderPass1"
                    );

            Bidder bidder = getData(
                    loginResult,
                    Bidder.class,
                    "Đăng nhập Bidder"
            );

            String bidderId = bidder.getId();

            System.out.println("BIDDER_ID = " + bidderId);

            // Nạp tiền thử nghiệm.
            checkSuccess(
                    bidderClient.sendDeposit(10_000),
                    "Nạp tiền Bidder"
            );

            // =====================================
            // 5. CHỜ AUCTION BẮT ĐẦU
            // =====================================

            long waitingTime = Duration.between(
                    LocalDateTime.now(),
                    startTime.plusSeconds(1)
            ).toMillis();

            if (waitingTime > 0) {
                System.out.println(
                        "Đang chờ Auction bắt đầu..."
                );

                Thread.sleep(waitingTime);
            }

            // =====================================
            // 6. ĐẶT BID
            // =====================================

            AuctionResult bidResult =
                    bidderClient.placeBid(
                            auctionId,
                            1200
                    );

            checkSuccess(
                    bidResult,
                    "Đặt Bid"
            );

            if (!(bidResult.getData() instanceof Bid)) {
                throw new IllegalStateException(
                        "Server không trả về đối tượng Bid."
                );
            }

            Bid bid = (Bid) bidResult.getData();

            System.out.println("BID_ID = " + bid.getId());
            System.out.println("BID_AMOUNT = " + bid.getAmount());
            System.out.println("BID_MESSAGE = " + bidResult.getMessage());

            // =====================================
            // 7. KIỂM TRA LỊCH SỬ BID TRÊN SERVER
            // =====================================

            AuctionResult historyResult =
                    bidderClient.getBidHistory(auctionId);

            checkSuccess(
                    historyResult,
                    "Lấy lịch sử Bid"
            );

            System.out.println(
                    "ĐÃ HOÀN THÀNH KIỂM THỬ ĐẶT BID."
            );

            System.out.println("================================");
            System.out.println("ITEM_ID = " + item.getId());
            System.out.println("AUCTION_ID = " + auctionId);
            System.out.println("BIDDER_ID = " + bidderId);
            System.out.println("BID_ID = " + bid.getId());
            System.out.println("================================");

        } catch (Exception e) {

            System.err.println("KIỂM THỬ THẤT BẠI:");
            e.printStackTrace();

        } finally {

            sellerClient.closeConnection();
            bidderClient.closeConnection();
        }
    }
}