package com.uxplima.uxmskyblock.core.application.chunkblock;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public record ChunkIslandCharge(
        IslandId islandId,
        ChunkPos chunk,
        String lineKey,
        UUID actorUuid,
        String currencyColumn,
        int scale,
        long amount,
        String reason,
        String currentNode,
        long expectedEpoch,
        long expectedVersion,
        UUID operationId,
        String idempotencyKey) {

    public ChunkIslandCharge {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(chunk, "chunk must not be null");
        Objects.requireNonNull(lineKey, "lineKey must not be null");
        Objects.requireNonNull(actorUuid, "actorUuid must not be null");
        Objects.requireNonNull(currencyColumn, "currencyColumn must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(currentNode, "currentNode must not be null");
        Objects.requireNonNull(operationId, "operationId must not be null");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        if (amount < 1) {
            throw new IllegalArgumentException("a charge is at least one: " + amount);
        }
    }
}
