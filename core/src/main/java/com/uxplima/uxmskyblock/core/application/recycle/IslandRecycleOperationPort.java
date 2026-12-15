package com.uxplima.uxmskyblock.core.application.recycle;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.recycle.IslandRecycleOperation;
import com.uxplima.uxmskyblock.core.domain.recycle.IslandRecycleState;
import org.jspecify.annotations.Nullable;

public interface IslandRecycleOperationPort {

    void recordOperation(IslandRecycleOperation operation);

    void updateState(
            String operationId,
            IslandRecycleState newState,
            @Nullable String backupPath,
            @Nullable String errorMessage,
            Instant updatedAt);

    Optional<IslandRecycleOperation> findOperationById(String operationId);

    List<IslandRecycleOperation> findOperationsByIslandId(IslandId islandId);

    List<IslandRecycleOperation> findOperationsByState(IslandRecycleState state);
}
