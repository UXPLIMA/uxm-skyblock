package com.uxplima.uxmskyblock.bukkit.wall;

import java.util.Objects;

public record WallStyle(String id, Kind kind, int argb, String block) {

    public enum Kind {
        COLOUR,
        BLOCK
    }

    public WallStyle {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(block, "block must not be null");
    }

    public static WallStyle colour(String id, int rgb, int opacity) {
        int alpha = Math.round(Math.clamp(opacity, 0, 100) * 255f / 100f);
        return new WallStyle(id, Kind.COLOUR, (alpha << 24) | (rgb & 0xFFFFFF), "");
    }

    public static WallStyle block(String id, String block) {
        return new WallStyle(id, Kind.BLOCK, 0, block);
    }
}
