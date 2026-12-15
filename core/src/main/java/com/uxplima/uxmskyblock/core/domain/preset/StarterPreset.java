package com.uxplima.uxmskyblock.core.domain.preset;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.biome.IslandBiome;
import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;

public record StarterPreset(
        String id,
        String displayName,
        String description,
        String schematicPath,
        IslandBiome defaultBiome,
        GameModeType mode,
        List<String> start,
        StartTemplateBundle dimensions,
        String world) {

    public static final String PLATFORM = "uxm:platform";

    public StarterPreset {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(schematicPath, "schematicPath must not be null");
        Objects.requireNonNull(defaultBiome, "defaultBiome must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(dimensions, "dimensions must not be null");
        Objects.requireNonNull(world, "world must not be null");
        world = world.strip();
        start = List.copyOf(start);
        if (start.isEmpty()) {
            throw new IllegalArgumentException("The preset " + id + " builds nothing: its start names no action");
        }
    }

    public StarterPreset(
            String id,
            String displayName,
            String description,
            String schematicPath,
            IslandBiome defaultBiome,
            GameModeType mode,
            List<String> start,
            StartTemplateBundle dimensions) {
        this(id, displayName, description, schematicPath, defaultBiome, mode, start, dimensions, "");
    }

    public String worldOr(String islandWorld) {
        return world.isEmpty() ? islandWorld : world;
    }

    public StarterPreset(
            String id,
            String displayName,
            String description,
            String schematicPath,
            IslandBiome defaultBiome,
            GameModeType mode,
            List<String> start) {
        this(id, displayName, description, schematicPath, defaultBiome, mode, start, StartTemplateBundle.shipped());
    }

    public StarterPreset(
            String id, String displayName, String description, String schematicPath, IslandBiome defaultBiome) {
        this(id, displayName, description, schematicPath, defaultBiome, GameModeType.SKYBLOCK, List.of(PLATFORM));
    }
}
