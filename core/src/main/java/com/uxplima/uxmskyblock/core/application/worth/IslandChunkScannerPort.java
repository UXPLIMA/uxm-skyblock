package com.uxplima.uxmskyblock.core.application.worth;

import java.util.Map;
import java.util.function.BiConsumer;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public interface IslandChunkScannerPort {

    void scanIsland(
            IslandId islandId,
            String worldName,
            IslandBounds bounds,
            BiConsumer<Map<String, Integer>, Map<String, Integer>> callback);
}
