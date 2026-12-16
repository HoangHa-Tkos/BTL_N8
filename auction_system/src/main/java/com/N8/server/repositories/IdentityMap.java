
package com.N8.server.repositories;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;

import java.util.HashMap;
import java.util.Map;

/**
 * IdentityMap quản lý các đối tượng Entity đã được tải vào bộ nhớ.
 *
 * Mỗi đối tượng được định danh bằng ID.
 * Với cùng một ID, hệ thống cố gắng sử dụng lại cùng một đối tượng
 * thay vì tạo nhiều bản sao khác nhau.
 *
 * Lớp này hỗ trợ quản lý Bidder, Seller, Item và Auction.
 */
public class IdentityMap {

    // Lưu các Bidder theo ID.
    private final Map<String, Bidder> bidders = new HashMap<>();

    // Lưu các Seller theo ID.
    private final Map<String, Seller> sellers = new HashMap<>();

    // Lưu các Item theo ID.
    private final Map<String, Item> items = new HashMap<>();

    // Lưu các Auction theo ID.
    private final Map<String, Auction> auctions = new HashMap<>();

    public synchronized Bidder getBidder(String id) {
        if (id == null) {
            return null;
        }

        return bidders.get(id);
    }


    //Lưu Bidder vào IdentityMap
    public synchronized Bidder cacheBidder(Bidder bidder) {

        if (bidder == null || bidder.getId() == null) {
            throw new IllegalArgumentException("Bidder hoặc ID của Bidder không hợp lệ.");
        }

        Bidder existingBidder = bidders.get(bidder.getId());

        if (existingBidder != null) {
            return existingBidder;
        }

        bidders.put(bidder.getId(), bidder);

        return bidder;
    }

    //Lấy Seller đã tồn tại trong bộ nhớ
    public synchronized Seller getSeller(String id) {
        if (id == null) {
            return null;
        }

        return sellers.get(id);
    }


    //Lưu Seller vào IdentityMap
    public synchronized Seller cacheSeller(Seller seller) {

        if (seller == null || seller.getId() == null) {
            throw new IllegalArgumentException("Seller hoặc ID của Seller không hợp lệ.");
        }

        Seller existingSeller = sellers.get(seller.getId());

        if (existingSeller != null) {
            return existingSeller;
        }

        sellers.put(seller.getId(), seller);

        return seller;
    }


    //Lấy Item đã tồn tại trong bộ nhớ
    public synchronized Item getItem(String id) {
        if (id == null) {
            return null;
        }

        return items.get(id);
    }


    //Lưu Item vào IdentityMap.
    public synchronized Item cacheItem(Item item) {

        if (item == null || item.getId() == null) {
            throw new IllegalArgumentException("Item hoặc ID của Item không hợp lệ.");
        }

        Item existingItem = items.get(item.getId());

        if (existingItem != null) {
            return existingItem;
        }

        items.put(item.getId(), item);

        return item;
    }

    // Xóa Item khỏi IdentityMap sau khi đã xóa thành công trong Database.
    public synchronized Item removeItem(String id) {

        if (id == null || id.isBlank()) {
            return null;
        }

        return items.remove(id);
    }


    //Lấy Auction đã tồn tại trong bộ nhớ.
    public synchronized Auction getAuction(String id) {
        if (id == null) {
            return null;
        }

        return auctions.get(id);
    }


    //Lưu Auction vào IdentityMap.
    public synchronized Auction cacheAuction(Auction auction) {

        if (auction == null || auction.getId() == null) {
            throw new IllegalArgumentException("Auction hoặc ID của Auction không hợp lệ.");
        }

        Auction existingAuction = auctions.get(auction.getId());

        if (existingAuction != null) {
            return existingAuction;
        }

        auctions.put(auction.getId(), auction);

        return auction;
    }
}
