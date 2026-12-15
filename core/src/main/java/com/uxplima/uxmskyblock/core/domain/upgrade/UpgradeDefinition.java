package com.uxplima.uxmskyblock.core.domain.upgrade;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import org.jspecify.annotations.Nullable;

public record UpgradeDefinition(
        UpgradeId id,
        String displayName,
        List<UpgradeTier> tiers,
        @Nullable IslandPermission requiredPermission) {

    public UpgradeDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        tiers = (tiers == null) ? List.of() : List.copyOf(tiers);
    }

    public UpgradeDefinition(UpgradeId id, String displayName, List<UpgradeTier> tiers) {
        this(id, displayName, tiers, null);
    }

    public int maxTier() {
        return tiers.size();
    }

    public int heldFromStart() {
        return !tiers.isEmpty() && tiers.get(0).costMinorUnits() == 0 ? 1 : 0;
    }

    public int effectiveTier(int bought) {
        return Math.max(bought, heldFromStart());
    }

    public Optional<UpgradeTier> getTier(int tierNumber) {
        if (tierNumber <= 0 || tierNumber > tiers.size()) {
            return Optional.empty();
        }
        return Optional.of(tiers.get(tierNumber - 1));
    }
}
