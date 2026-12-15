package com.uxplima.uxmskyblock.bukkit.limit;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;

import com.uxplima.uxmskyblock.core.application.limit.IslandLimitService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.limit.LimitType;

public final class IslandLimitReconciler {

    private final SchedulerPort schedulerPort;
    private final IslandLimitService limitService;

    private final java.util.Set<IslandId> counting = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public IslandLimitReconciler(SchedulerPort schedulerPort, IslandLimitService limitService) {
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.limitService = Objects.requireNonNull(limitService, "limitService must not be null");
    }

    public void countOnceIfNeeded(Island island, String worldName) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");
        if (limitService.isCounted(island.id()) || !counting.add(island.id())) {
            return;
        }
        var unused = reconcileIsland(island, worldName).whenComplete((counts, failure) -> counting.remove(island.id()));
    }

    public CompletableFuture<Map<LimitType, Integer>> reconcileIsland(Island island, String worldName) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");

        IslandId islandId = island.id();
        IslandBounds bounds = island.bounds();

        int minChunkX = bounds.minX() >> 4;
        int maxChunkX = bounds.maxX() >> 4;
        int minChunkZ = bounds.minZ() >> 4;
        int maxChunkZ = bounds.maxZ() >> 4;

        int totalChunks = (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
        if (totalChunks <= 0) {
            return CompletableFuture.completedFuture(Map.of());
        }

        ConcurrentHashMap<LimitType, AtomicInteger> aggregated = new ConcurrentHashMap<>();
        AtomicInteger remaining = new AtomicInteger(totalChunks);
        CompletableFuture<Map<LimitType, Integer>> future = new CompletableFuture<>();

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                final int chunkX = cx;
                final int chunkZ = cz;

                schedulerPort.onRegion(worldName, chunkX, chunkZ, () -> {
                    try {
                        World world = Bukkit.getWorld(worldName);
                        if (world != null) {
                            Chunk chunk = world.getChunkAt(chunkX, chunkZ);

                            try {
                                for (BlockState state : chunk.getTileEntities()) {
                                    if (state != null && bounds.contains(state.getX(), state.getZ())) {
                                        LimitType lt = IslandLimitListener.resolveBlockLimitType(state.getType());
                                        if (lt != null) {
                                            aggregated
                                                    .computeIfAbsent(lt, k -> new AtomicInteger(0))
                                                    .incrementAndGet();
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {
                                // ignored
                            }

                            try {
                                for (Entity entity : chunk.getEntities()) {
                                    if (entity != null
                                            && bounds.contains(
                                                    entity.getLocation().getBlockX(),
                                                    entity.getLocation().getBlockZ())) {
                                        LimitType elt = IslandLimitListener.resolveEntityLimitType(entity);
                                        if (elt != null) {
                                            aggregated
                                                    .computeIfAbsent(elt, k -> new AtomicInteger(0))
                                                    .incrementAndGet();
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {
                                // ignored
                            }
                        }
                    } catch (Throwable ignored) {
                        // ignored
                    } finally {
                        if (remaining.decrementAndGet() == 0) {
                            Map<LimitType, Integer> result = new EnumMap<>(LimitType.class);
                            for (LimitType type : LimitType.values()) {
                                AtomicInteger counter = aggregated.get(type);
                                int count = counter != null ? counter.get() : 0;
                                limitService.setCount(islandId, type, count);
                                result.put(type, count);
                            }
                            limitService.markCounted(islandId);
                            future.complete(Map.copyOf(result));
                        }
                    }
                });
            }
        }

        return future;
    }

    public IslandLimitService limitService() {
        return limitService;
    }
}
