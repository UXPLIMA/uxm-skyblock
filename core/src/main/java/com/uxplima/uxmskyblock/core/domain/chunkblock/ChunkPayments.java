package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record ChunkPayments(Map<String, Long> paid) {

    public ChunkPayments {
        paid = Map.copyOf(Objects.requireNonNull(paid, "paid must not be null"));
    }

    public static ChunkPayments none() {
        return new ChunkPayments(Map.of());
    }

    public long of(ChunkRequirement line) {
        return paid.getOrDefault(line.key(), 0L);
    }

    public long remaining(ChunkRequirement line) {
        return line.paid() ? Math.max(0, line.amount() - of(line)) : 0;
    }

    public ChunkPayments with(ChunkRequirement line, long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("a payment is not below zero: " + amount);
        }
        Map<String, Long> next = new HashMap<>(paid);
        next.merge(line.key(), amount, Long::sum);
        return new ChunkPayments(next);
    }

    public boolean meets(List<ChunkRequirement> cost, long level, long ladder) {
        for (ChunkRequirement line : cost) {
            if (line instanceof ChunkRequirement.Level held) {
                if (level < held.of(ladder)) {
                    return false;
                }
            } else if (remaining(line) > 0) {
                return false;
            }
        }
        return true;
    }
}
