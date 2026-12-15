package com.uxplima.uxmskyblock.core.domain.dimension;

public enum DimensionMode {
    PRIVATE_ISLAND,

    SHARED_WORLD,

    DISABLED;

    public boolean isEnabled() {
        return this != DISABLED;
    }
}
