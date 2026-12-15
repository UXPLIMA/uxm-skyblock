package com.uxplima.uxmskyblock.core.application.boxed;

import java.util.Map;

import com.uxplima.uxmskyblock.core.domain.boxed.BoxOffset;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface BoxOffsetsPort {

    Map<IslandId, BoxOffset> findAll();

    void move(IslandId islandId, BoxOffset offset);
}
