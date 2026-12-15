package com.uxplima.uxmskyblock.core.application.freeze;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.freeze.IslandFreezeRecord;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.AdministrativeState;
import com.uxplima.uxmskyblock.core.domain.island.EconomicState;
import com.uxplima.uxmskyblock.core.domain.island.IslandLifecycle;
import org.jspecify.annotations.Nullable;

public interface IslandAdminFreezePort {

    void updateAdministrativeState(IslandId islandId, AdministrativeState state, @Nullable String freezeReason);

    default void updateAdministrativeState(
            IslandId islandId,
            AdministrativeState state,
            @Nullable String freezeReason,
            @Nullable StagedOutboxEvent outboxEvent) {
        updateAdministrativeState(islandId, state, freezeReason);
    }

    void updateEconomicState(IslandId islandId, EconomicState state);

    default void updateEconomicState(IslandId islandId, EconomicState state, @Nullable StagedOutboxEvent outboxEvent) {
        updateEconomicState(islandId, state);
    }

    void updateLifecycle(IslandId islandId, IslandLifecycle lifecycle);

    Optional<IslandFreezeRecord> findFreezeRecord(IslandId islandId);
}
