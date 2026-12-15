package com.uxplima.uxmskyblock.core.application.boxed;

import java.util.Map;
import java.util.OptionalLong;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface BoxedIslandsPort {

    Map<IslandId, Long> findAll();

    OptionalLong find(IslandId islandId);

    void add(IslandId islandId);

    boolean earn(IslandId islandId, String advancement, int blocks);

    String OPERATOR = "uxmskyblock:operator";

    void grant(IslandId islandId, long blocks);

    String BOUGHT = "uxmskyblock:bought/";

    long bought(IslandId islandId);
}
