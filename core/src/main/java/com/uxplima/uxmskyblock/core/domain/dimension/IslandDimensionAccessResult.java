package com.uxplima.uxmskyblock.core.domain.dimension;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public sealed interface IslandDimensionAccessResult {

    record Allowed(IslandDimensionType dimensionType, DimensionMode mode, String targetWorld, boolean schematicRequired)
            implements IslandDimensionAccessResult {
        public Allowed {
            Objects.requireNonNull(dimensionType, "dimensionType must not be null");
            Objects.requireNonNull(mode, "mode must not be null");
            Objects.requireNonNull(targetWorld, "targetWorld must not be null");
        }
    }

    record Locked(IslandDimensionType dimensionType, UpgradeId requiredUpgrade) implements IslandDimensionAccessResult {
        public Locked {
            Objects.requireNonNull(dimensionType, "dimensionType must not be null");
            Objects.requireNonNull(requiredUpgrade, "requiredUpgrade must not be null");
        }
    }

    record Disabled(IslandDimensionType dimensionType) implements IslandDimensionAccessResult {
        public Disabled {
            Objects.requireNonNull(dimensionType, "dimensionType must not be null");
        }
    }

    record NoIsland() implements IslandDimensionAccessResult {}
}
