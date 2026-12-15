package com.uxplima.uxmskyblock.core.domain.upgrade;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record UpgradeId(String key) {

    public static final UpgradeId SIZE = UpgradeId.of("island_size");

    public static final UpgradeId MEMBERS = UpgradeId.of("member_limit");

    public static final UpgradeId WARPS = UpgradeId.of("warp_slots");

    public static final UpgradeId CROP_GROWTH = UpgradeId.of("crop_growth");

    public static final UpgradeId SPAWNER_RATES = UpgradeId.of("spawner_rates");

    public static final UpgradeId ORE_GENERATOR = UpgradeId.of("ore_generator");

    public static final UpgradeId VAULT_PAGES = UpgradeId.of("vault_pages");

    public static List<UpgradeId> builtIn() {
        return List.of(SIZE, MEMBERS, WARPS, CROP_GROWTH, SPAWNER_RATES, ORE_GENERATOR, VAULT_PAGES);
    }

    public UpgradeId {
        Objects.requireNonNull(key, "key");
        key = key.trim().toUpperCase(Locale.ROOT);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Upgrade key cannot be empty");
        }
    }

    public static UpgradeId of(String key) {
        return new UpgradeId(key);
    }
}
