package com.uxplima.uxmskyblock.core.application.warp;

import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.warp.IslandBan;
import com.uxplima.uxmskyblock.core.domain.warp.IslandWarp;
import com.uxplima.uxmskyblock.core.domain.warp.IslandWarpId;
import com.uxplima.uxmskyblock.core.domain.warp.WarpCategory;
import com.uxplima.uxmskyblock.core.domain.warp.WarpName;

public interface IslandWarpStoragePort {

    void saveWarp(IslandWarp warp);

    Optional<IslandWarp> findWarpById(IslandWarpId warpId);

    Optional<IslandWarp> findWarpByName(IslandId islandId, WarpName warpName);

    List<IslandWarp> findWarpsByIsland(IslandId islandId);

    List<IslandWarp> findPublicWarps(int limit, int offset);

    List<IslandWarp> findPublicWarpsByCategory(WarpCategory category, int limit, int offset);

    int countWarpsByIsland(IslandId islandId);

    boolean deleteWarp(IslandId islandId, WarpName warpName);

    void banPlayer(IslandBan ban);

    boolean unbanPlayer(IslandId islandId, PlayerUuid playerUuid);

    boolean isPlayerBanned(IslandId islandId, PlayerUuid playerUuid);

    List<IslandBan> findBansByIsland(IslandId islandId);
}
