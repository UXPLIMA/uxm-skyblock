package com.uxplima.uxmskyblock.core.application.oneblock;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface OneBlockProgressPort {

    record OneBlockIsland(IslandId islandId, int x, int y, int z, long blocksBroken) {}

    void start(IslandId islandId, int x, int y, int z);

    java.util.List<OneBlockIsland> findAll();

    Optional<OneBlockIsland> find(IslandId islandId);

    void addBreaks(IslandId islandId, long breaks);

    void setBreaks(IslandId islandId, long count);
}
