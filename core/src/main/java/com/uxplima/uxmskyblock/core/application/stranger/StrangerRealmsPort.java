package com.uxplima.uxmskyblock.core.application.stranger;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface StrangerRealmsPort {

    Set<IslandId> findAll();

    boolean exists(IslandId islandId);

    void add(IslandId islandId);

    int farthestReach();
}
