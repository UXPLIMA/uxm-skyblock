package com.uxplima.uxmskyblock.core.application.recycle;

import java.util.List;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.recycle.IslandFootprint;

public interface IslandFootprintPort {

    void record(IslandId islandId, IslandFootprint footprint);

    List<IslandFootprint> of(IslandId islandId);

    void forget(IslandId islandId);

    static IslandFootprintPort none() {
        return new IslandFootprintPort() {
            @Override
            public void record(IslandId islandId, IslandFootprint footprint) {}

            @Override
            public List<IslandFootprint> of(IslandId islandId) {
                return List.of();
            }

            @Override
            public void forget(IslandId islandId) {}
        };
    }
}
