package com.uxplima.uxmskyblock.core.application.island;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthorityOutcome;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthorityRecord;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthoritySweep;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface IslandAuthorityPort {

    IslandAuthorityOutcome acquireAuthority(IslandId islandId, ServerNodeId nodeId, int leaseSeconds);

    IslandAuthorityOutcome renewAuthority(IslandId islandId, ServerNodeId nodeId, long expectedEpoch, int leaseSeconds);

    IslandAuthorityOutcome takeoverAuthority(
            IslandId islandId, ServerNodeId newNodeId, long expectedEpoch, int leaseSeconds);

    Optional<IslandAuthorityRecord> findAuthority(IslandId islandId);

    IslandAuthoritySweep sweepAuthority(ServerNodeId nodeId, String worldName, int leaseSeconds);
}
