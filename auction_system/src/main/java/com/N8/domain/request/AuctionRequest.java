package com.N8.domain.request;

import com.N8.domain.enums.RequestType;

import java.io.Serializable;

public class AuctionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private RequestType type;
    private Object data;

    public AuctionRequest(RequestType type, Object data) {
        this.type = type;
        this.data = data;
    }

    public RequestType getType() {
        return type;
    }

    public Object getData() {
        return data;
    }
}
