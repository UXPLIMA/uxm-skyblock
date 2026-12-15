package com.uxplima.uxmskyblock.core.domain.brix;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public record ContestPayout(int contest, IslandId island, PlayerUuid player, int place) {

    public static final int ENTERED = 0;

    public ContestPayout {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(player, "player must not be null");
        if (contest < 1 || place < ENTERED) {
            throw new IllegalArgumentException("a payout is of a contest and a place");
        }
    }
}
