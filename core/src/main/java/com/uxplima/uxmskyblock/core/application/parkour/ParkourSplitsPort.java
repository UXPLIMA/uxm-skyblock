package com.uxplima.uxmskyblock.core.application.parkour;

import java.util.Map;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ParkourSplitsPort {

    record Checkpoint(int x, int y, int z) {}

    Map<Checkpoint, Long> best(IslandId course, PlayerUuid runner);

    void keep(IslandId course, PlayerUuid runner, Map<Checkpoint, Long> splits);
}
