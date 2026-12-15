package com.uxplima.uxmskyblock.core.application.reward;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.reward.RewardComponentState;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrant;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantId;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantState;
import org.jspecify.annotations.Nullable;

public interface RewardStoragePort {

    void saveGrant(RewardGrant grant);

    Optional<RewardGrant> findGrantById(RewardGrantId grantId);

    List<RewardGrant> findPendingGrantsByRecipient(ProfileId recipientProfileId);

    List<RewardGrant> findAllGrantsByRecipient(ProfileId recipientProfileId);

    void updateGrantState(
            RewardGrantId grantId, RewardGrantState state, @Nullable Instant claimedAt, Instant updatedAt);

    boolean compareAndSetGrantState(
            RewardGrantId grantId,
            RewardGrantState expectedState,
            RewardGrantState newState,
            @Nullable Instant claimedAt,
            Instant updatedAt);

    void updateComponentState(
            UUID componentId, RewardComponentState state, @Nullable UUID journalOperationId, Instant updatedAt);

    int expireGrants(Instant now);
}
