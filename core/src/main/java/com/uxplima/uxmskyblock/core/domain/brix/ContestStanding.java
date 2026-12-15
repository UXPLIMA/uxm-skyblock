package com.uxplima.uxmskyblock.core.domain.brix;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public record ContestStanding(IslandId island, int stars, int votes) {

    public ContestStanding {
        Objects.requireNonNull(island, "island must not be null");
        if (stars < 0 || votes < 0) {
            throw new IllegalArgumentException("stars and votes are not negative");
        }
    }

    public double average() {
        return votes == 0 ? 0 : (double) stars / votes;
    }
}
