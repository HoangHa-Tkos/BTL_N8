package com.N8.domain.contract;

public interface PayableWithAvailableBalance extends Payable{
    // lay so du kha dung
    long getAvailableBalance();
}
