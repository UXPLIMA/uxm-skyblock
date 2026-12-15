package com.uxplima.uxmskyblock.core.application.parkour;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ParkourGhostsPort {

    record Ghost(PlayerUuid runner, long millis, GhostPath path) {

        public Ghost {
            Objects.requireNonNull(runner, "runner must not be null");
            Objects.requireNonNull(path, "path must not be null");
        }
    }

    void keep(IslandId course, PlayerUuid runner, long millis, GhostPath path);

    Optional<Ghost> of(IslandId course, PlayerUuid runner);

    Optional<Ghost> fastest(IslandId course);
}
