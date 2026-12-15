package com.uxplima.uxmskyblock.core.application.network;

import java.time.Duration;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface ClusterRoutingDirectoryPort {

    Optional<ServerNodeId> findAuthoritativeNode(IslandId islandId);

    void cacheRoute(IslandId islandId, ServerNodeId nodeId, long epoch, Duration ttl);

    void invalidateRoute(IslandId islandId);

    default boolean isAvailable() {
        return true;
    }
}
