package com.uxplima.uxmskyblock.core.domain.shop;

import java.time.Instant;
import java.util.Objects;

public record ShopItemPrice(
        String itemKey, long currentPrice, long supply, long demand, PricingCurve curve, Instant lastUpdated) {

    public ShopItemPrice {
        Objects.requireNonNull(itemKey, "itemKey must not be null");
        Objects.requireNonNull(curve, "curve must not be null");
        Objects.requireNonNull(lastUpdated, "lastUpdated must not be null");
    }
}
