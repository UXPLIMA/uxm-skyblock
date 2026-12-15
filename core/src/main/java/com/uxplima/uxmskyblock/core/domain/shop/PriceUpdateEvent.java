package com.uxplima.uxmskyblock.core.domain.shop;

import java.time.Instant;
import java.util.Objects;

public record PriceUpdateEvent(String itemKey, long oldPrice, long newPrice, Instant timestamp) {

    public PriceUpdateEvent {
        Objects.requireNonNull(itemKey, "itemKey must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
    }

    public long priceDelta() {
        return newPrice - oldPrice;
    }
}
