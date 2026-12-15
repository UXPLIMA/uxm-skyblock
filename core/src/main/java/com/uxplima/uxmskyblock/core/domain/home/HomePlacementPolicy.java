package com.uxplima.uxmskyblock.core.domain.home;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.dimension.DimensionId;
import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;

public record HomePlacementPolicy(Map<DimensionId, HomeDimensionRule> dimensions, Set<GameModeType> disabledInModes) {

    public enum Verdict {
        ALLOWED,
        MODE_DISABLED,
        DIMENSION_NOT_ALLOWED,
        NO_PERMISSION,
        OUTSIDE_ISLAND
    }

    public HomePlacementPolicy {
        Objects.requireNonNull(dimensions, "dimensions must not be null");
        Objects.requireNonNull(disabledInModes, "disabledInModes must not be null");
        dimensions = Map.copyOf(new LinkedHashMap<>(dimensions));
        disabledInModes = disabledInModes.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(disabledInModes));
    }

    public static HomePlacementPolicy shipped() {
        return new HomePlacementPolicy(
                Map.of(
                        DimensionId.OVERWORLD, HomeDimensionRule.onIsland(),
                        DimensionId.THE_NETHER, HomeDimensionRule.onIsland(),
                        DimensionId.THE_END, HomeDimensionRule.onIsland()),
                Set.of());
    }

    public Optional<String> permissionFor(DimensionId dimension) {
        Objects.requireNonNull(dimension, "dimension must not be null");
        HomeDimensionRule rule = dimensions.get(dimension);
        return rule == null || rule.permission().isEmpty() ? Optional.empty() : Optional.of(rule.permission());
    }

    public Verdict check(DimensionId dimension, GameModeType mode, boolean hasPermission, boolean onOwnIsland) {
        Objects.requireNonNull(dimension, "dimension must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        if (disabledInModes.contains(mode)) {
            return Verdict.MODE_DISABLED;
        }
        HomeDimensionRule rule = dimensions.get(dimension);
        if (rule == null || !rule.allowed()) {
            return Verdict.DIMENSION_NOT_ALLOWED;
        }
        if (!rule.permission().isEmpty() && !hasPermission) {
            return Verdict.NO_PERMISSION;
        }
        if (rule.onIslandOnly() && !onOwnIsland) {
            return Verdict.OUTSIDE_ISLAND;
        }
        return Verdict.ALLOWED;
    }
}
