package com.uxplima.uxmskyblock.core.application.boundary;

import java.util.Map;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandEdgePort {

    Optional<String> find(IslandId islandId);

    Map<IslandId, String> findAll();

    void keep(IslandId islandId, String style);
}
