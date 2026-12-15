package com.uxplima.uxmskyblock.core.application.gamemode;

import java.util.Objects;

public record CreationReach(String world, int radius) {

    public CreationReach {
        Objects.requireNonNull(world, "world must not be null");
        if (radius < 0) {
            throw new IllegalArgumentException("radius must not be negative: " + radius);
        }
    }
}
