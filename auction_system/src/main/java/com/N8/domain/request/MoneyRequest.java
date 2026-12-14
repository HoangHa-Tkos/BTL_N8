package com.N8.domain.request;

import java.io.Serializable;

public class MoneyRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long amount;

    public MoneyRequest(long amount) {
        this.amount = amount;
    }

    public long getAmount() {
        return amount;
    }
}