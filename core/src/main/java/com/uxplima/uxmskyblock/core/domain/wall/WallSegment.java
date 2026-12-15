package com.uxplima.uxmskyblock.core.domain.wall;

import java.util.Objects;

public record WallSegment(Side side, int line, int from, int to) {

    public enum Side {
        NORTH,
        SOUTH,
        WEST,
        EAST;

        public boolean alongX() {
            return this == NORTH || this == SOUTH;
        }
    }

    public WallSegment {
        Objects.requireNonNull(side, "side must not be null");
        if (to <= from) {
            throw new IllegalArgumentException("a wall runs from " + from + " to past it, not to " + to);
        }
    }

    public int length() {
        return to - from;
    }
}
