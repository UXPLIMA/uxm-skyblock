package com.uxplima.uxmskyblock.core.application.reward;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.reward.RewardComponentType;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrant;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantComponent;
import org.jspecify.annotations.Nullable;

public interface RewardDeliveryHandler {

    RewardComponentType supportedType();

    DeliveryResult deliver(RewardGrant grant, RewardGrantComponent component, ProfileId recipientProfileId);

    record DeliveryResult(
            boolean success,
            @Nullable UUID journalOperationId,
            @Nullable String errorMessage) {

        public DeliveryResult {
            if (success && errorMessage != null) {
                throw new IllegalArgumentException("Successful delivery cannot have an error message");
            }
        }

        public static DeliveryResult success(@Nullable UUID journalOperationId) {
            return new DeliveryResult(true, journalOperationId, null);
        }

        public static DeliveryResult failure(String errorMessage) {
            return new DeliveryResult(
                    false, null, Objects.requireNonNull(errorMessage, "errorMessage must not be null"));
        }

        public Optional<UUID> optJournalOperationId() {
            return Optional.ofNullable(journalOperationId);
        }
    }
}
