package com.uxplima.uxmskyblock.core.domain.oneblock;

import java.util.Objects;

public record OneBlockPhase(
        String key, long blocks, WeightedPool blockPool, WeightedPool creaturePool, double creatureChance) {

    public OneBlockPhase {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(blockPool, "blockPool");
        Objects.requireNonNull(creaturePool, "creaturePool");
        if (key.isBlank()) {
            throw new IllegalArgumentException("A phase needs a name");
        }
        if (blocks < 1) {
            throw new IllegalArgumentException("Phase " + key + " must last at least one break: " + blocks);
        }
        if (blockPool.isEmpty()) {
            throw new IllegalArgumentException("Phase " + key + " has no block to turn into");
        }
        if (!(creatureChance >= 0 && creatureChance <= 1)) {
            throw new IllegalArgumentException("Phase " + key + " creature chance must be 0 to 1: " + creatureChance);
        }
    }
}
