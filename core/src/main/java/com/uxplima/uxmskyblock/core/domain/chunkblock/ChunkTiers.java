package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.SplittableRandom;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class ChunkTiers {

    public static final ChunkTier LADDER = new ChunkTier(
            "ladder",
            "@chunkblock.tiers.ladder",
            1,
            Integer.MAX_VALUE,
            1,
            List.of(new ChunkRequirement.Level(ChunkRequirement.Level.LADDER)),
            List.of(),
            List.of());

    private final List<ChunkTier> tiers;

    public ChunkTiers(List<ChunkTier> tiers) {
        this.tiers = List.copyOf(Objects.requireNonNull(tiers, "tiers must not be null"));
    }

    public static ChunkTiers ladder() {
        return new ChunkTiers(List.of());
    }

    public List<ChunkTier> all() {
        return tiers;
    }

    public Optional<ChunkTier> named(String id) {
        if (LADDER.id().equals(id)) {
            return Optional.of(LADDER);
        }
        return tiers.stream().filter(tier -> tier.id().equals(id)).findFirst();
    }

    public static int ring(ChunkPos origin, ChunkPos chunk) {
        return Math.max(Math.abs(chunk.x() - origin.x()), Math.abs(chunk.z() - origin.z()));
    }

    public ChunkTier of(IslandId islandId, ChunkPos origin, ChunkPos chunk) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        if (tiers.isEmpty()) {
            return LADDER;
        }
        int ring = ring(origin, chunk);
        List<ChunkTier> candidates =
                tiers.stream().filter(tier -> tier.fallsOn(ring)).toList();
        if (candidates.isEmpty()) {
            int farthest = tiers.stream().mapToInt(ChunkTier::farthest).max().orElseThrow();
            int nearest = tiers.stream().mapToInt(ChunkTier::nearest).min().orElseThrow();
            candidates = ring > farthest
                    ? tiers.stream().filter(tier -> tier.farthest() == farthest).toList()
                    : tiers.stream().filter(tier -> tier.nearest() == nearest).toList();
        }
        int total = candidates.stream().mapToInt(ChunkTier::weight).sum();
        int drawn = new SplittableRandom(seed(islandId, chunk)).nextInt(total);
        for (ChunkTier tier : candidates) {
            drawn -= tier.weight();
            if (drawn < 0) {
                return tier;
            }
        }
        return candidates.getLast();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ChunkTiers that && tiers.equals(that.tiers);
    }

    @Override
    public int hashCode() {
        return tiers.hashCode();
    }

    @Override
    public String toString() {
        return "ChunkTiers" + tiers;
    }

    static long seed(IslandId islandId, ChunkPos chunk) {
        long seed = islandId.value().getMostSignificantBits() ^ islandId.value().getLeastSignificantBits();
        seed = seed * 31 + chunk.x();
        return seed * 31 + chunk.z();
    }
}
