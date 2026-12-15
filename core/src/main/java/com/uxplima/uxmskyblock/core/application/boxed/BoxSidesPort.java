package com.uxplima.uxmskyblock.core.application.boxed;

import java.util.Map;

import com.uxplima.uxmskyblock.core.domain.boxed.BoxSide;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface BoxSidesPort {

    Map<IslandId, BoxSide> findAll();

    void choose(IslandId islandId, BoxSide side);
}
