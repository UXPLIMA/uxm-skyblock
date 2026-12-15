package com.uxplima.uxmskyblock.core.domain.world;

public record IslandCoordinates(int x, int z) {

    public static IslandCoordinates of(int x, int z) {
        return new IslandCoordinates(x, z);
    }
}
