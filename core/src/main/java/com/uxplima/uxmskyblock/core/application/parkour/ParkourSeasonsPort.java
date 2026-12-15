package com.uxplima.uxmskyblock.core.application.parkour;

import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ParkourSeasonsPort {

    void finish(IslandId course, int season, PlayerUuid runner, long millis);

    List<ParkourPort.Best> top(IslandId course, int season, int limit);

    int clear(IslandId course, Optional<PlayerUuid> runner);
}
