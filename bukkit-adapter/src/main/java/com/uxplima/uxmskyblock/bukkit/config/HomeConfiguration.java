package com.uxplima.uxmskyblock.bukkit.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.dimension.DimensionId;
import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;
import com.uxplima.uxmskyblock.core.domain.home.HomeDimensionRule;
import com.uxplima.uxmskyblock.core.domain.home.HomeLimitPolicy;
import com.uxplima.uxmskyblock.core.domain.home.HomePlacementPolicy;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;

public record HomeConfiguration(
        boolean enabled,
        int baseHomes,
        int maxHomes,
        Map<String, Integer> permissionTiers,
        HomePlacementPolicy placement) {

    public HomeConfiguration {
        Objects.requireNonNull(permissionTiers, "permissionTiers must not be null");
        Objects.requireNonNull(placement, "placement must not be null");
        if (baseHomes < 1) {
            throw new IllegalArgumentException("homes.base must be at least 1: " + baseHomes);
        }
        if (maxHomes < baseHomes) {
            throw new IllegalArgumentException("homes.max must not be below homes.base: " + maxHomes);
        }
        permissionTiers = Map.copyOf(permissionTiers);
    }

    public HomeConfiguration(boolean enabled, int baseHomes, int maxHomes, Map<String, Integer> permissionTiers) {
        this(enabled, baseHomes, maxHomes, permissionTiers, HomePlacementPolicy.shipped());
    }

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(HomeConfiguration.class.getName());

    public static HomeConfiguration defaults() {
        return new HomeConfiguration(true, 1, 10, Map.of());
    }

    public static HomeConfiguration load(@Nullable ConfigurationNode rootNode) {
        if (rootNode == null) {
            return defaults();
        }
        ConfigurationNode homes = rootNode.node("homes");
        boolean enabled = homes.node("enabled").getBoolean(true);
        int base = homes.node("base").getInt(1);
        int max = homes.node("max").getInt(10);

        Map<String, Integer> tiers = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                homes.node("permission-tiers").childrenMap().entrySet()) {
            String node = String.valueOf(entry.getKey());
            int granted = entry.getValue().getInt(0);
            if (!node.isBlank() && granted > 0) {
                tiers.put(node, granted);
            }
        }
        return new HomeConfiguration(
                enabled, Math.max(1, base), Math.max(Math.max(1, base), max), tiers, placementOf(homes));
    }

    private static HomePlacementPolicy placementOf(ConfigurationNode homes) {
        ConfigurationNode written = homes.node("dimensions");
        Map<DimensionId, HomeDimensionRule> dimensions = new LinkedHashMap<>();
        if (written.virtual() || !written.isMap()) {
            dimensions.putAll(HomePlacementPolicy.shipped().dimensions());
        }
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                written.childrenMap().entrySet()) {
            String id = String.valueOf(entry.getKey()).trim();
            if (id.isEmpty()) {
                continue;
            }
            ConfigurationNode rule = entry.getValue();
            dimensions.put(
                    DimensionId.of(id),
                    new HomeDimensionRule(
                            rule.node("allowed").getBoolean(true),
                            rule.node("on-island-only").getBoolean(true),
                            rule.node("permission").getString("")));
        }
        java.util.Set<GameModeType> off = java.util.EnumSet.noneOf(GameModeType.class);
        for (ConfigurationNode mode : homes.node("disabled-in-modes").childrenList()) {
            String name = mode.getString("").trim();
            try {
                off.add(GameModeType.valueOf(name.toUpperCase(java.util.Locale.ROOT)));
            } catch (IllegalArgumentException unknown) {
                LOGGER.warning(() -> "homes.disabled-in-modes names '" + name + "', which is no game mode.");
            }
        }
        return new HomePlacementPolicy(dimensions, off);
    }

    public int allowanceFor(java.util.function.Predicate<String> holdsPermission) {
        Objects.requireNonNull(holdsPermission, "holdsPermission must not be null");
        int allowance = baseHomes;
        for (Map.Entry<String, Integer> tier : permissionTiers.entrySet()) {
            if (holdsPermission.test(tier.getKey())) {
                allowance = Math.max(allowance, tier.getValue());
            }
        }
        return Math.min(allowance, maxHomes);
    }

    public HomeLimitPolicy limitPolicy() {
        int ceiling = maxHomes;
        int floor = baseHomes;
        return allowance -> Math.min(ceiling, Math.max(floor, allowance));
    }
}
