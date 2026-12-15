package com.uxplima.uxmskyblock.core.application.event;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class ClusterIslandCacheInvalidation implements OutboxEventConsumer {

    public static final Set<String> STALE_MAKING_EVENTS = Set.of(
            "ISLAND_CREATED",
            "ISLAND_RECYCLED",
            "ISLAND_ARCHIVED",
            "ISLAND_FROZEN",
            "ISLAND_UNFROZEN",
            "ISLAND_RENAMED",
            "ISLAND_NAME_RESET",
            "ISLAND_LEADER_SUCCESSION",
            "ISLAND_ECONOMIC_STATE_CHANGED");

    private final Consumer<IslandId> forget;

    public ClusterIslandCacheInvalidation(Consumer<IslandId> forget) {
        this.forget = Objects.requireNonNull(forget, "forget must not be null");
    }

    @Override
    public void consume(OutboxEventRecord event) {
        Objects.requireNonNull(event, "event must not be null");
        if (!STALE_MAKING_EVENTS.contains(event.eventType())) {
            return;
        }
        islandOf(event.aggregateId()).ifPresent(forget);
    }

    private static java.util.Optional<IslandId> islandOf(String aggregateId) {
        try {
            return java.util.Optional.of(IslandId.of(UUID.fromString(aggregateId)));
        } catch (IllegalArgumentException notAnIslandId) {
            return java.util.Optional.empty();
        }
    }
}
