package com.uxplima.uxmskyblock.core.application.recycle;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.uxplima.uxmskyblock.core.domain.event.EventId;
import com.uxplima.uxmskyblock.core.domain.event.JsonText;
import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.recycle.IslandRecycleOperation;
import com.uxplima.uxmskyblock.core.domain.recycle.IslandRecycleState;
import com.uxplima.uxmskyblock.core.domain.world.WorldGridAllocation;

final class RecycleRuns {

    private final IslandRecycleService host;

    RecycleRuns(IslandRecycleService host) {
        this.host = host;
    }

    CompletableFuture<IslandRecycleService.RecycleResult> runReset(
            Island island, IslandId islandId, boolean byItsOwner) {
        Optional<IslandLocation> optLocation = host.islandStoragePort.findLocationByIslandId(islandId);
        if (optLocation.isEmpty()) {
            return CompletableFuture.completedFuture(new IslandRecycleService.RecycleResult.Failure(
                    "Island location record missing for islandId=" + islandId));
        }
        IslandLocation location = optLocation.get();

        long slotIndex = 0L;
        String worldName = location.worldName();
        int gridX = location.bounds().centerX();
        int gridZ = location.bounds().centerZ();

        Optional<WorldGridAllocation> optAlloc = host.worldGridAllocationPort.findByIslandId(islandId);
        if (optAlloc.isPresent()) {
            WorldGridAllocation alloc = optAlloc.get();
            slotIndex = alloc.sequenceIndex();
            worldName = alloc.worldName();
            gridX = alloc.centerX();
            gridZ = alloc.centerZ();
        }

        final long finalSlotIndex = slotIndex;
        final String finalWorldName = worldName;
        final int finalGridX = gridX;
        final int finalGridZ = gridZ;

        String operationId = UUID.randomUUID().toString();
        Instant now = host.clock.instant();

        if (host.recycleOperationPort != null) {
            host.recycleOperationPort.recordOperation(new IslandRecycleOperation(
                    operationId,
                    islandId,
                    island.ownerPlayerUuid(),
                    finalSlotIndex,
                    IslandRecycleState.REQUESTED,
                    null,
                    null,
                    now,
                    now));
        }

        String backupPath = null;
        if (host.backupPort != null) {
            try {
                backupPath = host.backupPort.createPreDeletionBackup(island, location);
                if (host.recycleOperationPort != null) {
                    host.recycleOperationPort.updateState(
                            operationId, IslandRecycleState.BACKUP_COMPLETE, backupPath, null, host.clock.instant());
                }
            } catch (Exception e) {
                if (host.recycleOperationPort != null) {
                    host.recycleOperationPort.updateState(
                            operationId, IslandRecycleState.FAILED, null, e.getMessage(), host.clock.instant());
                }
                return CompletableFuture.completedFuture(new IslandRecycleService.RecycleResult.Failure(
                        "Failed to create pre-deletion backup: " + e.getMessage()));
            }
        }

        if (host.recycleOperationPort != null) {
            host.recycleOperationPort.updateState(
                    operationId, IslandRecycleState.VOIDING, null, null, host.clock.instant());
        }

        IslandWipeAreas areas = host.wipeAreas;
        CompletableFuture<Void> voidFuture = (host.voidingPort != null)
                ? CompletableFuture.allOf(areas.of(islandId, finalWorldName, island.bounds()).stream()
                        .map(area -> host.voidingPort.voidIslandChunks(islandId, area.world(), area.bounds()))
                        .toArray(CompletableFuture[]::new))
                : CompletableFuture.completedFuture(null);

        return voidFuture.handle((v, ex) -> {
            if (ex != null) {
                if (host.recycleOperationPort != null) {
                    host.recycleOperationPort.updateState(
                            operationId, IslandRecycleState.FAILED, null, ex.getMessage(), host.clock.instant());
                }
                return new IslandRecycleService.RecycleResult.Failure(
                        "Asynchronous chunk voiding failed: " + ex.getMessage());
            }

            if (host.recycleOperationPort != null) {
                host.recycleOperationPort.updateState(
                        operationId, IslandRecycleState.VOID_COMPLETE, null, null, host.clock.instant());
            }
            areas.cleared(islandId);

            try {
                host.beforeDelete.run(island, byItsOwner);
            } catch (RuntimeException failed) {
                java.util.logging.Logger.getLogger(IslandRecycleService.class.getName())
                        .warning(() -> "The step before deleting island " + islandId.value() + " failed: "
                                + failed.getMessage());
            }

            if (host.recycleOperationPort != null) {
                host.recycleOperationPort.updateState(
                        operationId, IslandRecycleState.CANONICAL_DELETE, null, null, host.clock.instant());
            }

            String payload = String.format(
                    "{\"islandId\":\"%s\",\"ownerProfileId\":\"%s\",\"slotIndex\":%d,\"worldName\":\"%s\",\"gridX\":%d,\"gridZ\":%d}",
                    islandId.value(),
                    island.ownerProfileId().value(),
                    finalSlotIndex,
                    JsonText.escaped(finalWorldName),
                    finalGridX,
                    finalGridZ);

            StagedOutboxEvent outboxEvent = (host.outboxPort != null)
                    ? new StagedOutboxEvent(
                            EventId.random(),
                            "ISLAND_RECYCLED",
                            islandId.value().toString(),
                            payload)
                    : null;

            try {
                host.islandStoragePort.deleteIsland(islandId, outboxEvent);
            } catch (Exception e) {
                if (host.recycleOperationPort != null) {
                    host.recycleOperationPort.updateState(
                            operationId,
                            IslandRecycleState.FAILED,
                            null,
                            "Canonical island deletion failed: " + e.getMessage(),
                            host.clock.instant());
                }
                return new IslandRecycleService.RecycleResult.Failure(
                        "Canonical island deletion failed: " + e.getMessage());
            }

            try {
                host.spiralSlotPoolPort.releaseSlot(finalSlotIndex, finalWorldName, finalGridX, finalGridZ);
            } catch (Exception e) {
                if (host.recycleOperationPort != null) {
                    host.recycleOperationPort.updateState(
                            operationId,
                            IslandRecycleState.FAILED,
                            null,
                            "Slot release failed: " + e.getMessage(),
                            host.clock.instant());
                }
                return new IslandRecycleService.RecycleResult.Failure("Slot release failed: " + e.getMessage());
            }

            if (host.recycleOperationPort != null) {
                host.recycleOperationPort.updateState(
                        operationId, IslandRecycleState.SLOT_RELEASED, null, null, host.clock.instant());
            }

            if (host.recycleOperationPort != null) {
                host.recycleOperationPort.updateState(
                        operationId, IslandRecycleState.COMPLETED, null, null, host.clock.instant());
            }

            host.forgetEverywhere(islandId);
            return new IslandRecycleService.RecycleResult.Success(
                    islandId, finalSlotIndex, finalWorldName, finalGridX, finalGridZ);
        });
    }

