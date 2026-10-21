package com.N8.domain.contract;


public interface Payable {

    // rut tien ra khoi tai khoan
    void withdraw(long amount);

    // nap/them tien vao tai khoan
    void deposit(long amount);

    // lay tong so du tai khoan
    long getBalance();
}
