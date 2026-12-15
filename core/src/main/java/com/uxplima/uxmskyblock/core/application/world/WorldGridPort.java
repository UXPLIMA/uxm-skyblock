package com.uxplima.uxmskyblock.core.application.world;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.world.IslandCoordinates;

public interface WorldGridPort {

    IslandCoordinates allocateCenter(long sequenceIndex);

    IslandBounds createBounds(IslandCoordinates center, int initialRadius);

    Optional<Long> resolveSequenceIndex(int x, int z);
}
