package com.N8.domain.entity.server.services;

import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.services.ItemService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ItemServiceTest {

    private FakeItemRepository repository;
    private ItemService itemService;
    private Seller seller;
    private Seller anotherSeller;
    private Item item;

    // Repository giả để kiểm tra Service mà không cần Database
    static class FakeItemRepository extends ItemRepository {

        boolean saveCalled = false;
        boolean deleteCalled = false;

        boolean deleteResult = true;
        boolean throwSQLException = false;

        String deletedId;

        FakeItemRepository() {
            super(null, null);
        }

        @Override
        public void save(Item item) throws SQLException {
            saveCalled = true;

            if (throwSQLException) {
                throw new SQLException("Database error");
            }
        }

        @Override
        public boolean delete(String itemId) throws SQLException {
            deleteCalled = true;
            deletedId = itemId;

            if (throwSQLException) {
                throw new SQLException("Database error");
            }

            return deleteResult;
        }
    }

    @BeforeEach
    void setUp() {
        repository = new FakeItemRepository();
        itemService = new ItemService(repository);

        seller = new Seller(
                "seller1",
                "seller1@gmail.com",
                "Password123",
                "0123456789",
                "Hanoi",
                LocalDate.of(1990, 1, 1)
        );

        anotherSeller = new Seller(
                "seller2",
                "seller2@gmail.com",
                "Password123",
                "0987654321",
                "Hanoi",
                LocalDate.of(1992, 2, 2)
        );

        item = new Art(
                seller,
                "Painting",
                "Test painting",
                1000,
                100,
                "Artist A",
                "Oil"
        );
    }

    // Constructor

    @Test
    void constructor_shouldThrowException_whenRepositoryIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ItemService(null)
        );
    }

    // createItem()

    @Test
    void createItem_shouldSaveItemAndAddToSeller() throws SQLException {
        itemService.createItem(seller, item);

        assertTrue(repository.saveCalled);

        assertTrue(
                seller.getItemSellerHave().containsKey(item.getId())
        );

        assertSame(
                item,
                seller.getItemSellerHave().get(item.getId())
        );
    }

    @Test
    void createItem_shouldThrowException_whenSellerIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemService.createItem(null, item)
        );

        assertFalse(repository.saveCalled);
    }

    @Test
    void createItem_shouldThrowException_whenItemIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemService.createItem(seller, null)
        );

        assertFalse(repository.saveCalled);
    }

    @Test
    void createItem_shouldThrowException_whenItemBelongsToAnotherSeller() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemService.createItem(anotherSeller, item)
        );

        assertFalse(repository.saveCalled);
    }

    @Test
    void createItem_shouldNotAddItemToSeller_whenSaveFails() {
        repository.throwSQLException = true;

        assertThrows(
                SQLException.class,
                () -> itemService.createItem(seller, item)
        );

        assertTrue(repository.saveCalled);

        assertFalse(
                seller.getItemSellerHave().containsKey(item.getId())
        );
    }

    // deleteItem()

    @Test
    void deleteItem_shouldDeleteFromRepositoryAndSeller()
            throws SQLException {

        seller.addSellerItem(item);

        repository.deleteResult = true;

        boolean result = itemService.deleteItem(seller, item);

        assertTrue(result);
        assertTrue(repository.deleteCalled);

        assertEquals(item.getId(), repository.deletedId);

        assertFalse(
                seller.getItemSellerHave().containsKey(item.getId())
        );
    }

    @Test
    void deleteItem_shouldNotRemoveItemFromSeller_whenRepositoryReturnsFalse()
            throws SQLException {

        seller.addSellerItem(item);

        repository.deleteResult = false;

        boolean result = itemService.deleteItem(seller, item);

        assertFalse(result);

        assertTrue(
                seller.getItemSellerHave().containsKey(item.getId())
        );
    }

    @Test
    void deleteItem_shouldThrowException_whenSellerIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemService.deleteItem(null, item)
        );

        assertFalse(repository.deleteCalled);
    }

    @Test
    void deleteItem_shouldThrowException_whenItemIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemService.deleteItem(seller, null)
        );

        assertFalse(repository.deleteCalled);
    }

    @Test
    void deleteItem_shouldThrowException_whenItemBelongsToAnotherSeller() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemService.deleteItem(anotherSeller, item)
        );

        assertFalse(repository.deleteCalled);
    }

    @Test
    void deleteItem_shouldThrowSQLException_whenRepositoryFails() {
        seller.addSellerItem(item);

        repository.throwSQLException = true;

        assertThrows(
                SQLException.class,
                () -> itemService.deleteItem(seller, item)
        );

        // Item vẫn phải tồn tại trong danh sách Seller
        assertTrue(
                seller.getItemSellerHave().containsKey(item.getId())
        );
    }
}
