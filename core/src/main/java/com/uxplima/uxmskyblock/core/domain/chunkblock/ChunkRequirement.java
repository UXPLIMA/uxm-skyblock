package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.Locale;
import java.util.Objects;

public sealed interface ChunkRequirement {

    enum Source {
        PLAYER,
        ISLAND
    }

    String key();

    long amount();

    default boolean paid() {
        return true;
    }

    record Money(long amount, Source from) implements ChunkRequirement {
        public Money {
            positive(amount);
            Objects.requireNonNull(from, "from must not be null");
        }

        @Override
        public String key() {
            return "money:" + from.name().toLowerCase(Locale.ROOT);
        }
    }

    record Currency(String id, long amount, Source from) implements ChunkRequirement {
        public Currency {
            id = Objects.requireNonNull(id, "id must not be null").strip();
            if (id.isEmpty()) {
                throw new IllegalArgumentException("a currency line names its currency");
            }
            positive(amount);
            Objects.requireNonNull(from, "from must not be null");
        }

        @Override
        public String key() {
            return "currency:" + id + ":" + from.name().toLowerCase(Locale.ROOT);
        }
    }

    record Items(String material, long amount) implements ChunkRequirement {
        public Items {
            material = Objects.requireNonNull(material, "material must not be null")
                    .strip()
                    .toLowerCase(Locale.ROOT);
            if (material.isEmpty()) {
                throw new IllegalArgumentException("an item line names its material");
            }
            if (!material.contains(":")) {
                material = "minecraft:" + material;
            }
            positive(amount);
        }

        @Override
        public String key() {
            return "item:" + material;
        }
    }

    record Points(long amount) implements ChunkRequirement {
        public Points {
            positive(amount);
        }

        @Override
        public String key() {
            return "points";
        }
    }

    record Level(long amount) implements ChunkRequirement {

        public static final long LADDER = -1;

        public Level {
            if (amount < 0 && amount != LADDER) {
                throw new IllegalArgumentException("a level is not below zero: " + amount);
            }
        }

        @Override
        public String key() {
            return "level";
        }

        @Override
        public boolean paid() {
            return false;
        }

        public long of(long ladder) {
            return amount == LADDER ? ladder : amount;
        }
    }

    private static void positive(long amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("a line asks for at least one, not " + amount);
        }
    }
}
