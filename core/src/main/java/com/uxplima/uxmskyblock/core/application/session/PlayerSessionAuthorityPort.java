package com.uxplima.uxmskyblock.core.application.session;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.session.PlayerSessionRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.session.SessionAuthorityOutcome;

public interface PlayerSessionAuthorityPort {

    Optional<PlayerSessionRecord> findSession(PlayerUuid playerUuid);

    SessionAuthorityOutcome ensureSession(PlayerUuid playerUuid, ProfileId defaultProfileId, ServerNodeId currentNode);

    SessionAuthorityOutcome renew(PlayerUuid playerUuid, ServerNodeId currentNode, long currentEpoch);

    SessionAuthorityOutcome drain(PlayerUuid playerUuid, ServerNodeId currentNode, long currentEpoch);

    SessionAuthorityOutcome prepareHandoff(
            PlayerUuid playerUuid,
            ServerNodeId currentNode,
            long currentEpoch,
            String handoffId,
            ServerNodeId targetNode);

    SessionAuthorityOutcome plannedAcquire(
            PlayerUuid playerUuid,
            ServerNodeId expectedSourceNode,
            long expectedSourceEpoch,
            String expectedHandoffId,
            ServerNodeId destinationNode);

    SessionAuthorityOutcome failureTakeover(PlayerUuid playerUuid, long expectedEpoch, ServerNodeId destinationNode);

    SessionAuthorityOutcome markRecoveredActive(PlayerUuid playerUuid, ServerNodeId currentNode, long currentEpoch);

    SessionAuthorityOutcome releaseToOffline(PlayerUuid playerUuid, ServerNodeId currentNode, long currentEpoch);
}
