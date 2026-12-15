package com.N8.domain.result;

import com.N8.domain.entity.user.Admin;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.User;

import java.io.Serializable;

// dùng trong GET_USERS
public class UserInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String userName;
    private final String email;
    private final String role;
    private final boolean active;

    public UserInfo(User user) {
        this.id = user.getId();
        this.userName = user.getUserName();
        this.email = user.getEmail();
        this.active = user.getIsActive();

        if (user instanceof Admin) {
            this.role = "ADMIN";
        } else if (user instanceof Seller) {
            this.role = "SELLER";
        } else if (user instanceof Bidder) {
            this.role = "BIDDER";
        } else {
            this.role = "UNKNOWN";
        }
    }

    public String getId() {
        return id;
    }

    public String getUserName() {
        return userName;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }
}