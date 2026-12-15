package com.uxplima.uxmskyblock.core.domain.activity;

import java.util.Objects;
import java.util.UUID;

public record ActivityTotal(UUID player, ActivityEventType type, String currency, long minorUnits, int lines) {

    public ActivityTotal {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        if (minorUnits < 0) {
            throw new IllegalArgumentException("a total is written without its sign");
        }
        if (lines < 1) {
            throw new IllegalArgumentException("a total is made of at least one line");
        }
    }
}
