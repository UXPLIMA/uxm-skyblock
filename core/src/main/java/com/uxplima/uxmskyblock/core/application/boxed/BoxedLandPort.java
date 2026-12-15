package com.uxplima.uxmskyblock.core.application.boxed;

import java.util.OptionalInt;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface BoxedLandPort {

    void begin(IslandId islandId);

    OptionalInt rings(IslandId islandId);

    boolean copied(IslandId islandId, int from, int to);
}
