package com.uxplima.uxmskyblock.core.domain.activity;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record ActivityQuery(
        String instanceId,
        @Nullable UUID player,
        Set<ActivityEventType> types,
        @Nullable Instant since) {

    public ActivityQuery {
        Objects.requireNonNull(instanceId, "instanceId must not be null");
        Objects.requireNonNull(types, "types must not be null");
        types = types.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(types));
    }

    public static ActivityQuery all(String instanceId) {
        return new ActivityQuery(instanceId, null, Set.of(), null);
    }

    public ActivityQuery withPlayer(@Nullable UUID player) {
        return new ActivityQuery(instanceId, player, types, since);
    }

    public ActivityQuery withTypes(Set<ActivityEventType> types) {
        return new ActivityQuery(instanceId, player, types, since);
    }

    public ActivityQuery withSince(@Nullable Instant since) {
        return new ActivityQuery(instanceId, player, types, since);
    }

    public boolean reads(ActivityEvent event) {
        return event.instanceId().equals(instanceId)
                && (player == null || player.equals(event.actorPlayer()))
                && (types.isEmpty() || types.contains(event.eventType()))
                && (since == null || !event.createdAt().isBefore(since));
    }
}
