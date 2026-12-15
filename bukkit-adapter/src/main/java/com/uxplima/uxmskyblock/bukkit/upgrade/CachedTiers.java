package com.uxplima.uxmskyblock.bukkit.upgrade;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public final class CachedTiers {

    public static final int UNKNOWN = -1;

    private final IslandUpgradeService upgrades;

    public CachedTiers(IslandUpgradeService upgrades) {
        this.upgrades = Objects.requireNonNull(upgrades, "upgrades must not be null");
    }

    public int bought(IslandId island, UpgradeId upgrade) {
        if (!upgrades.isCached(island)) {
            upgrades.refreshCacheAsync(island);
            return UNKNOWN;
        }
        return upgrades.getCachedTier(island, upgrade);
    }
}
