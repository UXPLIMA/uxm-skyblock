package com.uxplima.uxmskyblock.core.application.membership;

import java.util.Objects;
import java.util.function.ToIntFunction;

import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeTier;

public final class MemberAllowance implements ToIntFunction<IslandId> {

    public static final UpgradeId MEMBER_LIMIT = UpgradeId.of("member_limit");

    public static final String MAX_MEMBERS = "max_members";

    private final IslandUpgradeService upgradeService;

    public MemberAllowance(IslandUpgradeService upgradeService) {
        this.upgradeService = Objects.requireNonNull(upgradeService, "upgradeService must not be null");
    }

    @Override
    public int applyAsInt(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        int tier = Math.max(1, upgradeService.getCurrentTier(islandId, MEMBER_LIMIT));
        return upgradeService
                .getDefinition(MEMBER_LIMIT)
                .flatMap(definition -> definition.tiers().stream()
                        .filter(candidate -> candidate.tier() == tier)
                        .findFirst())
                .map(MemberAllowance::membersOf)
                .orElse(1);
    }

    private static int membersOf(UpgradeTier tier) {
        Double allowed = tier.properties().get(MAX_MEMBERS);
        return allowed == null ? 1 : Math.max(1, (int) Math.round(allowed));
    }
}
