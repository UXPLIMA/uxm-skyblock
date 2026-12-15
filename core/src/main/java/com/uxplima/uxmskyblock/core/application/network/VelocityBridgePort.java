package com.uxplima.uxmskyblock.core.application.network;

import java.util.concurrent.CompletableFuture;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface VelocityBridgePort {

    CompletableFuture<Boolean> routePlayer(PlayerUuid playerUuid, ServerNodeId targetNode, IslandId targetIslandId);
}
