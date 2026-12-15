package com.uxplima.uxmskyblock.core.application.activity;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.activity.ActivityAmount;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityEvent;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityEventType;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityQuery;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityTotal;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityVisibility;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

public final class ActivityFeedService {

    private final ActivityFeedStoragePort storagePort;
    private volatile java.util.function.Function<ProfileId, java.util.Optional<UUID>> players =
            profile -> java.util.Optional.empty();

    public ActivityFeedService(ActivityFeedStoragePort storagePort) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort must not be null");
    }

    public void usePlayers(java.util.function.Function<ProfileId, java.util.Optional<UUID>> players) {
        this.players = Objects.requireNonNull(players, "players must not be null");
    }

    public ActivityEvent recordActivity(
            String instanceId,
            @Nullable ProfileId actorProfileId,
            ActivityEventType eventType,
            ActivityVisibility visibility,
            String payloadTypeId,
            int payloadSchemaVersion,
            String payloadData) {

        Objects.requireNonNull(instanceId, "instanceId must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(visibility, "visibility must not be null");
        Objects.requireNonNull(payloadTypeId, "payloadTypeId must not be null");
        Objects.requireNonNull(payloadData, "payloadData must not be null");

        ActivityEvent event = new ActivityEvent(
                UUID.randomUUID(),
                instanceId,
                actorProfileId,
                eventType,
                visibility,
                payloadTypeId,
                payloadSchemaVersion,
                payloadData,
                Instant.now(),
                actorProfileId == null ? null : players.apply(actorProfileId).orElse(null),
                null);

        storagePort.appendEvent(event);
        return event;
    }

    public ActivityEvent record(
            String instanceId,
            @Nullable ProfileId actorProfileId,
            ActivityEventType eventType,
            ActivityVisibility visibility,
            String messageKey,
            java.util.Map<String, String> values) {
        Objects.requireNonNull(messageKey, "messageKey must not be null");
        Objects.requireNonNull(values, "values must not be null");
        return recordActivity(
                instanceId,
                actorProfileId,
                eventType,
                visibility,
                messageKey,
                1,
                com.uxplima.uxmskyblock.core.domain.message.MessagePayload.pack(values));
    }

    public ActivityEvent recordMove(
            String instanceId,
            UUID player,
            ActivityEventType eventType,
            ActivityVisibility visibility,
            String messageKey,
            java.util.Map<String, String> values,
            ActivityAmount amount) {
        Objects.requireNonNull(instanceId, "instanceId must not be null");
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(visibility, "visibility must not be null");
        Objects.requireNonNull(messageKey, "messageKey must not be null");
        Objects.requireNonNull(values, "values must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        ActivityEvent event = new ActivityEvent(
                UUID.randomUUID(),
                instanceId,
                null,
                eventType,
                visibility,
                messageKey,
                1,
                com.uxplima.uxmskyblock.core.domain.message.MessagePayload.pack(values),
                Instant.now(),
                player,
                amount);
        storagePort.appendEvent(event);
        return event;
    }

    public ActivityPage page(ActivityQuery query, int page, int size) {
        Objects.requireNonNull(query, "query must not be null");
        int perPage = Math.max(1, size);
        int total = storagePort.count(query);
        int pages = Math.max(1, (total + perPage - 1) / perPage);
        int shown = Math.clamp(page, 0, pages - 1);
        return new ActivityPage(storagePort.find(query, shown * perPage, perPage), shown, pages, total);
    }

    public List<ActivityTotal> totals(ActivityQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        return storagePort.totals(query);
    }

    public record ActivityPage(List<ActivityEvent> events, int page, int pages, int total) {
        public ActivityPage {
            events = List.copyOf(events);
        }
    }

    public int purgeOlderThan(Instant before) {
        Objects.requireNonNull(before, "before must not be null");
        return storagePort.purgeEventsBefore(before);
    }

    public List<ActivityEvent> getRecentActivities(String instanceId, int limit) {
        Objects.requireNonNull(instanceId, "instanceId must not be null");
        return storagePort.findEventsByInstanceId(instanceId, Math.max(1, limit));
    }
}
