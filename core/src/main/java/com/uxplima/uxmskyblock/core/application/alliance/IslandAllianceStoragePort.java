package com.uxplima.uxmskyblock.core.application.alliance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.alliance.IslandAlliance;
import com.uxplima.uxmskyblock.core.domain.alliance.IslandAllianceInvite;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandAllianceStoragePort {

    void saveAlliance(IslandAlliance alliance);

    void removeAlliance(IslandId islandA, IslandId islandB);

    boolean areAllied(IslandId islandA, IslandId islandB);

    List<IslandAlliance> findAlliances(IslandId islandId);

    int countAlliances(IslandId islandId);

    void saveInvite(IslandAllianceInvite invite);

    Optional<IslandAllianceInvite> findInvite(IslandId senderIslandId, IslandId targetIslandId);

    List<IslandAllianceInvite> findPendingInvites(IslandId targetIslandId, Instant now);

    void deleteInvite(IslandId senderIslandId, IslandId targetIslandId);

    void purgeExpiredInvites(Instant now);
}
