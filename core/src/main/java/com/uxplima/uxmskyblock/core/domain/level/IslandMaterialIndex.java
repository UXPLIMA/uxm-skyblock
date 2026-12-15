package com.uxplima.uxmskyblock.core.domain.level;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class IslandMaterialIndex {

    private final IslandId islandId;
    private final MaterialValuationIndex valuationIndex;
    private final ConcurrentHashMap<String, AtomicInteger> materialCounts = new ConcurrentHashMap<>();

    private final AtomicLong cachedLevelScore = new AtomicLong(0L);
    private final AtomicLong cachedEconomicWorth = new AtomicLong(0L);

    public IslandMaterialIndex(IslandId islandId, MaterialValuationIndex valuationIndex) {
        this.islandId = Objects.requireNonNull(islandId, "islandId");
        this.valuationIndex = Objects.requireNonNull(valuationIndex, "valuationIndex");
    }

    public IslandId islandId() {
        return islandId;
    }

    public MaterialValuationIndex valuationIndex() {
        return valuationIndex;
    }

    public int increment(String materialKey, int amount) {
        Objects.requireNonNull(materialKey, "materialKey");
        if (amount <= 0) {
            return getCount(materialKey);
        }

        AtomicInteger counter = materialCounts.computeIfAbsent(materialKey, k -> new AtomicInteger(0));
        int newCount = counter.addAndGet(amount);

        long weight = valuationIndex.weightOf(materialKey);
        long price = valuationIndex.priceOf(materialKey);

        if (weight != 0) {
            cachedLevelScore.addAndGet((long) amount * weight);
        }
        if (price != 0) {
            cachedEconomicWorth.addAndGet((long) amount * price);
        }

        return newCount;
    }

    public int decrement(String materialKey, int amount) {
        Objects.requireNonNull(materialKey, "materialKey");
        if (amount <= 0) {
            return getCount(materialKey);
        }

        AtomicInteger counter = materialCounts.get(materialKey);
        if (counter == null) {
            return 0;
        }

        int actualRemoved;
        int newCount;
        while (true) {
            int current = counter.get();
            if (current <= 0) {
                return 0;
            }
            actualRemoved = Math.min(current, amount);
            newCount = current - actualRemoved;
            if (counter.compareAndSet(current, newCount)) {
                break;
            }
        }

        long weight = valuationIndex.weightOf(materialKey);
        long price = valuationIndex.priceOf(materialKey);

        if (weight != 0) {
            cachedLevelScore.addAndGet(-((long) actualRemoved * weight));
        }
        if (price != 0) {
            cachedEconomicWorth.addAndGet(-((long) actualRemoved * price));
        }

        return newCount;
    }

    public int getCount(String materialKey) {
        AtomicInteger counter = materialCounts.get(materialKey);
        return (counter != null) ? counter.get() : 0;
    }

    public Map<String, Integer> getCounts() {
        Map<String, Integer> snapshot = new ConcurrentHashMap<>();
        materialCounts.forEach((k, v) -> {
            int c = v.get();
            if (c > 0) {
                snapshot.put(k, c);
            }
        });
        return Collections.unmodifiableMap(snapshot);
    }

    public long getCachedLevelScore() {
        return Math.max(0L, cachedLevelScore.get());
    }

    public long getCachedEconomicWorth() {
        return Math.max(0L, cachedEconomicWorth.get());
    }

    public void updateMaterialPrice(String materialKey, long newPriceMinorUnits) {
        Objects.requireNonNull(materialKey, "materialKey");
        long oldPrice = valuationIndex.priceOf(materialKey);
        valuationIndex.setPrice(materialKey, newPriceMinorUnits);

        int count = getCount(materialKey);
        if (count > 0) {
            long priceDelta = newPriceMinorUnits - oldPrice;
            long worthDelta = (long) count * priceDelta;
            cachedEconomicWorth.addAndGet(worthDelta);
        }
    }

    public void applyPriceDelta(String materialKey, long priceDelta) {
        Objects.requireNonNull(materialKey, "materialKey");
        int count = getCount(materialKey);
        if (count > 0 && priceDelta != 0) {
            long worthDelta = (long) count * priceDelta;
            cachedEconomicWorth.addAndGet(worthDelta);
        }
    }

    public void recomputeAll() {
        long totalScore = 0L;
        long totalWorth = 0L;

        for (Map.Entry<String, AtomicInteger> entry : materialCounts.entrySet()) {
            int count = entry.getValue().get();
            if (count > 0) {
                String mat = entry.getKey();
                long weight = valuationIndex.weightOf(mat);
                long price = valuationIndex.priceOf(mat);
                totalScore += (long) count * weight;
                totalWorth += (long) count * price;
            }
        }

        cachedLevelScore.set(totalScore);
        cachedEconomicWorth.set(totalWorth);
    }

    public void reset() {
        materialCounts.clear();
        cachedLevelScore.set(0L);
        cachedEconomicWorth.set(0L);
    }
}
