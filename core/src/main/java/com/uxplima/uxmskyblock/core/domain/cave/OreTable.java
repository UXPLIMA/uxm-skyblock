package com.uxplima.uxmskyblock.core.domain.cave;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public record OreTable(List<Ore> ores) {

    public static final OreTable NONE = new OreTable(List.of());

    public record Ore(String block, double chance, int below) {

        public Ore {
            Objects.requireNonNull(block, "block must not be null");
            if (block.isBlank() || chance < 0 || chance > 1 || below < 0) {
                throw new IllegalArgumentException(
                        "an ore names a block, has a chance between 0 and 1, and begins at no negative depth");
            }
        }

        public Ore(String block, double chance) {
            this(block, chance, 0);
        }

        public static Ore parse(String written) {
            String[] parts = written.trim().split(":", -1);
            if (parts.length != 2 && parts.length != 3) {
                throw new IllegalArgumentException(written + " is not BLOCK:chance or BLOCK:chance:below");
            }
            try {
                return new Ore(
                        parts[0].trim().toUpperCase(Locale.ROOT),
                        Double.parseDouble(parts[1].trim()),
                        parts.length == 3 ? Integer.parseInt(parts[2].trim()) : 0);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(written + " has no number for a chance or a depth", e);
            }
        }
    }

    public OreTable {
        ores = List.copyOf(ores);
        double total = 0;
        for (Ore ore : ores) {
            total += ore.chance();
        }
        if (total > 1) {
            throw new IllegalArgumentException("the ore chances add past one: " + total);
        }
    }

    public Optional<String> pick(double roll) {
        return pick(roll, Integer.MAX_VALUE, 1);
    }

    public Optional<String> pick(double roll, int depth, double scale) {
        double found = 0;
        for (Ore ore : ores) {
            if (begun(ore, depth)) {
                found += ore.chance();
            }
        }
        double times = found * scale > 1 ? 1 / found : scale;
        double reached = 0;
        for (Ore ore : ores) {
            if (!begun(ore, depth)) {
                continue;
            }
            reached += ore.chance() * times;
            if (roll < reached) {
                return Optional.of(ore.block());
            }
        }
        return Optional.empty();
    }

    private static boolean begun(Ore ore, int depth) {
        return ore.below() == 0 || depth >= ore.below();
    }
}
