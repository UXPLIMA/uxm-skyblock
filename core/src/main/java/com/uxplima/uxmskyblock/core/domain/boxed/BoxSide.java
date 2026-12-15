package com.uxplima.uxmskyblock.core.domain.boxed;

import java.util.Locale;
import java.util.Optional;

public enum BoxSide {
    ALL(0, 0),
    NORTH(0, -1),
    SOUTH(0, 1),
    EAST(1, 0),
    WEST(-1, 0),
    NORTH_EAST(1, -1),
    NORTH_WEST(-1, -1),
    SOUTH_EAST(1, 1),
    SOUTH_WEST(-1, 1);

    private final int stepX;
    private final int stepZ;

    BoxSide(int stepX, int stepZ) {
        this.stepX = stepX;
        this.stepZ = stepZ;
    }

    public int stepX() {
        return stepX;
    }

    public int stepZ() {
        return stepZ;
    }

    public static Optional<BoxSide> named(String word) {
        String written = word.strip().toUpperCase(Locale.ROOT).replace('-', '_');
        for (BoxSide side : values()) {
            if (side.name().equals(written)) {
                return Optional.of(side);
            }
        }
        return Optional.empty();
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }
}
