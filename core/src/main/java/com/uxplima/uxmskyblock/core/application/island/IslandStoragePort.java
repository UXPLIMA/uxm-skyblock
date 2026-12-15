package com.uxplima.uxmskyblock.core.application.island;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import org.jspecify.annotations.Nullable;

public interface IslandStoragePort {

    void saveIsland(Island island, IslandLocation location);

    default void saveIsland(Island island, IslandLocation location, @Nullable StagedOutboxEvent outboxEvent) {
        saveIsland(island, location);
    }

    Optional<Island> findIslandById(IslandId id);

    Optional<IslandLocation> findLocationByIslandId(IslandId id);

    Optional<IslandId> findIslandIdByProfileId(ProfileId profileId);

    void deleteIsland(IslandId id);

    default void deleteIsland(IslandId id, @Nullable StagedOutboxEvent outboxEvent) {
        deleteIsland(id);
    }

    default Optional<Island> findIslandByLocation(String worldName, int x, int z) {
        return Optional.empty();
    }

    default java.util.List<Island> findAllByWorld(String worldName) {
        return java.util.Collections.emptyList();
    }
}
