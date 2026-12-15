package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.List;
import java.util.Objects;

public record ChunkTier(
        String id,
        String name,
        int nearest,
        int farthest,
        int weight,
        List<ChunkRequirement> cost,
        List<ChunkRequirement> bypass,
        List<String> rewards,
        long points) {

    public ChunkTier {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        if (nearest < 1 || farthest < nearest) {
            throw new IllegalArgumentException(
                    "the grade " + id + " falls on rings " + nearest + " to " + farthest + ", which is none");
        }
        if (weight < 1) {
            throw new IllegalArgumentException("the grade " + id + " weighs at least one");
        }
        cost = List.copyOf(Objects.requireNonNull(cost, "cost must not be null"));
        bypass = List.copyOf(Objects.requireNonNull(bypass, "bypass must not be null"));
        rewards = List.copyOf(Objects.requireNonNull(rewards, "rewards must not be null"));
        if (cost.isEmpty()) {
            throw new IllegalArgumentException("the grade " + id + " costs something");
        }
        if (bypass.stream().anyMatch(line -> !line.paid())) {
            throw new IllegalArgumentException("the grade " + id + " is skipped by paying, not by a level");
        }
        if (points < 0) {
            throw new IllegalArgumentException("the grade " + id + " gives no fewer than no points");
        }
    }

    public ChunkTier(
            String id,
            String name,
            int nearest,
            int farthest,
            int weight,
            List<ChunkRequirement> cost,
            List<ChunkRequirement> bypass,
            List<String> rewards) {
        this(id, name, nearest, farthest, weight, cost, bypass, rewards, 0);
    }

    public boolean held() {
        return cost.stream().noneMatch(ChunkRequirement::paid);
    }

    public boolean fallsOn(int ring) {
        return ring >= nearest && ring <= farthest;
    }
}
