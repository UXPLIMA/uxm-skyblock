package com.uxplima.uxmskyblock.core.application.dimension;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.dimension.IslandDimensionType;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandDimensionStoragePort {

    void markDimensionGenerated(IslandId islandId, IslandDimensionType dimension);

    boolean hasGeneratedDimension(IslandId islandId, IslandDimensionType dimension);

    Set<IslandDimensionType> getGeneratedDimensions(IslandId islandId);

    void deleteIslandDimensions(IslandId islandId);
}
