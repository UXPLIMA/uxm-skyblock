package com.uxplima.uxmskyblock.core.domain.network;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public record NodeHealth(
        ServerNodeId nodeId, boolean active, int currentHostedCount, int maxCapacity, double averageMspt) {

    public NodeHealth {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
    }

    public double loadFactor() {
        return maxCapacity > 0 ? (double) currentHostedCount / (double) maxCapacity : 1.0;
    }
}
