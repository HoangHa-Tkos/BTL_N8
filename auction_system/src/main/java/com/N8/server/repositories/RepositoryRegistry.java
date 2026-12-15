
package com.N8.server.repositories;

/**
 * Quản lý các Repository dùng chung trong hệ thống.
 *
 * Các Repository vẫn là đối tượng thông thường,
 * nhưng được đăng ký tại đây để các phương thức static
 * có thể truy cập mà không cần tạo đối tượng Repository mới.
 */
final class RepositoryRegistry {
    // IdentityMap được chia sẻ giữa các Repository.
    private static IdentityMap sharedIdentityMap;

    // Các Repository dùng chung.
    private static BidderRepository bidderRepository;
    private static SellerRepository sellerRepository;

    // Không cho phép khởi tạo RepositoryRegistry.
    private RepositoryRegistry() {
    }

    // Đăng ký BidderRepository.
    static synchronized void registerBidderRepository(BidderRepository repository, IdentityMap identityMap) {
        if (repository == null || identityMap == null) {
            throw new IllegalArgumentException("BidderRepository và IdentityMap không được null");
        }

        // Không cho phép thay thế Repository đã đăng ký.
        if (bidderRepository != null && bidderRepository != repository) {
            throw new IllegalStateException("BidderRepository đã được đăng ký trước đó");
        }

        checkSharedIdentityMap(identityMap);

        bidderRepository = repository;
    }

    // Đăng ký SellerRepository.
    static synchronized void registerSellerRepository(SellerRepository repository, IdentityMap identityMap) {

        if (repository == null || identityMap == null) {
            throw new IllegalArgumentException("SellerRepository và IdentityMap không được null");
        }

        // Không cho phép thay thế Repository đã đăng ký.
        if (sellerRepository != null && sellerRepository != repository) {
            throw new IllegalStateException("SellerRepository đã được đăng ký trước đó");
        }

        checkSharedIdentityMap(identityMap);

        sellerRepository = repository;
    }
    // Kiểm tra tất cả Repository sử dụng cùng một IdentityMap.
    private static void checkSharedIdentityMap(IdentityMap identityMap) {
        if (sharedIdentityMap == null) {
            sharedIdentityMap = identityMap;
            return;
        }

        if (sharedIdentityMap != identityMap) {
            throw new IllegalStateException("Các Repository phải sử dụng cùng một IdentityMap");
        }
    }

    // Lấy BidderRepository đã đăng ký.
    static synchronized BidderRepository getBidderRepository() {

        if (bidderRepository == null) {
            throw new IllegalStateException("BidderRepository chưa được khởi tạo");
        }

        return bidderRepository;
    }

    // Lấy SellerRepository đã đăng ký.
    static synchronized SellerRepository getSellerRepository() {

        if (sellerRepository == null) {
            throw new IllegalStateException("SellerRepository chưa được khởi tạo");
        }

        return sellerRepository;
    }
}
