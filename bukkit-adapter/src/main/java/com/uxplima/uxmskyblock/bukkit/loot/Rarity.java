package com.uxplima.uxmskyblock.bukkit.loot;

import java.util.Objects;

public record Rarity(String name, int weight, String effects) {

    public static final String COMMON = "common";

    public Rarity {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(effects, "effects");
        if (weight < 0) {
            throw new IllegalArgumentException("the weight of " + name + " is below zero: " + weight);
        }
    }
}
