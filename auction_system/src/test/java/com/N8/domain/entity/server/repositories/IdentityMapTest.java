package com.N8.domain.entity.server.repositories;

import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.server.repositories.IdentityMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class IdentityMapTest {
    private IdentityMap identityMap;
    @BeforeEach
    void setUp() {
        identityMap = new IdentityMap();
    }
    // Kiểm tra IdentityMap ban đầu chưa chứa Bidder
    @Test
    void getBidder_notFound_returnsNull() {
        assertNull(identityMap.getBidder("B1"));
    }
    // Kiểm tra lưu và lấy Bidder thành công
    @Test
    void cacheBidder_validBidder_returnsSameObject() {
        Bidder bidder = new Bidder(
                "bidder01", "b1@mail.com", "Password123",
                "0912345678", "Hanoi", LocalDate.of(2000, 1, 1)
        );
        Bidder result = identityMap.cacheBidder(bidder);

        assertSame(bidder, result);
        assertSame(bidder, identityMap.getBidder(bidder.getId()));
    }

    // Kiểm tra không tạo bản sao khi lưu Bidder có ID trùng nhau
    @Test
    void cacheBidder_duplicateId_returnsExistingObject() {
        Bidder first = new Bidder(
                "bidder01", "b1@mail.com", "Password123",
                "0912345678", "Hanoi", LocalDate.of(2000, 1, 1)
        );
        Bidder second = new Bidder(
                "bidder02", "b2@mail.com", "Password123",
                "0912345679", "Hanoi", LocalDate.of(2000, 1, 1)
        );
        Bidder cached = identityMap.cacheBidder(first);
        Bidder result = identityMap.cacheBidder(
                createBidderWithId(first.getId())
        );
        assertSame(cached, result);
        assertSame(first, identityMap.getBidder(first.getId()));
    }

    private Bidder createBidderWithId(String id) {
        return new Bidder(
                id, java.time.LocalDateTime.now(),
                "bidder", "test@mail.com", "Password123",
                "0912345678", "Hanoi",
                LocalDate.of(2000, 1, 1), true,
                1000, 0, 0, false
        );
    }

    // Kiểm tra không cho phép lưu Bidder null
    @Test
    void cacheBidder_nullBidder_throwsException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> identityMap.cacheBidder(null)
        );
    }

    // Kiểm tra không cho phép lấy Bidder bằng ID null
    @Test
    void getBidder_nullId_returnsNull() {
        assertNull(identityMap.getBidder(null));
    }

    // Kiểm tra lưu và lấy Seller thành công
    @Test
    void cacheSeller_validSeller_returnsSameObject() {
        Seller seller = new Seller(
                "seller01", "s1@mail.com", "Password123",
                "0912345678", "Hanoi", LocalDate.of(2000, 1, 1)
        );
        Seller result = identityMap.cacheSeller(seller);

        assertSame(seller, result);
        assertSame(seller, identityMap.getSeller(seller.getId()));
    }

    // Kiểm tra Seller trùng ID không tạo đối tượng mới trong IdentityMap
    @Test
    void cacheSeller_duplicateId_returnsExistingObject() {
        Seller first = new Seller(
                "seller01", "s1@mail.com", "Password123",
                "0912345678", "Hanoi", LocalDate.of(2000, 1, 1)
        );

        Seller second = new Seller(
                first.getId(), java.time.LocalDateTime.now(),
                "seller02", "s2@mail.com", "Password123",
                "0912345679", "Hanoi",
                LocalDate.of(2000, 1, 1), true, 1000
        );

        identityMap.cacheSeller(first);
        assertSame(first, identityMap.cacheSeller(second));
    }

    // Kiểm tra không cho phép lưu Seller null
    @Test
    void cacheSeller_nullSeller_throwsException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> identityMap.cacheSeller(null)
        );
    }

    // Kiểm tra lưu và lấy Item thành công
    @Test
    void cacheItem_validItem_returnsSameObject() {
        Seller seller = new Seller(
                "seller01", "s1@mail.com", "Password123",
                "0912345678", "Hanoi", LocalDate.of(2000, 1, 1)
        );

        com.N8.domain.entity.item.Item item =
                new com.N8.domain.factory.ArtFactory().createItem(
                        seller, "Painting", "Description",
                        1000, 100, "Artist", "Oil"
                );

        assertSame(item, identityMap.cacheItem(item));
        assertSame(item, identityMap.getItem(item.getId()));
    }

    // Kiểm tra không cho phép lưu Item null
    @Test
    void cacheItem_nullItem_throwsException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> identityMap.cacheItem(null)
        );
    }

    // Kiểm tra xóa Item thành công và trả về đối tượng đã xóa
    @Test
    void removeItem_existingItem_returnsRemovedItem() {
        Seller seller = new Seller(
                "seller01", "s1@mail.com", "Password123",
                "0912345678", "Hanoi", LocalDate.of(2000, 1, 1)
        );

        var item = new com.N8.domain.factory.ArtFactory().createItem(
                seller, "Painting", "Description",
                1000, 100, "Artist", "Oil"
        );

        identityMap.cacheItem(item);

        assertSame(item, identityMap.removeItem(item.getId()));
        assertNull(identityMap.getItem(item.getId()));
    }

    // Kiểm tra xóa Item không tồn tại trả về null
    @Test
    void removeItem_notFound_returnsNull() {
        assertNull(identityMap.removeItem("NOT_FOUND"));
    }

    // Kiểm tra ID null hoặc rỗng khi xóa Item
    @Test
    void removeItem_invalidId_returnsNull() {
        assertNull(identityMap.removeItem(null));
        assertNull(identityMap.removeItem(""));
        assertNull(identityMap.removeItem("   "));
    }

    // Kiểm tra lưu và lấy Auction thành công sẽ được kiểm thử bổ sung
    // trong AuctionRepositoryTest vì Auction cần Seller và Item hợp lệ.
}
