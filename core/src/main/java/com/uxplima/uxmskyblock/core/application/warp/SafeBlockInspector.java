package com.uxplima.uxmskyblock.core.application.warp;

public interface SafeBlockInspector {

    boolean isSolidFloor(String worldName, int x, int y, int z);

    boolean isPassable(String worldName, int x, int y, int z);

    boolean isHazardous(String worldName, int x, int y, int z);

    default boolean isWithinWorldBounds(String worldName, int y) {
        return y >= -64 && y <= 320;
    }
}
