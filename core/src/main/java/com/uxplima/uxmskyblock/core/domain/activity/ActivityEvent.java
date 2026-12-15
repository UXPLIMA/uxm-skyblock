package com.uxplima.uxmskyblock.core.domain.activity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

public record ActivityEvent(
        UUID eventId,
        String instanceId,
        @Nullable ProfileId actorProfileId,
        ActivityEventType eventType,
        ActivityVisibility visibility,
        String payloadTypeId,
        int payloadSchemaVersion,
        String payloadData,
        Instant createdAt,
        @Nullable UUID actorPlayer,
        @Nullable ActivityAmount amount) {

    public ActivityEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(instanceId, "instanceId must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(visibility, "visibility must not be null");
        Objects.requireNonNull(payloadTypeId, "payloadTypeId must not be null");
        Objects.requireNonNull(payloadData, "payloadData must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public ActivityEvent(
            UUID eventId,
            String instanceId,
            @Nullable ProfileId actorProfileId,
            ActivityEventType eventType,
            ActivityVisibility visibility,
            String payloadTypeId,
            int payloadSchemaVersion,
            String payloadData,
            Instant createdAt) {
        this(
                eventId,
                instanceId,
                actorProfileId,
                eventType,
                visibility,
                payloadTypeId,
                payloadSchemaVersion,
                payloadData,
                createdAt,
                null,
                null);
    }
}
