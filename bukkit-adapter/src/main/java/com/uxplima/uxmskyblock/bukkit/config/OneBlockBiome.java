package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Objects;

import org.bukkit.block.Biome;

public record OneBlockBiome(Biome biome, int radius) {

    public static final int ISLAND = -1;

    public OneBlockBiome {
        Objects.requireNonNull(biome, "biome must not be null");
        if (radius < ISLAND) {
            throw new IllegalArgumentException("a radius is not below nothing: " + radius);
        }
    }

    public boolean wholeIsland() {
        return radius == ISLAND;
    }
}
