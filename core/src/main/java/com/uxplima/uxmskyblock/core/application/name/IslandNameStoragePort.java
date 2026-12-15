package com.uxplima.uxmskyblock.core.application.name;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.name.IslandName;
import org.jspecify.annotations.Nullable;

public interface IslandNameStoragePort {

    void updateCustomName(IslandId islandId, @Nullable IslandName name);

    default void updateCustomName(
            IslandId islandId, @Nullable IslandName name, @Nullable StagedOutboxEvent outboxEvent) {
        updateCustomName(islandId, name);
    }

    boolean claimCustomName(IslandId islandId, IslandName name, @Nullable StagedOutboxEvent outboxEvent);

    Optional<IslandName> findCustomName(IslandId islandId);

    Optional<IslandId> findIslandIdByName(String name);
}
