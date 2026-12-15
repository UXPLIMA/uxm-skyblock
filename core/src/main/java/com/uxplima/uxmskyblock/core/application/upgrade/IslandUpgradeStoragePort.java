package com.uxplima.uxmskyblock.core.application.upgrade;

import java.util.Map;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public interface IslandUpgradeStoragePort {

    int getUpgradeTier(IslandId islandId, UpgradeId upgradeId);

    Map<UpgradeId, Integer> getUpgrades(IslandId islandId);

    void setUpgradeTier(IslandId islandId, UpgradeId upgradeId, int tier);

    boolean compareAndSetUpgradeTier(IslandId islandId, UpgradeId upgradeId, int expectedTier, int newTier);

    default java.util.Optional<PaidTierMove> chargeAndMoveTier(TierPurchase purchase) {
        return java.util.Optional.empty();
    }
}