    public void recoverIncompleteOperations() {
        if (host.recycleOperationPort == null) {
            return;
        }

        List<IslandRecycleOperation> pendingDeletes =
                host.recycleOperationPort.findOperationsByState(IslandRecycleState.CANONICAL_DELETE);
        for (IslandRecycleOperation op : pendingDeletes) {
            try {
                host.releaseSlotOnRecovery(op.targetSlot());
                host.recycleOperationPort.updateState(
                        op.operationId(), IslandRecycleState.SLOT_RELEASED, null, null, host.clock.instant());
                host.recycleOperationPort.updateState(
                        op.operationId(), IslandRecycleState.COMPLETED, null, null, host.clock.instant());
            } catch (Exception e) {
                host.recycleOperationPort.updateState(
                        op.operationId(),
                        IslandRecycleState.FAILED,
                        null,
                        "Startup recovery slot release failed: " + e.getMessage(),
                        host.clock.instant());
            }
        }

        List<IslandRecycleOperation> pendingCompletions =
                host.recycleOperationPort.findOperationsByState(IslandRecycleState.SLOT_RELEASED);
        for (IslandRecycleOperation op : pendingCompletions) {
            host.recycleOperationPort.updateState(
                    op.operationId(), IslandRecycleState.COMPLETED, null, null, host.clock.instant());
        }
    }
}
