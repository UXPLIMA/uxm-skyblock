package com.uxplima.uxmskyblock.core.domain.upgrade;

import java.util.Map;
import java.util.Objects;

public record UpgradeTier(int tier, long costMinorUnits, String currencyId, Map<String, Double> properties) {

    public UpgradeTier {
        Objects.requireNonNull(currencyId, "currencyId");
        if (tier <= 0) {
            throw new IllegalArgumentException("tier must be positive: " + tier);
        }
        if (costMinorUnits < 0) {
            throw new IllegalArgumentException("costMinorUnits cannot be negative: " + costMinorUnits);
        }
        properties = (properties == null) ? Map.of() : Map.copyOf(properties);
    }
}
