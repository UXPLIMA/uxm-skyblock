package com.uxplima.uxmskyblock.core.domain.requirement;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

public sealed interface Requirement {

    enum Mode {
        HAVE,
        TAKE
    }

    enum Source {
        PLAYER,
        ISLAND
    }

    Mode mode();

    record Money(long minor, Source from, Mode mode) implements Requirement {
        public Money {
            positive(minor);
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(mode, "mode");
        }
    }

    record Currency(String id, long amount, Source from, Mode mode) implements Requirement {
        public Currency {
            id = Objects.requireNonNull(id, "id").strip().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) {
                throw new IllegalArgumentException("a currency line names its currency");
            }
            positive(amount);
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(mode, "mode");
        }
    }

    record Items(String material, long amount, Mode mode) implements Requirement {
        public Items {
            material = Objects.requireNonNull(material, "material").strip().toLowerCase(Locale.ROOT);
            if (material.isEmpty()) {
                throw new IllegalArgumentException("an item line names its material");
            }
            if (!material.contains(":")) {
                material = "minecraft:" + material;
            }
            positive(amount);
            Objects.requireNonNull(mode, "mode");
        }
    }

    record Points(long amount, Mode mode) implements Requirement {
        public Points {
            positive(amount);
            Objects.requireNonNull(mode, "mode");
        }
    }

    record Level(long level) implements Requirement {
        public static final long LADDER = -1;

        public Level {
            if (level < 0 && level != LADDER) {
                throw new IllegalArgumentException("a level is a number from zero, or the ladder: " + level);
            }
        }

        @Override
        public Mode mode() {
            return Mode.HAVE;
        }
    }

    record Permission(String node) implements Requirement {
        public Permission {
            node = Objects.requireNonNull(node, "node").strip();
            if (node.isEmpty()) {
                throw new IllegalArgumentException("a permission line names its node");
            }
        }

        @Override
        public Mode mode() {
            return Mode.HAVE;
        }
    }

    record Wait(Duration time) implements Requirement {
        public Wait {
            Objects.requireNonNull(time, "time");
            if (time.isNegative() || time.isZero()) {
                throw new IllegalArgumentException("a wait is longer than nothing: " + time);
            }
        }

        @Override
        public Mode mode() {
            return Mode.HAVE;
        }
    }

    private static void positive(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("an amount is more than nothing: " + amount);
        }
    }
}
