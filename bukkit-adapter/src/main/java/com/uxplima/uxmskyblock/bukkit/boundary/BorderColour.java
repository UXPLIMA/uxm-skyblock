package com.uxplima.uxmskyblock.bukkit.boundary;

import java.util.Locale;
import java.util.Optional;

import org.bukkit.WorldBorder;

public enum BorderColour {
    BLUE,
    GREEN,
    RED;

    static final double DRIFT = 1.0;

    static final long FOREVER = Integer.MAX_VALUE / 20;

    public static Optional<BorderColour> of(String name) {
        try {
            return Optional.of(valueOf(name.strip().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @SuppressWarnings({"deprecation", "removal"})
    void paint(WorldBorder border, double width) {
        border.setSize(width);
        switch (this) {
            case BLUE -> {}
            case GREEN -> border.setSize(width + DRIFT, FOREVER);
            case RED -> border.setSize(width - DRIFT, FOREVER);
        }
    }
}
