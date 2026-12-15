package com.uxplima.uxmskyblock.core.domain.activity;

import java.util.Objects;

public record ActivityAmount(String currency, long minorUnits) {

    public static final String PRIMARY = "primary";

    public ActivityAmount {
        Objects.requireNonNull(currency, "currency must not be null");
        if (currency.isBlank()) {
            throw new IllegalArgumentException("currency must not be blank");
        }
        if (minorUnits == 0) {
            throw new IllegalArgumentException("an amount that moved nothing is not an amount");
        }
    }
}
