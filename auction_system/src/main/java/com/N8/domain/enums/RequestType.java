package com.N8.domain.enums;

public enum RequestType {
    LOGIN,
    REGISTER,
    LOGOUT,
    DISCONNECT,

    GET_ITEMS,
    GET_ITEM_DETAIL,
    GET_PENDING_PAYMENT_ITEMS,
    CREATE_ITEM,
    DELETE_ITEM,
    DEPOSIT,
    WITHDRAW,

    GET_AUCTIONS,
    GET_AUCTION_DETAIL,
    CREATE_AUCTION,

    JOIN_AUCTION,
    LEAVE_AUCTION,

    PLACE_BID,
    GET_BID_HISTORY,

    ACCEPT_AUCTION_RESULT, // thanh toán sản phẩm
    REJECT_AUCTION_RESULT,

    GET_USERS,
    GET_ONLINE_USERS,
    BAN_USER,

    SET_AUTO_BID,     // đăng kí với AuctionManager
    DISABLE_AUTO_BID,
    UPDATE_AUTO_BID_SETTING // Bật tắt tính năng của Bidder
}
