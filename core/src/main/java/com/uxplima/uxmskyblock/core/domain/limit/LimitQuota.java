package com.uxplima.uxmskyblock.core.domain.limit;

import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import org.jspecify.annotations.Nullable;

public record LimitQuota(int baseLimit, @Nullable UpgradeId upgradeId, int perTierBonus) {

    public LimitQuota {
        if (baseLimit < 0) {
            throw new IllegalArgumentException("baseLimit must not be negative: " + baseLimit);
        }
        if (perTierBonus < 0) {
            throw new IllegalArgumentException("perTierBonus must not be negative: " + perTierBonus);
        }
    }
}
