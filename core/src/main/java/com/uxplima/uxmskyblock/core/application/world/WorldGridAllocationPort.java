package com.uxplima.uxmskyblock.core.application.world;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.world.WorldGridAllocation;
import org.jspecify.annotations.Nullable;

public interface WorldGridAllocationPort {

    long reserveNextSequence(
            ServerNodeId nodeId, String worldName, int centerX, int centerZ, @Nullable IslandId islandId);

    WorldGridAllocation allocateNext(ServerNodeId nodeId, String worldName, @Nullable IslandId islandId);

    Optional<WorldGridAllocation> findBySequenceIndex(long sequenceIndex);

    Optional<WorldGridAllocation> findByIslandId(IslandId islandId);

    Optional<WorldGridAllocation> findByCoordinates(String worldName, int centerX, int centerZ);

    Optional<Long> findMaxSequenceIndex(String worldName);

    void bindIsland(long sequenceIndex, IslandId islandId);

    void release(WorldGridAllocation allocation);
}
