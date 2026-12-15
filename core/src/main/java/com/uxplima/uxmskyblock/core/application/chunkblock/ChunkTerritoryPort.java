package com.uxplima.uxmskyblock.core.application.chunkblock;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTerritory;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface ChunkTerritoryPort {

    Map<IslandId, ChunkTerritory> findAll();

    Optional<ChunkTerritory> find(IslandId islandId);

    void start(IslandId islandId, ChunkPos origin);

    boolean open(IslandId islandId, ChunkPos chunk, int order);

    default boolean open(IslandId islandId, ChunkPos chunk, int order, boolean bought) {
        return open(islandId, chunk, order);
    }

    void close(IslandId islandId, List<ChunkPos> chunks);
}
