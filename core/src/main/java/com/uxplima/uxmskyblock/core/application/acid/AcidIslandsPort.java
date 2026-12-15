package com.uxplima.uxmskyblock.core.application.acid;

import java.util.Map;
import java.util.OptionalInt;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface AcidIslandsPort {

    Map<IslandId, Integer> findAll();

    OptionalInt find(IslandId islandId);

    void add(IslandId islandId, int seaLevel);
}
