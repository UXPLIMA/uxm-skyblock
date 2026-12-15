package com.uxplima.uxmskyblock.bukkit.schematic;

import java.util.Objects;

import org.bukkit.World;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;

public record IslandStart(World world, IslandId islandId, int centerX, int y, int centerZ, StarterPreset preset) {

    public IslandStart {
        Objects.requireNonNull(world, "world must not be null");
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(preset, "preset must not be null");
    }
}
