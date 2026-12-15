package com.uxplima.uxmskyblock.core.domain.snapshot;

public enum RestoreMode {
    GEOMETRY_ONLY,

    WORLD_CONTENT_SAFE,

    FULL_ISLAND;

    public boolean restoresRelationalState() {
        return this != GEOMETRY_ONLY;
    }

    public boolean restoresMembership() {
        return this == FULL_ISLAND;
    }

    public boolean restoresEntities() {
        return this != GEOMETRY_ONLY;
    }

    public static RestoreMode safeDefault() {
        return WORLD_CONTENT_SAFE;
    }
}
