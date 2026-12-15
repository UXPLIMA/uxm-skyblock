package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

public record OneBlockDisplay(Bar bar, Duration linger, boolean line) {

    public enum Bar {
        BOSSBAR,
        ACTIONBAR,
        NONE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public Bar next() {
            return switch (this) {
                case BOSSBAR -> ACTIONBAR;
                case ACTIONBAR -> NONE;
                case NONE -> BOSSBAR;
            };
        }

        public static java.util.Optional<Bar> named(String written) {
            for (Bar bar : values()) {
                if (bar.key().equals(written.strip().toLowerCase(Locale.ROOT))) {
                    return java.util.Optional.of(bar);
                }
            }
            return java.util.Optional.empty();
        }
    }

    public static final OneBlockDisplay SHIPPED = new OneBlockDisplay(Bar.BOSSBAR, Duration.ofSeconds(10), true);

    public OneBlockDisplay {
        Objects.requireNonNull(bar, "bar");
        Objects.requireNonNull(linger, "linger");
        if (linger.isNegative() || linger.isZero()) {
            throw new IllegalArgumentException("a boss bar stays a while: " + linger);
        }
    }
}
