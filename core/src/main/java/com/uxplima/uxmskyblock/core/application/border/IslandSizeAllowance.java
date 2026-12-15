package com.uxplima.uxmskyblock.core.application.border;

import java.util.Objects;
import java.util.Optional;
import java.util.function.ToIntFunction;

import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeTier;

public final class IslandSizeAllowance implements ToIntFunction<IslandId> {

    public static final UpgradeId ISLAND_SIZE = UpgradeId.SIZE;

    public static final String RADIUS = "radius";

    private final IslandUpgradeService upgradeService;

    public IslandSizeAllowance(IslandUpgradeService upgradeService) {
        this.upgradeService = Objects.requireNonNull(upgradeService, "upgradeService must not be null");
    }

    @Override
    public int applyAsInt(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return radiusOfTier(Math.max(1, upgradeService.getCurrentTier(islandId, ISLAND_SIZE)));
    }

    public int baseRadius() {
        return radiusOfTier(1);
    }

    private int radiusOfTier(int tier) {
        return upgradeService
                .getDefinition(ISLAND_SIZE)
                .flatMap(definition -> definition.getTier(tier))
                .map(IslandSizeAllowance::radiusOf)
                .orElse(1);
    }

    private static int radiusOf(UpgradeTier tier) {
        Double radius = tier.properties().get(RADIUS);
        return radius == null ? 1 : Math.max(1, (int) Math.round(radius));
    }

    public Optional<UpgradeTier> tierOf(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        int tier = Math.max(1, upgradeService.getCurrentTier(islandId, ISLAND_SIZE));
        return upgradeService.getDefinition(ISLAND_SIZE).flatMap(definition -> definition.getTier(tier));
    }
}
