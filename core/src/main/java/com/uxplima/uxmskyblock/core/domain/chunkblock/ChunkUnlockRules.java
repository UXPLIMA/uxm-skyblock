package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.List;
import java.util.Objects;

public record ChunkUnlockRules(List<Long> levels, long thenEvery) {

    public ChunkUnlockRules {
        Objects.requireNonNull(levels, "levels must not be null");
        levels = List.copyOf(levels);
        long previous = 0;
        for (long level : levels) {
            if (level < previous) {
                throw new IllegalArgumentException("unlock levels must not go down: " + levels);
            }
            previous = level;
        }
        if (thenEvery < 1) {
            throw new IllegalArgumentException("then-every must be at least 1: " + thenEvery);
        }
    }

    public static ChunkUnlockRules shipped() {
        return new ChunkUnlockRules(List.of(1L, 3L, 6L, 10L, 15L), 5);
    }

    public long requiredFor(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("the first unlock is number 1: " + n);
        }
        if (n <= levels.size()) {
            return levels.get(n - 1);
        }
        long last = levels.isEmpty() ? 0 : levels.getLast();
        return last + thenEvery * (long) (n - levels.size());
    }
}
