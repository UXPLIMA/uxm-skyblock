package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.biome.IslandBiome;
import org.spongepowered.configurate.ConfigurationNode;

public record BiomeConfiguration(
        boolean enabled, Map<IslandBiome, Integer> requiredLevels, Map<IslandBiome, Boolean> offered) {

    public static final boolean DEFAULT_ENABLED = true;

    public BiomeConfiguration {
        Objects.requireNonNull(requiredLevels, "requiredLevels must not be null");
        Objects.requireNonNull(offered, "offered must not be null");
        requiredLevels = Map.copyOf(requiredLevels);
        offered = Map.copyOf(offered);
    }

    public static BiomeConfiguration defaultConfiguration() {
        Map<IslandBiome, Integer> levels = new LinkedHashMap<>();
        Map<IslandBiome, Boolean> offered = new LinkedHashMap<>();
        for (IslandBiome biome : IslandBiome.values()) {
            levels.put(biome, biome.requiredLevel());
            offered.put(biome, true);
        }
        return new BiomeConfiguration(DEFAULT_ENABLED, levels, offered);
    }

    public int requiredLevelOf(IslandBiome biome) {
        Objects.requireNonNull(biome, "biome must not be null");
        return requiredLevels.getOrDefault(biome, biome.requiredLevel());
    }

    public boolean offers(IslandBiome biome) {
        Objects.requireNonNull(biome, "biome must not be null");
        return offered.getOrDefault(biome, true);
    }

    public static BiomeConfiguration load(ConfigurationNode rootNode) {
        Objects.requireNonNull(rootNode, "rootNode must not be null");
        ConfigurationNode node = rootNode.node("biomes");
        if (node.virtual() || node.empty()) {
            return defaultConfiguration();
        }

        boolean enabled = node.node("enabled").getBoolean(DEFAULT_ENABLED);
        Map<IslandBiome, Integer> levels = new LinkedHashMap<>();
        Map<IslandBiome, Boolean> offered = new LinkedHashMap<>();
        ConfigurationNode list = node.node("unlocks");
        for (IslandBiome biome : IslandBiome.values()) {
            ConfigurationNode entry = list.node(biome.id());
            levels.put(biome, Math.max(0, entry.node("required-level").getInt(biome.requiredLevel())));
            offered.put(biome, entry.node("offered").getBoolean(true));
        }
        return new BiomeConfiguration(enabled, levels, offered);
    }

    public String offeredNames() {
        return Arrays.stream(IslandBiome.values())
                .filter(this::offers)
                .map(biome -> biome.id().toLowerCase(Locale.ROOT))
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }
}
