package com.uxplima.uxmskyblock.core.application.brix;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface BrixPlotsPort {

    Set<IslandId> findAll();

    boolean exists(IslandId islandId);

    void add(IslandId islandId);
}
