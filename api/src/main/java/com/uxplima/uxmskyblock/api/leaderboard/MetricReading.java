package com.uxplima.uxmskyblock.api.leaderboard;

import java.util.Objects;

public record MetricReading(String rootId, String displayName, long value) {

    public MetricReading {
        Objects.requireNonNull(rootId, "rootId must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
    }
}
