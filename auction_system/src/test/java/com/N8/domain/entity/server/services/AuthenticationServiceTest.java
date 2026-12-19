package com.N8.domain.entity.server.services;

import com.N8.domain.result.AuctionResult;
import com.N8.server.services.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationServiceTest {
    private AuthenticationService service;

    @BeforeEach
    void setUp() {
        service = new AuthenticationService();
    }

    @Test
    void checkAccountExistsRejectsNullAndBlank() {
        assertFailure(service.checkAccountExists(null));
        assertFailure(service.checkAccountExists("   "));
    }

    @Test
    void registerRejectsMissingRequiredFields() {
        LocalDate birth = LocalDate.now().minusYears(25);

        assertFailure(service.register(
                null, "a@b.com", "Password1",
                "0123", "Hanoi", birth, "BIDDER"
        ));

        assertFailure(service.register(
                "username", " ", "Password1",
                "0123", "Hanoi", birth, "BIDDER"
        ));

        assertFailure(service.register(
                "username", "a@b.com", "",
                "0123", "Hanoi", birth, "BIDDER"
        ));

        assertFailure(service.register(
                "username", "a@b.com", "Password1",
                "0123", "Hanoi", null, "BIDDER"
        ));
    }

    @Test
    void registerRejectsLeadingOrTrailingWhitespace() {
        LocalDate birth = LocalDate.now().minusYears(25);

        assertFailure(service.register(
                " username", "a@b.com", "Password1",
                "0123", "Hanoi", birth, "BIDDER"
        ));

        assertFailure(service.register(
                "username", " a@b.com", "Password1",
                "0123", "Hanoi", birth, "BIDDER"
        ));

        assertFailure(service.register(
                "username ", "a@b.com", "Password1",
                "0123", "Hanoi", birth, "SELLER"
        ));
    }

    @Test
    void registerRejectsUnsupportedRole() {
        LocalDate birth = LocalDate.now().minusYears(25);

        assertFailure(service.register(
                "username", "a@b.com", "Password1",
                "0123", "Hanoi", birth, null
        ));

        assertFailure(service.register(
                "username", "a@b.com", "Password1",
                "0123", "Hanoi", birth, "ADMIN"
        ));
    }

    @Test
    void loginRejectsMissingCredentials() {
        assertFailure(service.login(null, "Password1"));
        assertFailure(service.login("   ", "Password1"));
        assertFailure(service.login("username", null));
        assertFailure(service.login("username", ""));
    }

    @Test
    void getUserByIdReturnsNullForMissingId() {
        assertNull(service.getUserById(null));
        assertNull(service.getUserById(""));
        assertNull(service.getUserById("   "));
    }

    @Test
    void logoutRejectsNullOrBlankId() {
        assertFalse(service.logout(null));
        assertFalse(service.logout(""));
        assertFalse(service.logout("   "));
    }

    private void assertFailure(AuctionResult result) {
        assertNotNull(result);
        assertFalse(result.isSuccess());
        assertNull(result.getData());
    }
}