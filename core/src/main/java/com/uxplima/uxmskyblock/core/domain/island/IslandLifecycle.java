package com.uxplima.uxmskyblock.core.domain.island;

public enum IslandLifecycle {
    ACTIVE,
    DELETING,
    RECYCLING,
    ARCHIVED;

    public boolean isOperational() {
        return this == ACTIVE;
    }
}
