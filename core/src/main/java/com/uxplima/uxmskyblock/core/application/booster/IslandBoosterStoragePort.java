package com.uxplima.uxmskyblock.core.application.booster;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.booster.BoosterCategory;
import com.uxplima.uxmskyblock.core.domain.booster.IslandBooster;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface IslandBoosterStoragePort {

    void saveBooster(IslandBooster booster);

    void saveAll(Collection<IslandBooster> boosters);

    Optional<IslandBooster> findById(UUID boosterId);

    List<IslandBooster> findByIsland(IslandId islandId);

    List<IslandBooster> findByIslandAndCategory(IslandId islandId, BoosterCategory category);

    void deleteById(UUID boosterId);

    void deleteByIsland(IslandId islandId);

    int purgeExpired(Instant now);
}
