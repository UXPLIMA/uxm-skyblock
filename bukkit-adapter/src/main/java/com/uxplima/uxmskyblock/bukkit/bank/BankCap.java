package com.uxplima.uxmskyblock.bukkit.bank;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntBiFunction;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeDefinition;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public final class BankCap {

    public static final UpgradeId BANK_LIMIT = UpgradeId.of("bank_limit");

    public static final long UNLIMITED = Long.MAX_VALUE;

    private final Function<UpgradeId, Optional<UpgradeDefinition>> definitions;
    private final ToIntBiFunction<IslandId, UpgradeId> bought;

    public BankCap(
            Function<UpgradeId, Optional<UpgradeDefinition>> definitions, ToIntBiFunction<IslandId, UpgradeId> bought) {
        this.definitions = Objects.requireNonNull(definitions, "definitions must not be null");
        this.bought = Objects.requireNonNull(bought, "bought must not be null");
    }

    public long of(IslandId island) {
        Optional<UpgradeDefinition> definition = definitions.apply(BANK_LIMIT);
        if (definition.isEmpty()) {
            return UNLIMITED;
        }
        UpgradeDefinition upgrade = definition.get();
        double limit = upgrade.getTier(upgrade.effectiveTier(bought.applyAsInt(island, BANK_LIMIT)))
                .map(tier -> tier.properties().getOrDefault("limit", 0.0))
                .orElse(0.0);
        return limit > 0 ? Math.round(limit * 100) : UNLIMITED;
    }
}
