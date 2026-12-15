package com.uxplima.uxmskyblock.core.application.freeze;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandVisitorEvictionPort {

    void evictNonStaffVisitors(IslandId islandId, String reason);
}
