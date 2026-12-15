package com.uxplima.uxmskyblock.core.domain.dimension;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import org.jspecify.annotations.Nullable;

public record DimensionMapping(
        IslandDimensionType dimensionType,
        DimensionMode mode,
        String worldName,
        @Nullable UpgradeId requiredUpgrade,
        @Nullable String schematic) {

    public DimensionMapping {
        Objects.requireNonNull(dimensionType, "dimensionType must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");
    }

    public boolean isPrivateIsland() {
        return mode == DimensionMode.PRIVATE_ISLAND;
    }

    public boolean isSharedWorld() {
        return mode == DimensionMode.SHARED_WORLD;
    }

    public boolean isEnabled() {
        return mode.isEnabled();
    }
}
