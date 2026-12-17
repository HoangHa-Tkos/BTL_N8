package com.N8.server.services;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.server.repositories.ItemRepository;

import java.sql.SQLException;

/**
 * Điều phối việc lưu/xóa Item trong Database
 * và cập nhật danh sách Item của Seller.
 */
public final class ItemService {

    private final ItemRepository itemRepository;

    public ItemService(ItemRepository itemRepository) {
        if (itemRepository == null) {
            throw new IllegalArgumentException(
                    "ItemRepository không được null."
            );
        }

        this.itemRepository = itemRepository;
    }

    /**
     * Lưu Item thành công rồi mới thêm vào danh sách Seller.
     */
    public void createItem(Seller seller, Item item) throws SQLException {
        validateOwnership(seller, item);

        itemRepository.save(item);
        seller.addSellerItem(item);
    }

    /**
     * Xóa Item trong Database thành công rồi mới xóa khỏi Seller.
     */
    public boolean deleteItem(Seller seller, Item item) throws SQLException {
        validateOwnership(seller, item);

        boolean deleted = itemRepository.delete(item.getId());

        if (deleted) {
            seller.removeItem(item);
        }

        return deleted;
    }

    /**
     * Kiểm tra Item thuộc Seller đang thực hiện thao tác.
     */
    private void validateOwnership(Seller seller, Item item) {
        if (seller == null || item == null || item.getSeller() == null
                || seller.getId() == null
                || item.getSeller().getId() == null
                || !seller.getId().equals(item.getSeller().getId())) {

            throw new IllegalArgumentException(
                    "Seller hoặc Item không hợp lệ."
            );
        }
    }
}