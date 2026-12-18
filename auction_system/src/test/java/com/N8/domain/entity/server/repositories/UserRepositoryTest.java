package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.UserRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.domain.entity.user.Admin;
import com.N8.domain.entity.user.Seller;
import com.N8.server.database.DatabaseInitializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;


import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UserRepositoryTest {

    @TempDir
    Path tempDir;

    private IdentityMap identityMap;
    private Seller seller;

    // Khởi tạo Database trước mỗi test.
    @BeforeEach
    void setUp() throws Exception {

        System.setProperty("auction.db.dir", tempDir.toString());
        DatabaseInitializer.initialize();
        
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();
        new SellerRepository(identityMap);

        seller = new Seller(
                "seller_test",
                "seller@test.com",
                "Password123",
                "0123456789",
                "Hanoi",
                LocalDate.of(1990, 1, 1)
        );

        SellerRepository.save(seller, "hashedPassword");
    }

    // Kiểm tra existsByEmail trả về true khi email tồn tại.
    @Test
    void existsByEmail_shouldReturnTrueWhenEmailExists() throws SQLException {
        assertTrue(UserRepository.existsByEmail("seller@test.com"));
    }

    // Kiểm tra existsByEmail trả về false khi email không tồn tại.
    @Test
    void existsByEmail_shouldReturnFalseWhenEmailDoesNotExist() throws SQLException {
        assertFalse(UserRepository.existsByEmail("unknown@test.com"));
    }

    // Kiểm tra existsByUsername trả về true khi username tồn tại.
    @Test
    void existsByUsername_shouldReturnTrueWhenUsernameExists() throws SQLException {
        assertTrue(UserRepository.existsByUsername("seller_test"));
    }

    // Kiểm tra existsByUsername trả về false khi username không tồn tại.
    @Test
    void existsByUsername_shouldReturnFalseWhenUsernameDoesNotExist() throws SQLException {
        assertFalse(UserRepository.existsByUsername("unknown_user"));
    }

    // Kiểm tra findIdByEmail trả về đúng ID.
    @Test
    void findIdByEmail_shouldReturnCorrectId() throws SQLException {
        assertEquals(
                seller.getId(),
                UserRepository.findIdByEmail("seller@test.com")
        );
    }

    // Kiểm tra findIdByEmail trả về null khi email không tồn tại.
    @Test
    void findIdByEmail_shouldReturnNullWhenEmailDoesNotExist() throws SQLException {
        assertNull(UserRepository.findIdByEmail("unknown@test.com"));
    }

    // Kiểm tra findpasswordByEmail trả về password hash chính xác.
    @Test
    void findPasswordByEmail_shouldReturnPasswordHash() throws SQLException {
        assertEquals(
                "hashedPassword",
                UserRepository.findpasswordByEmail("seller@test.com")
        );
    }

    // Kiểm tra findpasswordByEmail trả về null khi email không tồn tại.
    @Test
    void findPasswordByEmail_shouldReturnNullWhenEmailDoesNotExist() throws SQLException {
        assertNull(UserRepository.findpasswordByEmail("unknown@test.com"));
    }

    // Kiểm tra findRoleByEmail trả về đúng role.
    @Test
    void findRoleByEmail_shouldReturnSellerRole() throws SQLException {
        assertEquals(
                "SELLER",
                UserRepository.findRoleByEmail("seller@test.com")
        );
    }

    // Kiểm tra findRoleByEmail trả về null khi email không tồn tại.
    @Test
    void findRoleByEmail_shouldReturnNullWhenEmailDoesNotExist() throws SQLException {
        assertNull(UserRepository.findRoleByEmail("unknown@test.com"));
    }

    // Kiểm tra tìm thông tin đăng nhập bằng username.
    @Test
    void findLoginInfo_shouldFindByUsername() throws SQLException {
        UserRepository.LoginInfo result =
                UserRepository.findLoginInfoByUsernameOrEmail("seller_test");

        assertNotNull(result);
        assertEquals(seller.getId(), result.getId());
        assertEquals("seller_test", result.getUsername());
        assertEquals("seller@test.com", result.getEmail());
        assertEquals("hashedPassword", result.getPassword());
        assertEquals("SELLER", result.getRole());
        assertTrue(result.isActive());
    }

    // Kiểm tra tìm thông tin đăng nhập bằng email.
    @Test
    void findLoginInfo_shouldFindByEmail() throws SQLException {
        UserRepository.LoginInfo result =
                UserRepository.findLoginInfoByUsernameOrEmail("seller@test.com");

        assertNotNull(result);
        assertEquals(seller.getId(), result.getId());
    }

    // Kiểm tra tìm thông tin đăng nhập không phân biệt chữ hoa chữ thường.
    @Test
    void findLoginInfo_shouldIgnoreCase() throws SQLException {
        UserRepository.LoginInfo result =
                UserRepository.findLoginInfoByUsernameOrEmail("SELLER_TEST");

        assertNotNull(result);
        assertEquals(seller.getId(), result.getId());
    }

    // Kiểm tra tìm thông tin đăng nhập có khoảng trắng đầu cuối.
    @Test
    void findLoginInfo_shouldTrimInput() throws SQLException {
        UserRepository.LoginInfo result =
                UserRepository.findLoginInfoByUsernameOrEmail("  seller_test  ");

        assertNotNull(result);
        assertEquals(seller.getId(), result.getId());
    }

    // Kiểm tra findLoginInfo trả về null khi đầu vào null.
    @Test
    void findLoginInfo_shouldReturnNullWhenInputIsNull() throws SQLException {
        assertNull(
                UserRepository.findLoginInfoByUsernameOrEmail(null)
        );
    }

    // Kiểm tra findLoginInfo trả về null khi đầu vào rỗng.
    @Test
    void findLoginInfo_shouldReturnNullWhenInputIsBlank() throws SQLException {
        assertNull(
                UserRepository.findLoginInfoByUsernameOrEmail(" ")
        );
    }

    // Kiểm tra findLoginInfo trả về null khi tài khoản không tồn tại.
    @Test
    void findLoginInfo_shouldReturnNullWhenUserDoesNotExist() throws SQLException {
        assertNull(
                UserRepository.findLoginInfoByUsernameOrEmail("unknown")
        );
    }

    // Kiểm tra lưu Admin thành công.
    @Test
    void saveAdmin_shouldPersistAdminSuccessfully() throws SQLException {
        Admin admin = new Admin(
                "admin_test",
                "admin@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(1985, 1, 1)
        );

        UserRepository.saveAdmin(admin, "adminHash");

        assertEquals(
                "ADMIN",
                UserRepository.findRoleById(admin.getId())
        );

        assertEquals(
                admin.getId(),
                UserRepository.findIdByEmail("admin@test.com")
        );
    }

    // Kiểm tra saveAdmin từ chối Admin null.
    @Test
    void saveAdmin_shouldThrowExceptionWhenAdminIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> UserRepository.saveAdmin(null, "password")
        );
    }

    // Kiểm tra saveAdmin rollback khi password hash không hợp lệ.
    @Test
    void saveAdmin_shouldRollbackWhenPasswordIsInvalid() throws SQLException {
        Admin admin = new Admin(
                "admin_invalid",
                "admin_invalid@test.com",
                "Password123",
                "0111111112",
                "Hanoi",
                LocalDate.of(1985, 1, 1)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> UserRepository.saveAdmin(admin, " ")
        );

        assertNull(
                UserRepository.findIdByEmail("admin_invalid@test.com")
        );
    }

    // Kiểm tra findAdminById khôi phục đúng Admin.
    @Test
    void findAdminById_shouldReturnAdminWhenIdExists() throws SQLException {
        Admin admin = new Admin(
                "admin_test",
                "admin@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(1985, 1, 1)
        );

        UserRepository.saveAdmin(admin, "adminHash");

        Admin result = UserRepository.findAdminById(admin.getId());

        assertNotNull(result);
        assertEquals(admin.getId(), result.getId());
        assertEquals(admin.getUserName(), result.getUserName());
        assertEquals(admin.getEmail(), result.getEmail());
    }

    // Kiểm tra findAdminById không trả về Seller.
    @Test
    void findAdminById_shouldReturnNullForSeller() throws SQLException {
        assertNull(UserRepository.findAdminById(seller.getId()));
    }

    // Kiểm tra findAdminById trả về null khi ID null.
    @Test
    void findAdminById_shouldReturnNullWhenIdIsNull() throws SQLException {
        assertNull(UserRepository.findAdminById(null));
    }

    // Kiểm tra findAdminById trả về null khi ID rỗng.
    @Test
    void findAdminById_shouldReturnNullWhenIdIsBlank() throws SQLException {
        assertNull(UserRepository.findAdminById(" "));
    }

    // Kiểm tra findRoleById trả về đúng vai trò.
    @Test
    void findRoleById_shouldReturnCorrectRole() throws SQLException {
        assertEquals(
                "SELLER",
                UserRepository.findRoleById(seller.getId())
        );
    }

    // Kiểm tra findRoleById trả về null khi ID không tồn tại.
    @Test
    void findRoleById_shouldReturnNullWhenIdDoesNotExist() throws SQLException {
        assertNull(UserRepository.findRoleById("unknown"));
    }

    // Kiểm tra findRoleById trả về null khi ID null hoặc rỗng.
    @Test
    void findRoleById_shouldReturnNullForInvalidId() throws SQLException {
        assertNull(UserRepository.findRoleById(null));
        assertNull(UserRepository.findRoleById(" "));
    }

    // Kiểm tra findAllIds lấy ID của tất cả tài khoản.
    @Test
    void findAllIds_shouldReturnAllUserIds() throws SQLException {
        List<String> ids = UserRepository.findAllIds();

        assertEquals(1, ids.size());
        assertTrue(ids.contains(seller.getId()));
    }

    // Kiểm tra updateActive khóa tài khoản thành công.
    @Test
    void updateActive_shouldDeactivateUser() throws SQLException {
        assertTrue(
                UserRepository.updateActive(seller.getId(), false)
        );

        UserRepository.LoginInfo result =
                UserRepository.findLoginInfoByUsernameOrEmail("seller_test");

        assertNotNull(result);
        assertFalse(result.isActive());
    }

    // Kiểm tra updateActive mở khóa tài khoản thành công.
    @Test
    void updateActive_shouldActivateUser() throws SQLException {
        UserRepository.updateActive(seller.getId(), false);

        assertTrue(
                UserRepository.updateActive(seller.getId(), true)
        );

        UserRepository.LoginInfo result =
                UserRepository.findLoginInfoByUsernameOrEmail("seller_test");

        assertTrue(result.isActive());
    }

    // Kiểm tra updateActive trả về false khi ID không tồn tại.
    @Test
    void updateActive_shouldReturnFalseWhenUserDoesNotExist() throws SQLException {
        assertFalse(
                UserRepository.updateActive("unknown_id", false)
        );
    }

    // Kiểm tra findIdsByRole chỉ lấy tài khoản đúng vai trò.
    @Test
    void findIdsByRole_shouldReturnOnlyMatchingRole() throws SQLException {
        Admin admin = new Admin(
                "admin_test",
                "admin@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(1985, 1, 1)
        );

        UserRepository.saveAdmin(admin, "adminHash");

        List<String> sellerIds =
                UserRepository.findIdsByRole("SELLER");

        List<String> adminIds =
                UserRepository.findIdsByRole("ADMIN");

        assertEquals(List.of(seller.getId()), sellerIds);
        assertEquals(List.of(admin.getId()), adminIds);
    }

    // Kiểm tra findIdsByRole trả về danh sách rỗng khi role không tồn tại.
    @Test
    void findIdsByRole_shouldReturnEmptyListForUnknownRole() throws SQLException {
        assertTrue(
                UserRepository.findIdsByRole("UNKNOWN").isEmpty()
        );
    }
}
