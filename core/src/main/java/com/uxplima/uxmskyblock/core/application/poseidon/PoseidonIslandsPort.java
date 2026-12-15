package com.uxplima.uxmskyblock.core.application.poseidon;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface PoseidonIslandsPort {

    Set<IslandId> findAll();

    boolean exists(IslandId islandId);

    void add(IslandId islandId);
}
