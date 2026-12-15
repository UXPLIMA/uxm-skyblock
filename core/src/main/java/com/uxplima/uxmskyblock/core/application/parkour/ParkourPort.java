package com.uxplima.uxmskyblock.core.application.parkour;

import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ParkourPort {

    record Best(PlayerUuid runner, long millis, int runs) {}

    Set<IslandId> findAll();

    boolean exists(IslandId course);

    void add(IslandId course);

    OptionalLong best(IslandId course, PlayerUuid runner);

    void finish(IslandId course, PlayerUuid runner, long millis);

    int clear(IslandId course, java.util.Optional<PlayerUuid> runner);

    List<Best> top(IslandId course, int limit);

    record Runs(IslandId course, String name, long runs) {}

    List<Runs> mostRun(int limit);
}
