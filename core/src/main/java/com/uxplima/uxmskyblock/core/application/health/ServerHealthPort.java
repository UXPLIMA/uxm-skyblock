package com.uxplima.uxmskyblock.core.application.health;

public interface ServerHealthPort {

    double ticksPerSecond();

    int activeIslandCount();

    double spatialCacheHitRatio();
}
