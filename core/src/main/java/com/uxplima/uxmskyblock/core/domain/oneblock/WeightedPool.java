package com.uxplima.uxmskyblock.core.domain.oneblock;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;

public record WeightedPool(Map<String, Double> weights) {

    public WeightedPool {
        Objects.requireNonNull(weights, "weights");
        Map<String, Double> kept = new LinkedHashMap<>();
        weights.forEach((key, weight) -> {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(weight, "weight");
            if (!(weight >= 0) || weight.isInfinite()) {
                throw new IllegalArgumentException("The weight of " + key + " must be zero or more: " + weight);
            }
            if (weight > 0) {
                kept.put(key, weight);
            }
        });
        weights = java.util.Collections.unmodifiableMap(kept);
    }

    public static WeightedPool empty() {
        return new WeightedPool(Map.of());
    }

    public boolean isEmpty() {
        return weights.isEmpty();
    }

    public java.util.Optional<String> draw(RandomGenerator random) {
        Objects.requireNonNull(random, "random");
        double total = 0;
        for (double weight : weights.values()) {
            total += weight;
        }
        if (total <= 0) {
            return java.util.Optional.empty();
        }
        double roll = random.nextDouble() * total;
        java.util.List<Map.Entry<String, Double>> entries = java.util.List.copyOf(weights.entrySet());
        for (Map.Entry<String, Double> entry : entries) {
            roll -= entry.getValue();
            if (roll < 0) {
                return java.util.Optional.of(entry.getKey());
            }
        }
        return java.util.Optional.of(entries.getLast().getKey());
    }
}
