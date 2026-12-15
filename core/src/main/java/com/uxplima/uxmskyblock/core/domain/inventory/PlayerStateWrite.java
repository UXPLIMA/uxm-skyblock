package com.uxplima.uxmskyblock.core.domain.inventory;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public record PlayerStateWrite(
        PlayerUuid playerUuid,
        ServerNodeId node,
        long sessionEpoch,
        long expectedVersion,
        ProfileInventoryRecord state) {

    public PlayerStateWrite {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(state, "state");
    }

    public long writtenVersion() {
        return expectedVersion + 1;
    }
}
