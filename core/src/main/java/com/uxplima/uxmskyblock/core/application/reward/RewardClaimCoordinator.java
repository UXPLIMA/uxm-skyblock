package com.uxplima.uxmskyblock.core.application.reward;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.reward.RewardComponentState;
import com.uxplima.uxmskyblock.core.domain.reward.RewardComponentType;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrant;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantComponent;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantExpiredException;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantState;

public final class RewardClaimCoordinator {

    public static final Duration DEFAULT_CLAIM_RECOVERY_WINDOW = Duration.ofMinutes(2);

    private final RewardStoragePort storagePort;
    private final Map<RewardComponentType, RewardDeliveryHandler> handlers;
    private final Duration claimRecoveryWindow;

    public RewardClaimCoordinator(RewardStoragePort storagePort, Collection<RewardDeliveryHandler> deliveryHandlers) {
        this(storagePort, deliveryHandlers, DEFAULT_CLAIM_RECOVERY_WINDOW);
    }

    public RewardClaimCoordinator(
            RewardStoragePort storagePort,
            Collection<RewardDeliveryHandler> deliveryHandlers,
            Duration claimRecoveryWindow) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort must not be null");
        Objects.requireNonNull(deliveryHandlers, "deliveryHandlers must not be null");
        this.claimRecoveryWindow = Objects.requireNonNull(claimRecoveryWindow, "claimRecoveryWindow must not be null");
        if (claimRecoveryWindow.isNegative() || claimRecoveryWindow.isZero()) {
            throw new IllegalArgumentException("claimRecoveryWindow must be positive: " + claimRecoveryWindow);
        }
        this.handlers = new EnumMap<>(RewardComponentType.class);
        for (RewardDeliveryHandler handler : deliveryHandlers) {
            this.handlers.put(handler.supportedType(), handler);
        }
    }

    public ClaimRewardResult coordinateClaim(RewardGrant grant, ProfileId callerProfileId) {
        Objects.requireNonNull(grant, "grant must not be null");
        Objects.requireNonNull(callerProfileId, "callerProfileId must not be null");

        if (!grant.recipientProfileId().equals(callerProfileId)) {
            throw new IllegalArgumentException(
                    "Profile " + callerProfileId + " is not the recipient of grant " + grant.grantId());
        }

        if (grant.state() == RewardGrantState.CLAIMED) {
            return ClaimRewardResult.success(grant.grantId(), grant.components().size());
        }

        Instant now = Instant.now();
        if (grant.isExpired(now)) {
            storagePort.updateGrantState(grant.grantId(), RewardGrantState.EXPIRED, null, now);
            throw new RewardGrantExpiredException("Reward grant " + grant.grantId() + " expired at "
                    + grant.optExpiresAt().orElse(null));
        }

        if (grant.state() == RewardGrantState.CLAIMING && !hasStalled(grant, now)) {
            return alreadyBeingClaimed(grant);
        }
        if (!storagePort.compareAndSetGrantState(
                grant.grantId(), grant.state(), RewardGrantState.CLAIMING, null, now)) {
            return alreadyBeingClaimed(grant);
        }

        int committedCount = 0;
        int totalCount = grant.components().size();

        for (RewardGrantComponent component : grant.components()) {
            if (component.isCommitted()) {
                committedCount++;
                continue;
            }

            RewardDeliveryHandler handler = handlers.get(component.componentType());
            if (handler == null) {
                storagePort.updateGrantState(grant.grantId(), RewardGrantState.RECOVERY_REQUIRED, null, Instant.now());
                return ClaimRewardResult.failure(
                        grant.grantId(),
                        RewardGrantState.RECOVERY_REQUIRED,
                        committedCount,
                        totalCount,
                        "No delivery handler registered for component type " + component.componentType());
            }

            RewardDeliveryHandler.DeliveryResult result;
            try {
                result = handler.deliver(grant, component, callerProfileId);
            } catch (Exception ex) {
                result = RewardDeliveryHandler.DeliveryResult.failure("Delivery exception: " + ex.getMessage());
            }

            Instant compUpdateTime = Instant.now();
            if (result.success()) {
                UUID journalOpId = result.journalOperationId() != null
                        ? result.journalOperationId()
                        : component.componentOperationId().value();
                storagePort.updateComponentState(
                        component.componentId(), RewardComponentState.COMMITTED, journalOpId, compUpdateTime);
                committedCount++;
            } else {
                storagePort.updateComponentState(
                        component.componentId(), RewardComponentState.FAILED, null, compUpdateTime);
                storagePort.updateGrantState(grant.grantId(), RewardGrantState.RECOVERY_REQUIRED, null, compUpdateTime);
                return ClaimRewardResult.failure(
                        grant.grantId(),
                        RewardGrantState.RECOVERY_REQUIRED,
                        committedCount,
                        totalCount,
                        result.errorMessage() != null ? result.errorMessage() : "Unknown delivery error");
            }
        }

        if (committedCount == totalCount) {
            Instant completionTime = Instant.now();
            storagePort.updateGrantState(grant.grantId(), RewardGrantState.CLAIMED, completionTime, completionTime);
            return ClaimRewardResult.success(grant.grantId(), totalCount);
        }

        return ClaimRewardResult.failure(
                grant.grantId(),
                RewardGrantState.RECOVERY_REQUIRED,
                committedCount,
                totalCount,
                "Incomplete component delivery: committed " + committedCount + " of " + totalCount);
    }

    private boolean hasStalled(RewardGrant grant, Instant now) {
        return grant.updatedAt().plus(claimRecoveryWindow).isBefore(now);
    }

    private static ClaimRewardResult alreadyBeingClaimed(RewardGrant grant) {
        return ClaimRewardResult.alreadyBeingClaimed(
                grant.grantId(), grant.state(), grant.components().size());
    }
}
