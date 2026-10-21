package com.N8.domain.contract;

import com.N8.domain.entity.item.Item;

// danh rieng cho Bidder
public interface Biddable {

    // dat coc
    void lockFunds(long amount);

    // tra lai tien dat coc
    long unlockFunds();

    // xac nhan thanh toan
    void confirmPayment();

    // them item cho Bidder (goi khi da xac nhan thanh toan)
    void addBidderItem(Item item);
}
