package com.uxplima.uxmskyblock.persistence.upgrade;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeStoragePort;
import com.uxplima.uxmskyblock.core.application.upgrade.PaidTierMove;
import com.uxplima.uxmskyblock.core.application.upgrade.TierPurchase;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public final class CachingIslandUpgradeStorage implements IslandUpgradeStoragePort {

    private record Key(IslandId islandId, UpgradeId upgradeId) {}

    private record Entry(int tier, Instant readAt) {}

    private final IslandUpgradeStoragePort delegate;
    private final Duration ttl;
    private final Clock clock;
    private final Map<Key, Entry> tiers = new ConcurrentHashMap<>();

    public CachingIslandUpgradeStorage(IslandUpgradeStoragePort delegate, Duration ttl, Clock clock) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.ttl = Objects.requireNonNull(ttl, "ttl must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (ttl.isNegative()) {
            throw new IllegalArgumentException("The upgrade tier cache expiry must not be negative");
        }
    }

    @Override
    public int getUpgradeTier(IslandId islandId, UpgradeId upgradeId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(upgradeId, "upgradeId must not be null");
        Key key = new Key(islandId, upgradeId);
        Instant now = clock.instant();
        Entry cached = tiers.get(key);
        if (cached != null && isFresh(cached, now)) {
            return cached.tier();
        }
        int tier = delegate.getUpgradeTier(islandId, upgradeId);
        tiers.put(key, new Entry(tier, now));
        return tier;
    }

    @Override
    public Map<UpgradeId, Integer> getUpgrades(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Map<UpgradeId, Integer> all = delegate.getUpgrades(islandId);
        Instant now = clock.instant();
        all.forEach((upgradeId, tier) -> tiers.put(new Key(islandId, upgradeId), new Entry(tier, now)));
        return all;
    }

    @Override
    public void setUpgradeTier(IslandId islandId, UpgradeId upgradeId, int tier) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(upgradeId, "upgradeId must not be null");
        delegate.setUpgradeTier(islandId, upgradeId, tier);
        tiers.put(new Key(islandId, upgradeId), new Entry(tier, clock.instant()));
    }

    @Override
    public java.util.Optional<PaidTierMove> chargeAndMoveTier(TierPurchase purchase) {
        java.util.Optional<PaidTierMove> result = delegate.chargeAndMoveTier(purchase);
        Key key = new Key(purchase.islandId(), purchase.upgradeId());
        if (result.isPresent() && result.get() instanceof PaidTierMove.Moved) {
            tiers.put(key, new Entry(purchase.toTier(), clock.instant()));
        } else if (result.isPresent() && result.get() instanceof PaidTierMove.Raced) {
            tiers.remove(key);
        }
        return result;
    }

    @Override
    public boolean compareAndSetUpgradeTier(IslandId islandId, UpgradeId upgradeId, int expectedTier, int newTier) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(upgradeId, "upgradeId must not be null");
        boolean won = delegate.compareAndSetUpgradeTier(islandId, upgradeId, expectedTier, newTier);
        Key key = new Key(islandId, upgradeId);
        if (won) {
            tiers.put(key, new Entry(newTier, clock.instant()));
        } else {
            tiers.remove(key);
        }
        return won;
    }

    private boolean isFresh(Entry cached, Instant now) {
        return !ttl.isZero() && !cached.readAt().plus(ttl).isBefore(now);
    }

    public void invalidate(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        tiers.keySet().removeIf(key -> key.islandId().equals(islandId));
    }
}
