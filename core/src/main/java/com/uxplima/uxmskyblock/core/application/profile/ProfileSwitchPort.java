package com.uxplima.uxmskyblock.core.application.profile;

import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.profile.ProfileSwitchOperation;
import com.uxplima.uxmskyblock.core.domain.result.Result;
import com.uxplima.uxmskyblock.core.domain.result.Unit;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.jspecify.annotations.Nullable;

public interface ProfileSwitchPort {

    Result<ProfileSwitchOperation.Preparing, String> reserveSwitch(
            UUID operationId,
            PlayerUuid playerId,
            ProfileId fromProfileId,
            ProfileId toProfileId,
            ServerNodeId currentNode,
            long expectedEpoch);

    Result<ProfileSwitchOperation.SourceSnapshotted, String> recordSourceSnapshot(
            UUID operationId, byte[] sourceSnapshot);

    Result<ProfileSwitchOperation.TargetLoaded, String> recordTargetLoaded(UUID operationId, byte[] targetSnapshot);

    Result<ProfileSwitchOperation.TargetApplyIntent, String> recordTargetApplyIntent(UUID operationId);

    Result<ProfileSwitchOperation.PlayerApplied, String> recordPlayerApplied(UUID operationId);

    Result<ProfileSwitchOperation.Committed, String> commitSwitch(
            UUID operationId, PlayerUuid playerId, ProfileId toProfileId, ServerNodeId currentNode, long expectedEpoch);

    default Result<ProfileSwitchOperation.Committed, String> commitSwitch(
            UUID operationId,
            PlayerUuid playerId,
            ProfileId toProfileId,
            ServerNodeId currentNode,
            long expectedEpoch,
            @Nullable StagedOutboxEvent outboxEvent) {
        return commitSwitch(operationId, playerId, toProfileId, currentNode, expectedEpoch);
    }

    Result<Unit, String> abortSwitch(UUID operationId, PlayerUuid playerId, String failureReason);

    Optional<ProfileSwitchOperation> findOperation(UUID operationId);

    Optional<ProfileSwitchOperation> findActiveOperation(PlayerUuid playerId);

    Optional<PlayerUuid> resolvePlayerUuid(ProfileId profileId);
}
