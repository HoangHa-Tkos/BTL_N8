package com.N8.domain.request;

import java.io.Serializable;

public class AutoBidSettingRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private boolean enabled;
    private long maxBidLimit;

    public AutoBidSettingRequest(boolean enabled, long maxBidLimit) {
        this.enabled = enabled;
        this.maxBidLimit = maxBidLimit;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long getMaxBidLimit() {
        return maxBidLimit;
    }
}