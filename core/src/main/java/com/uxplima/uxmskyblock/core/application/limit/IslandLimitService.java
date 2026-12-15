package com.uxplima.uxmskyblock.core.application.limit;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeStoragePort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.limit.IslandLimitCheckResult;
import com.uxplima.uxmskyblock.core.domain.limit.LimitQuota;
import com.uxplima.uxmskyblock.core.domain.limit.LimitType;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public final class IslandLimitService {

    private final TierLookup tierLookup;

    private final Map<LimitType, LimitQuota> quotas;
    private final ConcurrentMap<IslandId, ConcurrentMap<LimitType, AtomicInteger>> islandCounts =
            new ConcurrentHashMap<>();

    private final java.util.Set<IslandId> counted = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @FunctionalInterface
    public interface TierLookup {
        int tierOf(IslandId islandId, UpgradeId upgradeId);
    }

    public IslandLimitService(TierLookup tierLookup, Map<LimitType, LimitQuota> quotas) {
        this.tierLookup = Objects.requireNonNull(tierLookup, "tierLookup must not be null");
        Objects.requireNonNull(quotas, "quotas must not be null");
        this.quotas = quotas.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(quotas));
    }

    public IslandLimitService(IslandUpgradeStoragePort upgradeStoragePort, Map<LimitType, LimitQuota> quotas) {
        this(Objects.requireNonNull(upgradeStoragePort, "upgradeStoragePort must not be null")::getUpgradeTier, quotas);
    }

    public int getEffectiveLimit(IslandId islandId, LimitType type) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(type, "type must not be null");

        LimitQuota quota = quotas.get(type);
        if (quota == null) {
            return Integer.MAX_VALUE;
        }

        int tier = 0;
        if (quota.upgradeId() != null) {
            tier = tierLookup.tierOf(islandId, quota.upgradeId());
        }

        return quota.baseLimit() + (tier * quota.perTierBonus());
    }

    public int getCount(IslandId islandId, LimitType type) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(type, "type must not be null");

        ConcurrentMap<LimitType, AtomicInteger> counts = islandCounts.get(islandId);
        if (counts == null) {
            return 0;
        }
        AtomicInteger counter = counts.get(type);
        return counter != null ? counter.get() : 0;
    }

    public IslandLimitCheckResult checkPlacement(IslandId islandId, LimitType type, boolean hasBypassPermission) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(type, "type must not be null");

        if (hasBypassPermission) {
            return new IslandLimitCheckResult.Bypassed(type);
        }

        int limit = getEffectiveLimit(islandId, type);
        int current = getCount(islandId, type);

        if (current >= limit) {
            return new IslandLimitCheckResult.LimitReached(type, current, limit);
        }

        return new IslandLimitCheckResult.Allowed(current, limit);
    }

    public boolean tryIncrement(IslandId islandId, LimitType type, boolean hasBypassPermission) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(type, "type must not be null");

        AtomicInteger counter = getCounter(islandId, type);

        if (hasBypassPermission) {
            counter.incrementAndGet();
            return true;
        }

        int limit = getEffectiveLimit(islandId, type);
        while (true) {
            int current = counter.get();
            if (current >= limit) {
                return false;
            }
            if (counter.compareAndSet(current, current + 1)) {
                return true;
            }
        }
    }

    public void decrement(IslandId islandId, LimitType type) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(type, "type must not be null");

        ConcurrentMap<LimitType, AtomicInteger> counts = islandCounts.get(islandId);
        if (counts == null) {
            return;
        }
        AtomicInteger counter = counts.get(type);
        if (counter != null) {
            counter.updateAndGet(val -> Math.max(0, val - 1));
        }
    }

    public void setCount(IslandId islandId, LimitType type, int count) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(type, "type must not be null");
        getCounter(islandId, type).set(Math.max(0, count));
    }

    public void markCounted(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        counted.add(islandId);
    }

    public boolean isCounted(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return counted.contains(islandId);
    }

    public void clearIsland(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        islandCounts.remove(islandId);
        counted.remove(islandId);
    }

    public Map<LimitType, Integer> getCounts(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Map<LimitType, Integer> result = new EnumMap<>(LimitType.class);
        ConcurrentMap<LimitType, AtomicInteger> counts = islandCounts.get(islandId);
        for (LimitType type : LimitType.values()) {
            int val = (counts != null && counts.get(type) != null)
                    ? counts.get(type).get()
                    : 0;
            result.put(type, val);
        }
        return Collections.unmodifiableMap(result);
    }

    public Map<LimitType, Integer> getLimits(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Map<LimitType, Integer> result = new EnumMap<>(LimitType.class);
        for (LimitType type : quotas.keySet()) {
            result.put(type, getEffectiveLimit(islandId, type));
        }
        return Collections.unmodifiableMap(result);
    }

    private AtomicInteger getCounter(IslandId islandId, LimitType type) {
        return islandCounts
                .computeIfAbsent(islandId, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(type, k -> new AtomicInteger(0));
    }
}
