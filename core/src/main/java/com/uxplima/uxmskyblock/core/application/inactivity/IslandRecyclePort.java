package com.uxplima.uxmskyblock.core.application.inactivity;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandRecyclePort {

    void recycleIsland(IslandId islandId);
}
