package com.N8.domain.contract;

import com.N8.domain.entity.item.Item;

public interface Biddable {
    // dat coc
    void lockFunds(long amount);

    // tra lai tien dat coc (tru dung so tien cua phien do)
    void unlockFunds(long amount);

    // xac nhan thanh toan (tru dung so tien cua phien do)
    void confirmPayment(long amount);

    // them item cho Bidder (goi khi da xac nhan thanh toan)
    void addBidderItem(Item item);
}
