package com.uxplima.uxmskyblock.core.domain.reward;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record RewardGrantComponent(
        UUID componentId,
        RewardGrantId grantId,
        int componentIndex,
        RewardComponentOperationId componentOperationId,
        RewardComponentType componentType,
        String payloadTypeId,
        int payloadSchemaVersion,
        String payloadData,
        RewardComponentState state,
        @Nullable UUID journalOperationId,
        Instant updatedAt) {

    public RewardGrantComponent {
        Objects.requireNonNull(componentId, "componentId must not be null");
        Objects.requireNonNull(grantId, "grantId must not be null");
        if (componentIndex < 0) {
            throw new IllegalArgumentException("componentIndex must be non-negative: " + componentIndex);
        }
        Objects.requireNonNull(componentOperationId, "componentOperationId must not be null");
        Objects.requireNonNull(componentType, "componentType must not be null");
        Objects.requireNonNull(payloadTypeId, "payloadTypeId must not be null");
        if (payloadTypeId.isBlank()) {
            throw new IllegalArgumentException("payloadTypeId must not be blank");
        }
        if (payloadSchemaVersion < 1) {
            throw new IllegalArgumentException("payloadSchemaVersion must be at least 1: " + payloadSchemaVersion);
        }
        Objects.requireNonNull(payloadData, "payloadData must not be null");
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public boolean isCommitted() {
        return state == RewardComponentState.COMMITTED;
    }

    public Optional<UUID> optJournalOperationId() {
        return Optional.ofNullable(journalOperationId);
    }

    public RewardGrantComponent withCommitted(@Nullable UUID journalOpId, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new RewardGrantComponent(
                componentId,
                grantId,
                componentIndex,
                componentOperationId,
                componentType,
                payloadTypeId,
                payloadSchemaVersion,
                payloadData,
                RewardComponentState.COMMITTED,
                journalOpId != null ? journalOpId : componentOperationId.value(),
                now);
    }

    public RewardGrantComponent withFailed(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new RewardGrantComponent(
                componentId,
                grantId,
                componentIndex,
                componentOperationId,
                componentType,
                payloadTypeId,
                payloadSchemaVersion,
                payloadData,
                RewardComponentState.FAILED,
                journalOperationId,
                now);
    }
}
