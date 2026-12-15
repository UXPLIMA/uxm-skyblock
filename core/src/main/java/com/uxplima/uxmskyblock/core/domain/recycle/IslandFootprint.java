package com.uxplima.uxmskyblock.core.domain.recycle;

import java.util.Objects;

public record IslandFootprint(String world, int centerX, int centerZ, int radius) {

    public IslandFootprint {
        Objects.requireNonNull(world, "world must not be null");
        if (radius < 0) {
            throw new IllegalArgumentException("radius must not be negative: " + radius);
        }
    }

    public IslandFootprint atLeast(int other) {
        return radius >= other ? this : new IslandFootprint(world, centerX, centerZ, other);
    }
}
