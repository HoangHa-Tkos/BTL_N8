package com.N8.domain.request;

import java.io.Serializable;
import java.time.LocalDate;

public class RegisterRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String userName;
    private final String email;
    private final String password;
    private final String phoneNumber;
    private final String address;
    private final LocalDate birthDate;

    private final String role;

    public RegisterRequest(String userName,String email, String password, String phoneNumber,
                           String address, LocalDate birthDate, String role){
        this.userName = userName;
        this.email = email;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.birthDate = birthDate;

        this.role = role;
    }

    public String getUserName(){
        return this.userName;
    }
    public String getPassword(){
        return this.password;
    }
    public String getEmail() {
        return email;
    }
    public String getPhoneNumber() {
        return phoneNumber;
    }
    public String getAddress() {
        return address;
    }
    public LocalDate getBirthDate() {
        return birthDate;
    }

    public String getRole() {
        return role;
    }
}
